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
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import breezyweather.domain.weather.model.Wind
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerVisibilityListener
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.formatValue
import org.breezyweather.common.extensions.getBeaufortScaleColor
import org.breezyweather.common.extensions.getBeaufortScaleStrength
import org.breezyweather.common.extensions.getColorResource
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.roundUpToNearestMultiplier
import org.breezyweather.common.extensions.toBitmap
import org.breezyweather.common.extensions.toDate
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.common.utils.UnitUtils
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.drawableArrow
import org.breezyweather.domain.weather.model.getDirection
import org.breezyweather.ui.common.charts.compose.BreezyLineChart
import org.breezyweather.ui.common.charts.compose.IconCartesianMarker
import org.breezyweather.ui.common.widgets.Material3ExpressiveCardListItem
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.formatting.format
import org.breezyweather.unit.speed.Speed.Companion.beaufort
import org.breezyweather.unit.speed.Speed.Companion.metersPerSecond
import org.breezyweather.unit.speed.SpeedUnit
import org.breezyweather.unit.speed.toSpeed
import java.util.Date

@Composable
fun DetailsWind(
    location: Location,
    hourlyList: ImmutableList<Hourly>,
    daily: Daily,
    defaultValue: Pair<Date, Wind>?,
    modifier: Modifier = Modifier,
) {
    val mappedValues = remember(hourlyList) {
        buildMap(hourlyList.size) {
            hourlyList.forEach { hourly ->
                val wind = hourly.wind ?: return@forEach
                if (wind.speed != null) {
                    put(hourly.date.time, wind)
                }
            }
        }.toImmutableMap()
    }
    var selectedTime by remember(mappedValues) { mutableStateOf<Long?>(null) }
    var showMore by rememberSaveable(daily.date.time) { mutableStateOf(false) }
    val markerVisibilityListener = remember(mappedValues) {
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

    val daySamples = remember(location.timeZone, daily.date, hourlyList) {
        forecastDaySamples(location, daily, hourlyList)
    }
    val gustPeak = remember(daySamples) {
        daySamples.filter { it.wind?.gusts?.value?.let { value -> value > 0 } == true }
            .maxByOrNull { it.wind!!.gusts!! }
    }
    val speedPeak = remember(daySamples) {
        daySamples.filter { it.wind?.speed != null }.maxByOrNull { it.wind!!.speed!! }
    }
    val gustSamples = remember(mappedValues) { mappedValues.filterValues { it.gusts != null }.toImmutableMap() }
    val showGustLine = gustSamples.size >= DetailScreen.CHART_MIN_COUNT
    val context = LocalContext.current
    val selection = selectedTime
    val selectedWind = selection?.let(mappedValues::get)
    val canShowChart = mappedValues.size >= DetailScreen.CHART_MIN_COUNT

    DetailsChartList(modifier) {
        item {
            DetailsChartCard {
                val peakGustReading = gustPeak?.takeIf { selectedWind == null }?.let { peak ->
                    stringResource(
                        R.string.forecast_wind_peak_gust_reading,
                        peak.wind!!.gusts!!.formatMeasure(context, unitWidth = UnitWidth.SHORT),
                        peak.date.getFormattedTime(location, context, context.is12Hour)
                    )
                }
                when {
                    selection != null && selectedWind != null -> {
                        val time = selection.toDate().getFormattedTime(location, context, context.is12Hour)
                        val reading = selectedWind.speed!!.formatMeasure(context, unitWidth = UnitWidth.SHORT)
                        val details = buildList {
                            selectedWind.getDirection(context, short = false)?.let {
                                add(if (selectedWind.degree == -1.0) it else stringResource(R.string.wind_origin, it))
                            }
                            selectedWind.gusts?.let {
                                add(
                                    stringResource(
                                        R.string.forecast_reading_value,
                                        stringResource(R.string.wind_gusts_short),
                                        it.formatMeasure(context, unitWidth = UnitWidth.SHORT)
                                    )
                                )
                            }
                        }.joinToString(stringResource(R.string.dot_separator)).ifBlank { null }
                        DetailsReading(time, reading, details)
                    }
                    speedPeak != null -> DetailsReading(
                        stringResource(
                            R.string.forecast_wind_peak_speed_time,
                            speedPeak.date.getFormattedTime(location, context, context.is12Hour)
                        ),
                        speedPeak.wind!!.speed!!.formatMeasure(context, unitWidth = UnitWidth.SHORT),
                        peakGustReading
                    )
                    canShowChart -> {
                        // Boundary samples can make a chart even when no hour falls inside this day.
                        val dailySpeed = (daily.day?.wind?.speed ?: daily.night?.wind?.speed)
                        DetailsReading(
                            defaultValue?.first?.getFormattedTime(location, context, context.is12Hour)
                                ?: stringResource(R.string.wind),
                            (defaultValue?.second?.speed ?: dailySpeed)?.formatMeasure(
                                context,
                                unitWidth = UnitWidth.SHORT
                            )
                                ?: stringResource(R.string.forecast_reading_unavailable),
                            peakGustReading
                        )
                    }
                    gustPeak != null -> DetailsReading(
                        stringResource(
                            R.string.forecast_wind_peak_gust_time,
                            gustPeak.date.getFormattedTime(location, context, context.is12Hour)
                        ),
                        gustPeak.wind!!.gusts!!.formatMeasure(context, unitWidth = UnitWidth.SHORT)
                    )
                    daily.day?.wind != null || daily.night?.wind != null -> WindSummary(
                        daily.day?.wind,
                        daily.night?.wind
                    )
                    defaultValue != null -> DetailsReading(
                        defaultValue.first.getFormattedTime(location, context, context.is12Hour),
                        defaultValue.second.speed?.formatMeasure(context, unitWidth = UnitWidth.SHORT)
                            ?: stringResource(R.string.forecast_reading_unavailable)
                    )
                }
                DetailsChart(mappedValues.size) {
                    WindChart(
                        location,
                        mappedValues,
                        daily,
                        if (showGustLine) gustSamples else persistentMapOf(),
                        markerVisibilityListener
                    )
                    if (showGustLine) {
                        val legendColor = colorResource(R.color.windStrength_bf3)
                        DetailsChartLegend(
                            stringResource(R.string.wind) to legendColor,
                            stringResource(R.string.wind_gusts_short) to legendColor.copy(alpha = GUST_LINE_ALPHA)
                        )
                    }
                }
            }
        }
        item {
            DetailsMoreButton(showMore) { showMore = !showMore }
        }
        if (showMore) {
            item {
                DetailsSectionHeader(stringResource(R.string.wind_speed_about))
            }
            item {
                DetailsCardText(stringResource(R.string.wind_speed_about_description))
            }
            item {
                DetailsSectionHeader(stringResource(R.string.wind_strength_scale))
            }
            item {
                WindScale()
            }
        }
    }
}

@Composable
private fun WindSummary(
    daytimeWind: Wind?,
    nighttimeWind: Wind?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { isTraversalGroup = true }
        ) {
            daytimeWind?.let {
                WindItem(
                    { DaytimeLabel() },
                    it
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { isTraversalGroup = true }
        ) {
            nighttimeWind?.let {
                WindItem(
                    { NighttimeLabelWithInfo() },
                    it
                )
            }
        }
    }
}

@Composable
private fun WindItem(
    header: @Composable () -> Unit,
    wind: Wind?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        header()
        TextFixedHeight(
            text = buildAnnotatedString {
                wind?.speed?.let { speed ->
                    append(
                        UnitUtils.formatUnitsDifferentFontSize(
                            formattedMeasure = speed.formatMeasure(context),
                            fontSize = MaterialTheme.typography.headlineSmall.fontSize
                        )
                    )
                    wind.arrow?.let {
                        append(" ")
                        append(it)
                    }
                }
            },
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .clearAndSetSemantics {
                    wind?.speed?.let { speed ->
                        contentDescription = speed.formatMeasure(context, unitWidth = UnitWidth.LONG) +
                            (
                                wind.arrow?.let {
                                    context.getString(org.breezyweather.unit.R.string.locale_separator) +
                                        wind.getDirection(context, short = false)!!
                                } ?: ""
                                )
                    }
                }
        )
        val gusts = wind?.gusts
        if (gusts != null) {
            TextFixedHeight(
                text = stringResource(R.string.wind_gusts_short) +
                    stringResource(R.string.colon_separator) +
                    gusts.formatMeasure(context),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier
                    .clearAndSetSemantics {
                        contentDescription = context.getString(R.string.wind_gusts_short) +
                            context.getString(R.string.colon_separator) +
                            gusts.formatMeasure(context, unitWidth = UnitWidth.LONG)
                    }
            )
        } else {
            TextFixedHeight(
                text = "",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun WindChart(
    location: Location,
    mappedValues: ImmutableMap<Long, Wind>,
    daily: Daily,
    gustSamples: ImmutableMap<Long, Wind>,
    markerVisibilityListener: CartesianMarkerVisibilityListener,
) {
    val context = LocalContext.current

    val speedUnit = SettingsManager.getInstance(context).getSpeedUnit(context)
    val speedUnitLabel = speedUnit.windDetailsLabel(context)
    val step = speedUnit.chartStep
    val maxY = remember(mappedValues, gustSamples, speedUnit) {
        maxOf(
            step * 2.0,
            mappedValues.values.maxOf { it.speed!!.toDouble(speedUnit) },
            gustSamples.values.maxOfOrNull { it.gusts!!.toDouble(speedUnit) } ?: 0.0
        ).roundUpToNearestMultiplier(step)
    }
    val iconColor = MaterialTheme.colorScheme.onSurface
    val iconSizePx = with(LocalDensity.current) { IconCartesianMarker.DEFAULT_ICON_SIZE.roundToPx() }
    val configuration = LocalConfiguration.current
    val arrows = remember(context, configuration, iconSizePx) { mutableMapOf<Int, ImageBitmap?>() }

    val layerModel = remember(mappedValues, gustSamples, speedUnit) {
        LineCartesianLayerModel.build {
            series(
                x = mappedValues.keys,
                y = mappedValues.values.map { it.speed!!.toDouble(speedUnit) }
            )
            if (gustSamples.isNotEmpty()) {
                series(
                    x = gustSamples.keys,
                    y = gustSamples.values.map { it.gusts!!.toDouble(speedUnit) }
                )
            }
        }
    }

    val windColors = remember(context, configuration, speedUnit) {
        persistentMapOf(
            104.0.metersPerSecond.toDouble(speedUnit).toFloat() to Color(128, 128, 128),
            77.0.metersPerSecond.toDouble(speedUnit).toFloat() to Color(205, 202, 112),
            51.0.metersPerSecond.toDouble(speedUnit).toFloat() to Color(219, 212, 135),
            46.0.metersPerSecond.toDouble(speedUnit).toFloat() to Color(231, 215, 215),
            36.0.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf12),
            30.5.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf11),
            26.4.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf10),
            24.475.metersPerSecond.toDouble(speedUnit).toFloat() to Color(109, 97, 163),
            22.55.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf9),
            18.9.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf8),
            17.175.metersPerSecond.toDouble(speedUnit).toFloat() to Color(129, 58, 78),
            15.45.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf7),
            13.85.metersPerSecond.toDouble(speedUnit).toFloat() to Color(159, 127, 58),
            12.25.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf6),
            9.3.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf5),
            6.7.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf4),
            4.4.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf3),
            2.4.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf2),
            1.0.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf1),
            0.0.metersPerSecond.toDouble(speedUnit).toFloat() to
                context.getColorResource(R.color.windStrength_bf0)
        )
    }
    val colors = remember(windColors, gustSamples.isNotEmpty()) {
        if (gustSamples.isEmpty()) {
            persistentListOf(windColors)
        } else {
            val gustColors = windColors.mapValues { (_, color) -> color.copy(alpha = GUST_LINE_ALPHA) }.toImmutableMap()
            persistentListOf(windColors, gustColors)
        }
    }

    BreezyLineChart(
        location = location,
        layerModel = layerModel,
        theDay = daily.date,
        maxY = maxY,
        topIconValues = remember(mappedValues) { mappedValues.keys.toImmutableList() },
        topIconTint = iconColor,
        topIconProvider = remember(mappedValues, context, configuration, iconSizePx) {
            { x: Long ->
                mappedValues[x]?.drawableArrow?.let { drawableArrow ->
                    arrows.getOrPut(drawableArrow) {
                        AppCompatResources.getDrawable(context, drawableArrow)?.let {
                            // Clear the vector's own baked-in `android:tint`
                            it.mutate()
                            it.setTintList(null)
                            it.toBitmap(iconSizePx, iconSizePx).asImageBitmap()
                        }
                    }
                }
            }
        },
        endAxisValueFormatter = { _, value, _ ->
            "${value.toSpeed(speedUnit).formatValue(context)}\n$speedUnitLabel"
        },
        endAxisLabelLineCount = 2,
        colors = colors,
        minY = 0.0,
        trendHorizontalLines = buildMap {
            if (maxY > 7.beaufort.toDouble(speedUnit)) {
                put(7.beaufort.toDouble(speedUnit), 7.beaufort.getBeaufortScaleStrength(context)!!)
            }
            // TODO: Make this a const:
            if (maxY < (7.beaufort.inMetersPerSecond + 5.0).metersPerSecond.toDouble(speedUnit)) {
                put(3.beaufort.toDouble(speedUnit), 3.beaufort.getBeaufortScaleStrength(context)!!)
            }
        }.toImmutableMap(),
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ step }) },
        markerVisibilityListener = markerVisibilityListener
    )
}

