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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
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
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.roundDownToNearestMultiplier
import org.breezyweather.common.extensions.roundUpToNearestMultiplier
import org.breezyweather.common.extensions.toDate
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getFullLabel
import org.breezyweather.domain.weather.model.getRangeSummary
import org.breezyweather.ui.common.charts.compose.BreezyLineChart
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.ratio.Ratio
import org.breezyweather.unit.ratio.Ratio.Companion.percent
import org.breezyweather.unit.temperature.Temperature
import org.breezyweather.unit.temperature.Temperature.Companion.celsius
import org.breezyweather.unit.temperature.TemperatureUnit
import org.breezyweather.unit.temperature.toTemperature
import java.util.Date

@Composable
fun DetailsHumidity(
    location: Location,
    hourlyList: ImmutableList<Hourly>,
    daily: Daily,
    defaultHumidityValue: Pair<Date, Ratio>?,
    defaultDewPointValue: Pair<Date, Temperature>?,
    showDewPoint: Boolean,
    onShowDewPointChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)
    val humidity = remember(hourlyList) {
        hourlyList.mapNotNull { hour -> hour.relativeHumidity?.let { hour.date.time to it } }.toMap().toImmutableMap()
    }
    val dewPoint = remember(hourlyList) {
        hourlyList.mapNotNull { hour -> hour.dewPoint?.let { hour.date.time to it } }.toMap().toImmutableMap()
    }
    val daySamples = remember(location.timeZone, daily.date, hourlyList) {
        forecastDaySamples(location, daily, hourlyList)
    }
    val humiditySamples = remember(daySamples) { daySamples.filter { it.relativeHumidity != null } }
    val lowHumidity = remember(humiditySamples) { humiditySamples.minByOrNull { it.relativeHumidity!! } }
    val highHumidity = remember(humiditySamples) { humiditySamples.maxByOrNull { it.relativeHumidity!! } }
    var showMore by rememberSaveable(daily.date.time) { mutableStateOf(false) }
    var selectedTime by remember(hourlyList, showDewPoint) { mutableStateOf<Long?>(null) }
    val markerVisibilityListener = remember(hourlyList, showDewPoint) {
        object : CartesianMarkerVisibilityListener {
            override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                selectedTime = targets.firstOrNull()?.x?.toLong()
            }

            override fun onUpdated(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                onShown(marker, targets)
            }

            override fun onHidden(marker: CartesianMarker) {
                selectedTime = null
            }
        }
    }

    val activeTime = selectedTime
    val dailyLabel = daily.getFullLabel(location, context)
    val hourLabel = activeTime?.toDate()?.getFormattedTime(location, context, context.is12Hour)
    val humidityLow = lowHumidity?.relativeHumidity
    val humidityHigh = highHumidity?.relativeHumidity
    val humidityRange = if (humidityLow != null && humidityHigh != null && humidityLow != humidityHigh) {
        stringResource(
            R.string.humidity_from_to_number,
            humidityLow.formatPercent(context),
            humidityHigh.formatPercent(context)
        )
    } else {
        humidityLow?.formatPercent(context)
    }
    val humidityTiming = if (lowHumidity != null && highHumidity != null && humidityLow != humidityHigh) {
        stringResource(
            R.string.forecast_humidity_extrema_times,
            lowHumidity.date.getFormattedTime(location, context, context.is12Hour),
            highHumidity.date.getFormattedTime(location, context, context.is12Hour)
        )
    } else {
        null
    }
    fun formatDewPoint(
        value: Temperature?,
    ) = value?.formatMeasure(context, temperatureUnit, unitWidth = UnitWidth.NARROW)
    val dewPointAvailable = dewPoint.isNotEmpty() || daily.dewPoint?.min != null || defaultDewPointValue != null
    val humidityAvailable = humidity.isNotEmpty() || daily.relativeHumidity?.min != null || defaultHumidityValue != null
    val dewPointSelected = dewPointAvailable && (showDewPoint || !humidityAvailable)
    val unavailable = stringResource(R.string.forecast_reading_unavailable)

    DetailsChartList(modifier) {
        item {
            DetailsChartCard {
                if (activeTime != null && hourLabel != null) {
                    val humidityValue = humidity[activeTime]?.formatPercent(context)
                    val dewValue = formatDewPoint(dewPoint[activeTime])
                    val otherReading = if (dewPointSelected) {
                        humidityValue?.let {
                            stringResource(R.string.forecast_reading_value, stringResource(R.string.humidity), it)
                        }
                    } else {
                        dewValue?.let {
                            stringResource(R.string.forecast_reading_value, stringResource(R.string.dew_point), it)
                        }
                    }
                    DetailsReading(
                        hourLabel,
                        (if (dewPointSelected) dewValue else humidityValue) ?: unavailable,
                        otherReading
                    )
                } else if (dewPointSelected) {
                    DetailsReading(
                        dailyLabel,
                        daily.dewPoint?.getRangeSummary(context, temperatureUnit)
                            ?: formatDewPoint(defaultDewPointValue?.second)
                            ?: unavailable
                    )
                } else {
                    DetailsReading(
                        dailyLabel,
                        humidityRange ?: daily.relativeHumidity?.getRangeSummary(context)
                            ?: defaultHumidityValue?.second?.formatPercent(context) ?: unavailable,
                        humidityTiming
                    )
                }
                if (dewPointAvailable && humidityAvailable) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !dewPointSelected,
                            onClick = { onShowDewPointChange(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            label = { Text(stringResource(R.string.humidity)) }
                        )
                        SegmentedButton(
                            selected = dewPointSelected,
                            onClick = { onShowDewPointChange(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            label = { Text(stringResource(R.string.dew_point)) }
                        )
                    }
                }
                if (dewPointSelected) {
                    DetailsChart(dewPoint.size) {
                        DewPointChart(location, dewPoint, daily, temperatureUnit, markerVisibilityListener)
                    }
                } else {
                    DetailsChart(humidity.size) {
                        HumidityChart(location, humidity, daily, markerVisibilityListener)
                    }
                }
            }
        }
        item {
            DetailsMoreButton(showMore) { showMore = !showMore }
        }
        if (showMore) {
            if (dewPointSelected) {
                item {
                    DetailsSectionHeader(stringResource(R.string.dew_point_about))
                }
                item {
                    DetailsCardText(
                        stringResource(
                            R.string.dew_point_about_description,
                            100.percent.formatPercent(context, UnitWidth.NARROW)
                        )
                    )
                }
            } else {
                item {
                    DetailsSectionHeader(stringResource(R.string.humidity_about))
                }
                item {
                    DetailsCardText(stringResource(R.string.humidity_about_description))
                }
            }
        }
    }
}

