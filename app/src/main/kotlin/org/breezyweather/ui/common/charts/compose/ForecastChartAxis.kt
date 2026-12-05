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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.AxisDimensions
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisTickComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.TextComponent
import org.breezyweather.ui.common.widgets.defaultCardListItemElevation
import org.breezyweather.ui.common.widgets.getWidgetSurfaceColor

@Composable
internal fun rememberForecastEndAxis(
    lineColor: Color,
    valueFormatter: CartesianValueFormatter,
    itemPlacer: VerticalAxis.ItemPlacer,
    hasTopAnnotations: Boolean = false,
): VerticalAxis<Axis.Position.Vertical.End> {
    val line = rememberAxisLineComponent(fill = Fill(lineColor))
    val label = rememberAxisLabelComponent(
        style = TextStyle(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
    )
    val tick = rememberAxisTickComponent(fill = Fill(lineColor))
    val guideline = rememberAxisGuidelineComponent(fill = Fill(lineColor))
    val surface = getWidgetSurfaceColor(defaultCardListItemElevation)
    val labelPlacer = remember(itemPlacer, hasTopAnnotations) {
        if (hasTopAnnotations) InsetTopAxisLabels(itemPlacer) else itemPlacer
    }
    return remember(line, label, valueFormatter, tick, guideline, labelPlacer, surface) {
        ForecastEndAxis(line, label, valueFormatter, tick, guideline, labelPlacer, surface)
    }
}

private class ForecastEndAxis(
    line: LineComponent,
    label: TextComponent,
    valueFormatter: CartesianValueFormatter,
    tick: LineComponent,
    guideline: LineComponent,
    itemPlacer: ItemPlacer,
    private val surface: Color,
) : VerticalAxis<Axis.Position.Vertical.End>(
    position = Axis.Position.Vertical.End,
    line = line,
    label = label,
    labelRotationDegrees = 0f,
    horizontalLabelPosition = HorizontalLabelPosition.Inside,
    verticalLabelPosition = Position.Vertical.Center,
    valueFormatter = valueFormatter,
    tick = tick,
    tickLength = 4.dp,
    guideline = guideline,
    itemPlacer = itemPlacer,
    size = Size.Auto(),
    titleComponent = null,
    title = { null },
    tickPosition = TickPosition.Inside,
    lineDrawingOrder = LineDrawingOrder.OverLayers,
    titlePosition = TitlePosition.Side
) {
    private val fadePaint = Paint()
    private var gradientStart = Float.NaN
    private var gradientEnd = Float.NaN
    private var gradientFadeStop = Float.NaN

    override fun drawOverLayers(context: CartesianDrawingContext, axisDimensions: Map<Axis.Position, AxisDimensions>) {
        with(context) {
            val labelWidth = getMaxLabelWidth(layerBounds.height)
            if (labelWidth > 0f && layerBounds.width > 0f && layerBounds.height > 0f) {
                // Paint behind the labels after the chart, within the plot bounds so top icons stay clear.
                val fadeWidth = 12.dp.pixels
                val width = (labelWidth + this.tickLength + 2.dp.pixels + fadeWidth).coerceAtMost(layerBounds.width)
                val end = if (isLtr) layerBounds.right else layerBounds.left
                val start = end - width * layoutDirectionMultiplier
                val fadeStop = (fadeWidth / width).coerceAtMost(0.5f)
                if (start != gradientStart || end != gradientEnd || fadeStop != gradientFadeStop) {
                    val backing = surface.copy(alpha = 0.94f)
                    fadePaint.shader = LinearGradientShader(
                        from = Offset(start, 0f),
                        to = Offset(end, 0f),
                        colors = listOf(surface.copy(alpha = 0f), backing, backing),
                        colorStops = listOf(0f, fadeStop, 1f)
                    )
                    gradientStart = start
                    gradientEnd = end
                    gradientFadeStop = fadeStop
                }
                canvas.drawRect(minOf(start, end), layerBounds.top, maxOf(start, end), layerBounds.bottom, fadePaint)
            }
        }
        super.drawOverLayers(context, axisDimensions)
    }

    override fun equals(other: Any?): Boolean =
        other is ForecastEndAxis && surface == other.surface && super.equals(other)

    override fun hashCode(): Int = 31 * super.hashCode() + surface.hashCode()
}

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
