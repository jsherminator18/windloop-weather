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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import breezyweather.domain.radar.model.RadarColorScheme
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.sources.librewxr.LibreWxrLegend
import org.breezyweather.unit.formatting.format
import kotlin.math.roundToInt

@Composable
internal fun RadarLegend(
    scheme: RadarColorScheme,
    loadLegend: suspend (RadarColorScheme) -> LibreWxrLegend?,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var legend by remember(scheme) { mutableStateOf<LibreWxrLegend?>(null) }
    var loading by remember(scheme) { mutableStateOf(true) }
    LaunchedEffect(scheme, expanded) {
        if (expanded && legend == null) {
            loading = true
            legend = loadLegend(scheme)
            loading = false
        }
    }

    Surface(
        modifier = modifier.widthIn(max = 280.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp
    ) {
        Column {
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = dimensionResource(R.dimen.normal_margin),
                            top = dimensionResource(R.dimen.small_margin),
                            end = dimensionResource(R.dimen.normal_margin)
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (loading) {
                        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else {
                        legend?.let { ReflectivityScale(it) } ?: Text(
                            stringResource(R.string.radar_legend_unavailable),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            val state = stringResource(if (expanded) R.string.label_expanded else R.string.label_collapsed)
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.semantics { stateDescription = state }
            ) {
                Text(stringResource(R.string.radar_legend))
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = null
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
            .height(14.dp)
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
