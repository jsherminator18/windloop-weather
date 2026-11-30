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

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.DailyAvgMinMax
import breezyweather.domain.weather.model.HalfDay
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import org.breezyweather.common.options.appearance.CardDisplay
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.common.source.PollenIndexSource
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getDescription
import org.breezyweather.domain.weather.model.getIndex
import org.breezyweather.domain.weather.model.getLevel
import org.breezyweather.domain.weather.model.getName
import org.breezyweather.domain.weather.model.getTrendLabel
import org.breezyweather.domain.weather.model.isIndexValid
import org.breezyweather.ui.common.composables.PollenGrid
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.temperature.TemperatureUnit
import java.text.NumberFormat
import java.util.Calendar

@Composable
internal fun DayForecastTiles(
    location: Location,
    daily: Daily,
    pollenIndexSource: PollenIndexSource?,
    scrollState: ScrollState,
    bottomPadding: Dp,
    onOpenChart: (DetailScreen) -> Unit,
) {
    val context = LocalContext.current
    val settings = SettingsManager.getInstance(context)
    val weather = location.weather ?: return
    val temperatureUnit = settings.getTemperatureUnit(context)
    val charts = remember(location) { DetailScreen.toDetailScreenList(location) }
    val hourly = remember(weather.hourlyForecast, daily.date, location.timeZone) {
        val start = daily.date.toTimezoneSpecificHour(location.timeZone, 0)
        val end = start.toCalendarWithTimeZone(location.timeZone).apply { add(Calendar.DAY_OF_MONTH, 1) }.time
        weather.hourlyForecast.filter { it.date >= start && it.date < end }
    }
    val integerFormat = remember(context.currentLocale) { NumberFormat.getIntegerInstance(context.currentLocale) }

    fun chartAction(chart: DetailScreen): (() -> Unit)? =
        if (chart in charts) ({ onOpenChart(chart) }) else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = bottomPadding + 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DayForecastCard(
            title = stringResource(R.string.conditions),
            chart = DetailScreen.TAG_CONDITIONS,
            onClick = chartAction(DetailScreen.TAG_CONDITIONS)
        ) {
            val day = daily.day
            val night = daily.night
            if (day != null) ForecastConditions(day, temperatureUnit, isDaytime = true)
            if (night != null) ForecastConditions(night, temperatureUnit, isDaytime = false)
            if (day == null && night == null) Text(stringResource(R.string.chart_no_daily_data))
        }

        settings.cardDisplayList.distinct().forEach { card ->
            val title = card.getName(context)
            when (card) {
                CardDisplay.CARD_HOURLY_FORECAST -> if (hourly.isNotEmpty()) {
                    DayForecastCard(title, DetailScreen.TAG_CONDITIONS, chartAction(DetailScreen.TAG_CONDITIONS)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            items(hourly) { hour ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(hour.date.getFormattedTime(location, context, context.is12Hour))
                                    ForecastIcon(hour.weatherCode, hour.isDaylight, hour.weatherText)
                                    hour.temperature?.temperature?.let { Text(it.formatMeasure(context, temperatureUnit)) }
                                    hour.wind?.getTrendLabel(context)?.let {
                                        Text(it, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                CardDisplay.CARD_PRECIPITATION -> {
                    val day = precipitationText(context, daily.day)
                    val night = precipitationText(context, daily.night)
                    ForecastValuesCard(
                        title, DetailScreen.TAG_PRECIPITATION, chartAction(DetailScreen.TAG_PRECIPITATION),
                        listOf(stringResource(R.string.daytime) to day, stringResource(R.string.nighttime) to night)
                    )
                }

                CardDisplay.CARD_WIND -> ForecastValuesCard(
                    title, DetailScreen.TAG_WIND, chartAction(DetailScreen.TAG_WIND),
                    listOf(
                        stringResource(R.string.daytime) to daily.day?.wind?.getTrendLabel(context),
                        stringResource(R.string.nighttime) to daily.night?.wind?.getTrendLabel(context)
                    )
                )

                CardDisplay.CARD_AIR_QUALITY -> daily.airQuality?.let { airQuality ->
                    ForecastValuesCard(
                        title, DetailScreen.TAG_AIR_QUALITY, chartAction(DetailScreen.TAG_AIR_QUALITY),
                        listOf(stringResource(R.string.air_quality_index) to airQuality.getIndex()?.let {
                            listOfNotNull(integerFormat.format(it), airQuality.getName(context))
                                .joinToString(context.getString(R.string.dot_separator))
                        })
                    )
                }

                CardDisplay.CARD_POLLEN -> daily.pollen?.takeIf { it.isIndexValid }?.let { pollen ->
                    DayForecastCard(title, DetailScreen.TAG_POLLEN, chartAction(DetailScreen.TAG_POLLEN)) {
                        PollenGrid(pollen = pollen, pollenIndexSource = pollenIndexSource)
                    }
                }

                CardDisplay.CARD_UV -> {
                    val uv = daily.uV
                    val maximum = uv?.index?.let { index ->
                        listOfNotNull(integerFormat.format(index), uv.getLevel(context))
                            .joinToString(context.getString(R.string.dot_separator))
                    } ?: stringResource(R.string.uv_index_unavailable)
                    ForecastValuesCard(
                        title, DetailScreen.TAG_UV_INDEX, chartAction(DetailScreen.TAG_UV_INDEX),
                        listOf(stringResource(R.string.chart_maximum_value) to maximum)
                    )
                }

                CardDisplay.CARD_HUMIDITY -> ForecastValuesCard(
                    title, DetailScreen.TAG_HUMIDITY, chartAction(DetailScreen.TAG_HUMIDITY),
                    dailyValueRows(daily.relativeHumidity) { it.formatPercent(context) }
                )

                CardDisplay.CARD_VISIBILITY -> ForecastValuesCard(
                    title, DetailScreen.TAG_VISIBILITY, chartAction(DetailScreen.TAG_VISIBILITY),
                    dailyValueRows(daily.visibility) { it.formatMeasure(context) }
                )

                CardDisplay.CARD_PRESSURE -> ForecastValuesCard(
                    title, DetailScreen.TAG_PRESSURE, chartAction(DetailScreen.TAG_PRESSURE),
                    dailyValueRows(daily.pressure) { it.formatMeasure(context) }
                )

                CardDisplay.CARD_SUN -> daily.sun?.let { sun ->
                    DayForecastCard(title, DetailScreen.TAG_SUN_MOON, chartAction(DetailScreen.TAG_SUN_MOON)) {
                        DailySun(location, sun)
                    }
                }

                CardDisplay.CARD_MOON -> if (daily.moon != null || daily.moonPhase != null) {
                    DayForecastCard(title, DetailScreen.TAG_SUN_MOON, chartAction(DetailScreen.TAG_SUN_MOON)) {
                        daily.moon?.let { DailyMoon(location, it) }
                        daily.moonPhase?.getDescription(context)?.let { Text(it) }
                    }
                }

                CardDisplay.CARD_RADAR,
                CardDisplay.CARD_NOWCAST,
                CardDisplay.CARD_DAILY_FORECAST,
                CardDisplay.CARD_CLOCK,
                -> Unit
            }
        }
    }
}

private fun precipitationText(context: Context, halfDay: HalfDay?): String? =
    listOfNotNull(
        halfDay?.precipitation?.total?.formatMeasure(context),
        halfDay?.precipitationProbability?.total?.let {
            context.getString(R.string.precipitation_probability) +
                context.getString(R.string.colon_separator) + it.formatPercent(context)
        }
    ).joinToString(context.getString(R.string.dot_separator)).ifEmpty { null }

@Composable
private fun ForecastConditions(halfDay: HalfDay, temperatureUnit: TemperatureUnit, isDaytime: Boolean) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ForecastIcon(halfDay.weatherCode, isDaytime, null)
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(if (isDaytime) R.string.daytime else R.string.nighttime))
            halfDay.weatherText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            halfDay.wind?.getTrendLabel(context)?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        }
        halfDay.temperature?.temperature?.let {
            Text(it.formatMeasure(context, temperatureUnit), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun ForecastIcon(code: WeatherCode?, isDaytime: Boolean, description: String?) {
    if (code == null) return
    val provider = remember { ResourcesProviderFactory.newInstance }
    val icon = remember(provider, code, isDaytime) { provider.getWeatherIcon(code, isDaytime).toBitmap().asImageBitmap() }
    Image(icon, contentDescription = description, modifier = Modifier.size(32.dp))
}

@Composable
private fun <T> dailyValueRows(value: DailyAvgMinMax<T>?, format: (T) -> String): List<Pair<String, String?>> =
    listOf(
        stringResource(R.string.chart_average) to value?.average?.let(format),
        stringResource(R.string.day_forecast_minimum) to value?.min?.let(format),
        stringResource(R.string.chart_maximum_value) to value?.max?.let(format)
    )

@Composable
private fun ForecastValuesCard(
    title: String,
    chart: DetailScreen,
    onClick: (() -> Unit)?,
    rows: List<Pair<String, String?>>,
) {
    val values = rows.mapNotNull { (label, value) -> value?.let { label to it } }
    if (values.isEmpty()) return
    DayForecastCard(title, chart, onClick) {
        values.forEach { (label, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayForecastCard(
    title: String,
    chart: DetailScreen,
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(painterResource(chart.iconId), contentDescription = null)
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium
                )
            }
            content()
        }
    }
}
