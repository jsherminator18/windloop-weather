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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import breezyweather.domain.radar.model.RadarColorScheme
import org.breezyweather.R
import org.breezyweather.sources.librewxr.LibreWxrLegend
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
    LaunchedEffect(scheme) {
        legend = loadLegend(scheme)
        loading = false
    }

    val colors = legend?.colors
    val title = stringResource(R.string.radar_legend)
    val state = stringResource(if (expanded) R.string.label_expanded else R.string.label_collapsed)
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
                            top = dimensionResource(R.dimen.normal_margin),
                            end = dimensionResource(R.dimen.normal_margin)
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        colors == null -> Text(
                            stringResource(R.string.radar_legend_unavailable),
                            style = MaterialTheme.typography.bodySmall
                        )
                        else -> {
                            RadarColorScale(colors, Modifier.fillMaxWidth().height(14.dp))
                            Text(
                                stringResource(R.string.radar_legend_intensity_description),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.semantics {
                    stateDescription = state
                    if (colors != null) contentDescription = title
                }
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (colors == null) {
                        Text(title)
                    } else {
                        Text(
                            stringResource(R.string.precipitation_intensity_light),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        RadarColorScale(colors, Modifier.weight(1f).height(10.dp))
                        Text(
                            stringResource(R.string.precipitation_intensity_heavy),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarColorScale(colors: List<Int>, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .clip(MaterialTheme.shapes.extraSmall)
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
}
