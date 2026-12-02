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

import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import kotlinx.collections.immutable.ImmutableList
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import java.util.Date
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/**
 * Add ticks at local clock hours, taking daylight saving time into account.
 */
class TimeHorizontalAxisItemPlacer(
    theDay: Date,
    timeZone: TimeZone,
    shiftExtremeLines: Boolean = false,
    hourStep: Int = 6,
) : HorizontalAxis.ItemPlacer by HorizontalAxis.ItemPlacer.segmented(
    shiftExtremeLines = shiftExtremeLines
) {

    private val measuredValues = buildList {
        for (i in hourStep..23 step hourStep) {
            add(theDay.toTimezoneSpecificHour(timeZone, i).time.toDouble())
        }
    }

    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = measuredValues.filter { it in visibleXRange }

    override fun getLineValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ) = null
}

/**
 * Place ticks based on available space, and available points
 */
class TimeTopAxisItemPlacer(
    private val possibleValues: ImmutableList<Long>,
    shiftExtremeLines: Boolean = false,
) : HorizontalAxis.ItemPlacer by HorizontalAxis.ItemPlacer.segmented(
    shiftExtremeLines = shiftExtremeLines
) {

    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> {
        val visibleHours = (visibleXRange.endInclusive - visibleXRange.start).milliseconds.inWholeHours
        val labelsThatFit = floor(context.layerBounds.width / maxLabelWidth.coerceAtLeast(1f)).coerceAtLeast(1f)
        val hoursToSkip = ceil(visibleHours / labelsThatFit).toInt().coerceAtLeast(1)
        val firstDisplayableLabel = (fullXRange.start.milliseconds + 1.hours).inWholeMilliseconds
        val lastDisplayableLabel = (fullXRange.endInclusive.milliseconds - 1.hours).inWholeMilliseconds

        val labelsToDisplay = mutableListOf<Double>()

        var previousValue = 0L
        possibleValues
            .filter { it in firstDisplayableLabel..lastDisplayableLabel }
            .forEach { value ->
                if (value >= (previousValue + hoursToSkip.hours.inWholeMilliseconds)) {
                    labelsToDisplay.add(value.toDouble())
                    previousValue = value
                }
            }

        return labelsToDisplay.filter { it in visibleXRange }
    }

    override fun getLineValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ) = null

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
    ): List<Double> {
        return possibleValues.map { it.toDouble() }
    }
}

/**
 * @param measuredValues the values you would like to see on the Y-axis
 */
class SpecificVerticalAxisItemPlacer(
    private val measuredValues: List<Double>,
) : VerticalAxis.ItemPlacer by VerticalAxis.ItemPlacer.step() {

    override fun getLabelValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> = measuredValues
}
