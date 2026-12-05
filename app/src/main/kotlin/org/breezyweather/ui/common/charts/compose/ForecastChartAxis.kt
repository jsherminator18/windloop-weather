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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisTickComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.common.Fill

@Composable
internal fun rememberForecastEndAxis(
    lineColor: Color,
    valueFormatter: CartesianValueFormatter,
    itemPlacer: VerticalAxis.ItemPlacer,
    hasTopAnnotations: Boolean = false,
) = VerticalAxis.rememberEnd(
    line = rememberAxisLineComponent(fill = Fill(lineColor)),
    label = rememberAxisLabelComponent(
        style = TextStyle(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            shadow = Shadow(
                color = MaterialTheme.colorScheme.surface,
                blurRadius = with(LocalDensity.current) { 2.dp.toPx() }
            )
        )
    ),
    horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Inside,
    valueFormatter = valueFormatter,
    tick = rememberAxisTickComponent(fill = Fill(lineColor)),
    tickPosition = BaseAxis.TickPosition.Inside,
    guideline = rememberAxisGuidelineComponent(fill = Fill(lineColor)),
    itemPlacer = remember(itemPlacer, hasTopAnnotations) {
        if (hasTopAnnotations) InsetTopAxisLabels(itemPlacer) else itemPlacer
    }
)

// Labels are centered on their ticks. Omit labels that would extend into the icon or top-axis row.
private class InsetTopAxisLabels(
    private val base: VerticalAxis.ItemPlacer,
) : VerticalAxis.ItemPlacer by base {

    override fun getLabelValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> {
        if (axisHeight <= 0f) return emptyList()
        val range = context.ranges.getYRange(position)
        val highestLabel = range.maxY - range.length * (maxLabelHeight / 2f / axisHeight)
        return base.getLabelValues(context, axisHeight, maxLabelHeight, position).filter { it <= highestLabel }
    }

    override fun getLineValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> = base.getLineValues(context, axisHeight, maxLabelHeight, position)
        ?: base.getLabelValues(context, axisHeight, maxLabelHeight, position)
}
