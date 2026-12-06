/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.ui.radar.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import breezyweather.domain.radar.model.RadarColorScheme
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.sources.librewxr.LibreWxrLegend
import org.breezyweather.unit.formatting.format
import kotlin.math.roundToInt

@Composable
internal fun RadarLegendSheet(
    scheme: RadarColorScheme,
    loadLegend: suspend (RadarColorScheme) -> LibreWxrLegend?,
    onDismissRequest: () -> Unit,
) {
    var legend by remember(scheme) { mutableStateOf<LibreWxrLegend?>(null) }
    var loading by remember(scheme) { mutableStateOf(true) }
    LaunchedEffect(scheme) {
        legend = loadLegend(scheme)
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = dimensionResource(R.dimen.large_margin),
                    vertical = dimensionResource(R.dimen.normal_margin)
                ),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))
        ) {
            Text(stringResource(R.string.radar_legend), style = MaterialTheme.typography.headlineSmall)
            Text(scheme.name, style = MaterialTheme.typography.titleMedium)
            if (loading) {
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                legend?.let { ReflectivityScale(it) } ?: Text(
                    stringResource(R.string.radar_legend_unavailable),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun ReflectivityScale(legend: LibreWxrLegend) {
    val colors = legend.colors
    val locale = LocalContext.current.currentLocale
    val ticks = (0..4).map { (colors.lastIndex * it / 4f).roundToInt() }.distinct()
    Text(
        stringResource(R.string.radar_legend_reflectivity),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        colors.forEachIndexed { index, argb ->
            val position = if (layoutDirection == LayoutDirection.Ltr) index else colors.lastIndex - index
            val start = (size.width * position / colors.size).roundToInt().toFloat()
            val end = (size.width * (position + 1) / colors.size).roundToInt().toFloat()
            drawRect(
                color = Color(argb),
                topLeft = Offset(start, 0f),
                size = Size(end - start, size.height)
            )
        }
    }
    Layout(
        content = {
            ticks.forEach { offset ->
                Text(
                    (legend.firstDbz + offset).format(decimals = 0, locale = locale),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        layout(width, labels.maxOf { it.height }) {
            labels.forEachIndexed { index, label ->
                val center = width * (ticks[index] + 0.5f) / colors.size
                val start = (center - label.width / 2f).roundToInt().coerceIn(0, width - label.width)
                label.placeRelative(start, 0)
            }
        }
    }
}
