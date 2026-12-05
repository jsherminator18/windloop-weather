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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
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
    var showDewPoint by rememberSaveable(daily.date.time) { mutableStateOf(false) }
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
    val unavailable = stringResource(R.string.chart_no_daily_data)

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
                            onClick = { showDewPoint = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            label = { Text(stringResource(R.string.humidity)) }
                        )
                        SegmentedButton(
                            selected = dewPointSelected,
                            onClick = { showDewPoint = true },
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

    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(mappedValues) {
        modelProducer.runTransaction {
            lineModel {
                series(
                    x = mappedValues.keys,
                    y = mappedValues.values.map { it.inPercent }
                )
            }
        }
    }

    BreezyLineChart(
        location = location,
        modelProducer = modelProducer,
        theDay = daily.date,
        maxY = maxY,
        endAxisValueFormatter = { _, value, _ -> value.percent.formatPercent(context) },
        colors = persistentListOf(
            persistentMapOf(
                0f to MaterialTheme.colorScheme.primary,
                100f to MaterialTheme.colorScheme.primary
            )
        ),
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

    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(mappedValues, temperatureUnit) {
        modelProducer.runTransaction {
            lineModel {
                series(
                    x = mappedValues.keys,
                    y = mappedValues.values.map { it.toDouble(temperatureUnit) }
                )
            }
        }
    }

    BreezyLineChart(
        location = location,
        modelProducer = modelProducer,
        theDay = daily.date,
        maxY = maxY,
        endAxisValueFormatter = { _, value, _ ->
            value.toTemperature(temperatureUnit)
                .formatMeasure(context, temperatureUnit, valueWidth = UnitWidth.NARROW, unitWidth = UnitWidth.NARROW)
        },
        colors = persistentListOf(
            persistentMapOf(
                minY.toFloat() to MaterialTheme.colorScheme.primary,
                maxY.toFloat() to MaterialTheme.colorScheme.primary
            )
        ),
        minY = minY,
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ step }) },
        markerVisibilityListener = markerVisibilityListener
    )
}