@Composable
private fun WindScale(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val speedUnit = SettingsManager.getInstance(context).getSpeedUnit(context).let {
        if (it == SpeedUnit.BEAUFORT_SCALE) SpeedUnit.getDefaultUnit(context.currentLocale) else it
    }

    Material3ExpressiveCardListItem(
        modifier = modifier,
        isFirst = true,
        isLast = true
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.normal_margin),
                vertical = dimensionResource(R.dimen.small_margin)
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    SpeedUnit.BEAUFORT_SCALE.getDisplayName(context, context.currentLocale),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.wind_strength_scale_description),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.5f)
                )
                Text(
                    speedUnit.windDetailsLabel(context),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.5f)
                )
            }
            (0..12).forEach { index ->
                val beaufort = index.beaufort
                val nextBeaufort = if (index < 12) (index + 1).beaufort else null
                val startingValueFormatted = beaufort.formatValue(
                    unit = speedUnit,
                    locale = context.currentLocale,
                    useNumberFormatter = SettingsManager.getInstance(context).useNumberFormatter,
                    useMeasureFormat = SettingsManager.getInstance(context).useMeasureFormat
                )
                val endingValueFormatted = nextBeaufort?.let {
                    " – ${
                        it.toDouble(speedUnit).minus(0.1).toSpeed(speedUnit).formatValue(
                            unit = speedUnit,
                            locale = context.currentLocale,
                            useNumberFormatter = SettingsManager.getInstance(context).useNumberFormatter,
                            useMeasureFormat = SettingsManager.getInstance(context).useMeasureFormat
                        )
                    }"
                } ?: "+"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = dimensionResource(R.dimen.small_margin))
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))
                    ) {
                        Icon(
                            modifier = Modifier
                                .size(dimensionResource(R.dimen.material_icon_size)),
                            painter = painterResource(R.drawable.ic_circle),
                            contentDescription = null,
                            tint = Color(index.beaufort.getBeaufortScaleColor(context))
                        )
                        Text(
                            text = index.format(decimals = 0, locale = context.currentLocale)
                        )
                    }
                    Text(
                        text = beaufort.getBeaufortScaleStrength(context)!!,
                        modifier = Modifier.weight(1.5f)
                    )
                    Text(
                        text = "$startingValueFormatted$endingValueFormatted",
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.5f)
                    )
                }
            }
        }
    }
}

private fun SpeedUnit.windDetailsLabel(context: Context): String = if (this == SpeedUnit.MILE_PER_HOUR) {
    "mph"
} else {
    getDisplayName(
        context,
        context.currentLocale,
        useMeasureFormat = SettingsManager.getInstance(context).useMeasureFormat
    )
}

private const val GUST_LINE_ALPHA = 160f / 255f