@Composable
private fun HumidityChart(
    location: Location,
    mappedValues: ImmutableMap<Long, Ratio>,
    daily: Daily,
    markerVisibilityListener: CartesianMarkerVisibilityListener,
) {
    val context = LocalContext.current

    val maxY = 100.0

    val layerModel = remember(mappedValues) {
        LineCartesianLayerModel.build {
            series(
                x = mappedValues.keys,
                y = mappedValues.values.map { it.inPercent }
            )
        }
    }

    BreezyLineChart(
        location = location,
        layerModel = layerModel,
        theDay = daily.date,
        maxY = maxY,
        endAxisValueFormatter = { _, value, _ -> value.percent.formatPercent(context) },
        colors = remember {
            persistentListOf(
                persistentMapOf(
                    100f to Color(56, 70, 114),
                    97f to Color(56, 98, 157),
                    93f to Color(56, 123, 173),
                    90f to Color(56, 132, 173),
                    87f to Color(56, 135, 173),
                    83f to Color(56, 148, 173),
                    80f to Color(56, 157, 173),
                    75f to Color(56, 160, 173),
                    70f to Color(56, 174, 173),
                    60f to Color(56, 173, 121),
                    50f to Color(105, 173, 56),
                    40f to Color(173, 146, 56),
                    30f to Color(173, 110, 56),
                    0f to Color(173, 85, 56)
                )
            )
        },
        minY = 0.0,
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ 20.0 }) }, // Every 20 %
        markerVisibilityListener = markerVisibilityListener
    )
}

@Composable
private fun DewPointChart(
    location: Location,
    mappedValues: ImmutableMap<Long, Temperature>,
    daily: Daily,
    temperatureUnit: TemperatureUnit,
    markerVisibilityListener: CartesianMarkerVisibilityListener,
) {
    val context = LocalContext.current

    val step = temperatureUnit.chartStep
    val minY = remember(mappedValues, temperatureUnit) {
        mappedValues.values.min().toDouble(temperatureUnit).roundDownToNearestMultiplier(step)
    }

    val maxY = remember(mappedValues, temperatureUnit) {
        mappedValues.values.max().toDouble(temperatureUnit).roundUpToNearestMultiplier(step)
            .coerceAtLeast(minY + step)
    }

    val layerModel = remember(mappedValues, temperatureUnit) {
        LineCartesianLayerModel.build {
            series(
                x = mappedValues.keys,
                y = mappedValues.values.map { it.toDouble(temperatureUnit) }
            )
        }
    }

    BreezyLineChart(
        location = location,
        layerModel = layerModel,
        theDay = daily.date,
        maxY = maxY,
        endAxisValueFormatter = { _, value, _ ->
            value.toTemperature(temperatureUnit)
                .formatMeasure(context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW)
        },
        colors = remember(temperatureUnit) {
            persistentListOf(
                persistentMapOf(
                    // TODO: Duplicate of temperature colors
                    47.celsius.toDouble(temperatureUnit).toFloat() to Color(71, 14, 0),
                    30.celsius.toDouble(temperatureUnit).toFloat() to Color(232, 83, 25),
                    21.celsius.toDouble(temperatureUnit).toFloat() to Color(243, 183, 4),
                    10.celsius.toDouble(temperatureUnit).toFloat() to Color(128, 147, 24),
                    1.celsius.toDouble(temperatureUnit).toFloat() to Color(68, 125, 99),
                    0.celsius.toDouble(temperatureUnit).toFloat() to Color(93, 133, 198),
                    -4.celsius.toDouble(temperatureUnit).toFloat() to Color(100, 166, 189),
                    -8.celsius.toDouble(temperatureUnit).toFloat() to Color(106, 191, 181),
                    -15.celsius.toDouble(temperatureUnit).toFloat() to Color(157, 219, 217),
                    -25.celsius.toDouble(temperatureUnit).toFloat() to Color(143, 89, 169),
                    -40.celsius.toDouble(temperatureUnit).toFloat() to Color(162, 70, 145),
                    -55.celsius.toDouble(temperatureUnit).toFloat() to Color(202, 172, 195),
                    -70.celsius.toDouble(temperatureUnit).toFloat() to Color(115, 70, 105)
                )
            )
        },
        minY = minY,
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ step }) },
        markerVisibilityListener = markerVisibilityListener
    )
}
