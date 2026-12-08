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

package org.breezyweather.ui.common.charts.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import org.breezyweather.R

internal val detailsChartEndInset = 4.dp

@Composable
internal fun Modifier.detailsChartEndPadding(): Modifier {
    val extraWidth = dimensionResource(R.dimen.normal_margin) - detailsChartEndInset
    // Use the card's end padding for the plot while keeping its other content aligned.
    return layout { measurable, constraints ->
        val extension = if (constraints.hasBoundedWidth) extraWidth.roundToPx().coerceAtLeast(0) else 0
        val chart = measurable.measure(constraints.offset(horizontal = extension))
        layout(constraints.constrainWidth(chart.width - extension), chart.height) {
            chart.placeRelative(0, 0)
        }
    }
}
