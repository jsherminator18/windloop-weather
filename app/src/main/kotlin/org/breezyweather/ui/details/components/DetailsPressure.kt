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

package org.breezyweather.ui.details.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerVisibilityListener
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import org.breezyweather.R
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.roundDownToNearestMultiplier
import org.breezyweather.common.extensions.roundUpToNearestMultiplier
import org.breezyweather.common.extensions.toDate
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.ui.common.charts.compose.BreezyLineChart
import org.breezyweather.unit.pressure.Pressure
import org.breezyweather.unit.pressure.Pressure.Companion.hectopascals
import org.breezyweather.unit.pressure.Pressure.Companion.pascals
import org.breezyweather.unit.pressure.PressureUnit
import org.breezyweather.unit.pressure.toPressure
import java.util.Date
import kotlin.math.max
import kotlin.math.min

@Composable
fun DetailsPressure(
    location: Location,
    hourlyList: ImmutableList<Hourly>,
    daily: Daily,
    defaultValue: Pair<Date, Pressure>?,
    modifier: Modifier = Modifier,
) {
    val mappedValues = remember(hourlyList) {
        buildMap(hourlyList.size) {
            hourlyList.forEach { hourly ->
                val pressure = hourly.pressure ?: return@forEach
                put(hourly.date.time, pressure)
            }
        }.toImmutableMap()
    }
    var activeItem: Pair<Date, Pressure>? by remember(mappedValues) { mutableStateOf(null) }
    val markerVisibilityListener = remember(mappedValues) {
        object : CartesianMarkerVisibilityListener {
            override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                activeItem = targets.firstOrNull()?.let { target ->
                    mappedValues.getOrElse(target.x.toLong()) { null }?.let {
                        Pair(target.x.toLong().toDate(), it)
                    }
                }
            }

            override fun onUpdated(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                onShown(marker, targets)
            }

            override fun onHidden(marker: CartesianMarker) {
                activeItem = null
            }
        }
    }

    val context = LocalContext.current
    val (minimum, maximum) = remember(location.timeZone, daily, hourlyList) {
        val pressures = forecastDaySamples(location, daily, hourlyList).mapNotNull { it.pressure }
        (daily.pressure?.min ?: pressures.minByOrNull { it.inPascals }) to
            (daily.pressure?.max ?: pressures.maxByOrNull { it.inPascals })
    }
    val pressureRange = if (minimum != null && maximum != null) {
        val low = minimum.formatMeasure(context)
        val high = maximum.formatMeasure(context)
        if (low != high) stringResource(R.string.forecast_pressure_range, low, high) else null
    } else {
        null
    }
    var showMore by rememberSaveable(daily.date.time) { mutableStateOf(false) }

    DetailsChartList(modifier) {
        item {
            DetailsChartCard {
                val average = daily.pressure?.average
                val reading = activeItem?.second ?: average ?: defaultValue?.second
                val time = activeItem?.first ?: defaultValue?.first?.takeIf { average == null }
                val label = time?.getFormattedTime(location, context, context.is12Hour)
                    ?: stringResource(if (average != null) R.string.forecast_pressure_average else R.string.pressure)
                DetailsReading(
                    label,
                    reading?.formatMeasure(context) ?: stringResource(R.string.forecast_reading_unavailable),
                    pressureRange?.takeIf { activeItem == null }
                )
                DetailsChart(mappedValues.size) {
                    PressureChart(location, mappedValues, daily, markerVisibilityListener)
                }
            }
        }
        item {
            DetailsMoreButton(showMore) { showMore = !showMore }
        }
        if (showMore) {
            item {
                DetailsSectionHeader(stringResource(R.string.pressure_about))
            }
            item {
                DetailsCardText(stringResource(R.string.pressure_about_description1))
            }
        }
    }
}

@Composable
private fun PressureChart(
    location: Location,
    mappedValues: ImmutableMap<Long, Pressure>,
    daily: Daily,
    markerVisibilityListener: CartesianMarkerVisibilityListener,
) {
    val context = LocalContext.current

    val pressureUnit = SettingsManager.getInstance(context).getPressureUnit(context)
    val chartStep = pressureUnit.chartStep
    val maxY = remember(mappedValues) {
        max(
            PressureUnit.STANDARD.pascals.toDouble(pressureUnit) + chartStep.times(1.6),
            mappedValues.values.maxOf { it.toDouble(pressureUnit) }
        ).roundUpToNearestMultiplier(chartStep)
    }
    val minY = remember(mappedValues) {
        min(
            PressureUnit.STANDARD.pascals.toDouble(pressureUnit) - chartStep.times(1.6),
            mappedValues.values.minOf { it.toDouble(pressureUnit) }
        ).roundDownToNearestMultiplier(chartStep)
    }

    val layerModel = remember(mappedValues, pressureUnit) {
        LineCartesianLayerModel.build {
            series(
                x = mappedValues.keys,
                y = mappedValues.values.map { it.toDouble(pressureUnit) }
            )
        }
    }

    BreezyLineChart(
        location = location,
        layerModel = layerModel,
        theDay = daily.date,
        maxY = maxY,
        endAxisValueFormatter = { _, value, _ -> value.toPressure(pressureUnit).formatMeasure(context) },
        colors = remember(pressureUnit) {
            persistentListOf(
                persistentMapOf(
                    1080.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(48, 8, 24),
                    1046.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(111, 24, 64),
                    1038.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(142, 47, 57),
                    1030.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(159, 81, 44),
                    1024.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(163, 116, 67),
                    1019.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(167, 147, 107),
                    1015.25.hectopascals.toDouble(pressureUnit).toFloat() to Color(176, 174, 152),
                    1013.25.hectopascals.toDouble(pressureUnit).toFloat() to Color(182, 182, 182),
                    1011.25.hectopascals.toDouble(pressureUnit).toFloat() to Color(155, 183, 172),
                    1007.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(103, 162, 155),
                    1002.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(26, 140, 147),
                    995.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(0, 117, 146),
                    986.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(0, 90, 148),
                    976.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(0, 52, 146),
                    950.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(0, 32, 96),
                    900.0.hectopascals.toDouble(pressureUnit).toFloat() to Color(8, 16, 48)
                )
            )
        },
        trendHorizontalLines = persistentMapOf(
            PressureUnit.STANDARD.pascals.toDouble(pressureUnit) to
                context.getString(R.string.pressure_standard)
        ),
        minY = minY,
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ chartStep }) },
        markerVisibilityListener = markerVisibilityListener
    )
}
