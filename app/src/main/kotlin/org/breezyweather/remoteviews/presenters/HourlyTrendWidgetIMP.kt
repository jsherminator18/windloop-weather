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

package org.breezyweather.remoteviews.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.WorkerThread
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getCalendarMonth
import org.breezyweather.common.extensions.getHour
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getWeek
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.trend.TrendLinearLayout
import org.breezyweather.remoteviews.trend.WidgetItemView
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.ui.theme.weatherView.WeatherViewController
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.temperature.Temperature
import java.util.Date
import kotlin.math.roundToInt

object HourlyTrendWidgetIMP : AbstractRemoteViewsPresenter() {
    private data class Reading(
        val title: String,
        val high: Temperature?,
        val low: Temperature?,
        val icon: WeatherCode?,
        val daylight: Boolean,
    )

    @WorkerThread
    @SuppressLint("InflateParams", "WrongThread")
    private fun getDrawableView(
        context: Context,
        location: Location?,
        color: WidgetColor,
        daily: Boolean,
        showDailyLows: Boolean,
    ): View? {
        val weather = location?.weather ?: return null
        val provider = ResourcesProviderFactory.newInstance
        val settings = SettingsManager.getInstance(context)
        val temperatureUnit = settings.getTemperatureUnit(context)
        val minimalIcon = settings.isWidgetUsingMonochromeIcons
        val lightTheme = color.isLightThemed
        val readings = if (daily) {
            weather.dailyForecastStartingToday.take(5).map { day ->
                Reading(
                    if (day.isToday(
                            location
                        )
                    ) {
                        context.getString(R.string.daily_today_short)
                    } else {
                        day.getWeek(location, context)
                    },
                    day.day?.temperature?.temperature,
                    if (showDailyLows) day.night?.temperature?.temperature else null,
                    day.day?.weatherCode ?: day.night?.weatherCode,
                    day.day?.weatherCode != null
                )
            }
        } else {
            weather.nextHourlyForecast.take(5).map { hour ->
                Reading(
                    hour.date.getHour(location, context),
                    hour.temperature?.temperature,
                    null,
                    hour.weatherCode,
                    hour.isDaylight
                )
            }
        }
        val highValues = readings.map { it.high?.value?.toFloat() }
        val lowValues = readings.map { it.low?.value?.toFloat() }
        val normals = weather.normals[Date().getCalendarMonth(location)]
        val values = (highValues + lowValues).filterNotNull()
        val highestTemperature = (values + listOfNotNull(normals?.daytimeTemperature?.value?.toFloat())).maxOrNull()
        val lowestTemperature = (values + listOfNotNull(normals?.nighttimeTemperature?.value?.toFloat())).minOrNull()

        val drawableView = LayoutInflater.from(context)
            .inflate(R.layout.widget_trend_hourly, null, false)
        normals?.let { normals ->
            if (normals.daytimeTemperature != null &&
                normals.nighttimeTemperature != null &&
                highestTemperature != null &&
                lowestTemperature != null
            ) {
                val trendParent = drawableView.findViewById<TrendLinearLayout>(R.id.widget_trend_hourly)
                trendParent.setData(
                    arrayOf(
                        normals.daytimeTemperature!!.value.toFloat(),
                        normals.nighttimeTemperature!!.value.toFloat()
                    ),
                    highestTemperature,
                    lowestTemperature,
                    temperatureUnit
                )
                trendParent.setColor(lightTheme)
                trendParent.setKeyLineVisibility(SettingsManager.getInstance(context).isTrendHorizontalLinesEnabled)
            }
        }

        val colors = ThemeManager.getInstance(context).weatherThemeDelegate.getThemeColors(
            context,
            WeatherViewController.getWeatherKind(location),
            WeatherViewController.isDaylight(location)
        )
        val widgetItemViews: Array<WidgetItemView> = arrayOf(
            drawableView.findViewById(R.id.widget_trend_hourly_item_1),
            drawableView.findViewById(R.id.widget_trend_hourly_item_2),
            drawableView.findViewById(R.id.widget_trend_hourly_item_3),
            drawableView.findViewById(R.id.widget_trend_hourly_item_4),
            drawableView.findViewById(R.id.widget_trend_hourly_item_5)
        )
        widgetItemViews.forEachIndexed { i, widgetItemView ->
            readings.getOrNull(i)?.let { reading ->
                widgetItemView.setTitleText(reading.title)
                reading.icon?.let {
                    widgetItemView.setTopIconDrawable(
                        ResourceHelper.getWidgetNotificationIcon(
                            provider,
                            it,
                            reading.daylight,
                            minimalIcon,
                            lightTheme
                        )
                    )
                }
                widgetItemView.trendItemView.setData(
                    buildTemperatureArrayForItem(highValues, i),
                    if (showDailyLows) buildTemperatureArrayForItem(lowValues, i) else null,
                    reading.high?.formatMeasure(
                        context,
                        temperatureUnit,
                        valueWidth = UnitWidth.NARROW,
                        unitWidth = UnitWidth.NARROW
                    ),
                    reading.low?.formatMeasure(
                        context,
                        temperatureUnit,
                        valueWidth = UnitWidth.NARROW,
                        unitWidth = UnitWidth.NARROW
                    ),
                    highestTemperature,
                    lowestTemperature,
                    null,
                    null,
                    null,
                    null
                )
                widgetItemView.trendItemView.setLineColors(
                    colors[1],
                    colors[2],
                    if (lightTheme) {
                        ColorUtils.setAlphaComponent(Color.BLACK, (255 * 0.05).toInt())
                    } else {
                        ColorUtils.setAlphaComponent(Color.WHITE, (255 * 0.1).toInt())
                    }
                )
                widgetItemView.trendItemView.setShadowColors(colors[1], colors[2], lightTheme)
                widgetItemView.trendItemView.setTextColors(
                    color.textColor,
                    ColorUtils.setAlphaComponent(
                        color.textColor,
                        (255 * 0.6).toInt()
                    ),
                    ColorUtils.setAlphaComponent(
                        ContextCompat.getColor(
                            context,
                            if (lightTheme) R.color.colorTextDark2nd else R.color.colorTextLight2nd
                        ),
                        (255 * 0.6).toInt()
                    )
                )
                widgetItemView.trendItemView.setHistogramAlpha(if (lightTheme) 0.2f else 0.5f)
                widgetItemView.setBottomIconDrawable(null)
                widgetItemView.setTextColors(color.textColor, color.secondaryTextColor)
            }
        }
        return drawableView
    }

    @WorkerThread
    fun getRemoteViews(
        context: Context,
        location: Location?,
        width: Int,
        cardStyle: String?,
        cardAlpha: Int,
        textColor: String?,
        height: Int? = null,
        daily: Boolean = false,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_remote)
        val color = WidgetColor(
            context,
            cardStyle!!,
            textColor!!,
            location?.isDaylight ?: true
        )
        val compactHeight = height?.takeIf {
            it > 0 && it < context.resources.getDimensionPixelSize(R.dimen.widget_grid_2)
        }
        val drawableView = getDrawableView(
            context,
            location,
            color,
            daily,
            showDailyLows = daily && compactHeight == null
        ) ?: return views
        if (location == null) return views

        val items: Array<WidgetItemView> = arrayOf(
            drawableView.findViewById(R.id.widget_trend_hourly_item_1),
            drawableView.findViewById(R.id.widget_trend_hourly_item_2),
            drawableView.findViewById(R.id.widget_trend_hourly_item_3),
            drawableView.findViewById(R.id.widget_trend_hourly_item_4),
            drawableView.findViewById(R.id.widget_trend_hourly_item_5)
        )
        if (compactHeight != null) {
            val edge = context.dpToPx(4f).roundToInt()
            drawableView.setPaddingRelative(edge, drawableView.paddingTop, edge, drawableView.paddingBottom)
        }

        fun measureChart(chartWidth: Int) {
            val contentWidth = chartWidth - drawableView.paddingLeft - drawableView.paddingRight
            val columnWidth = (contentWidth.toFloat() / items.size).coerceAtLeast(1f)
            items.forEach { it.setSize(columnWidth, height, hourly = true) }
            drawableView.forceLayout()
            drawableView.measure(
                View.MeasureSpec.makeMeasureSpec(chartWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
        }

        measureChart(width)
        val measuredHeight = drawableView.measuredHeight
        val scale = if (compactHeight != null && compactHeight < measuredHeight) {
            // The launcher already scales short charts uniformly. Widen the columns before that
            // scale so the chart fills the slot without stretching icons or text.
            (compactHeight.toFloat() / measuredHeight).also { measureChart((width / it).roundToInt()) }
        } else {
            1f
        }
        drawableView.layout(0, 0, drawableView.measuredWidth, drawableView.measuredHeight)
        val bitmapHeight = (drawableView.measuredHeight * scale).roundToInt().coerceAtLeast(1)
        val cache = createBitmap(width, bitmapHeight)
        drawableView.draw(Canvas(cache).apply { scale(scale, scale) })
        val compact = compactHeight != null
        views.setViewVisibility(R.id.widget_remote_drawable, if (compact) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_remote_compact_drawable, if (compact) View.VISIBLE else View.GONE)
        val chart = if (compact) R.id.widget_remote_compact_drawable else R.id.widget_remote_drawable
        views.setImageViewBitmap(chart, cache)
        views.setViewVisibility(R.id.widget_remote_progress, View.GONE)
        color.applyCard(views, R.id.widget_remote_card, cardAlpha)
        setOnClickPendingIntent(context, views, location)
        return views
    }

    private fun buildTemperatureArrayForItem(temps: List<Float?>, index: Int): Array<Float?> {
        val current = temps[index]
        val previous = temps.getOrNull(index - 1)
        val next = temps.getOrNull(index + 1)
        return arrayOf(
            if (previous != null && current != null) (previous + current) * 0.5f else null,
            current,
            if (next != null && current != null) (next + current) * 0.5f else null
        )
    }

    private fun setOnClickPendingIntent(
        context: Context,
        views: RemoteViews,
        location: Location,
    ) {
        views.setOnClickPendingIntent(
            R.id.widget_remote,
            getWeatherPendingIntent(context, location, Widgets.TREND_HOURLY_PENDING_INTENT_CODE_WEATHER)
        )
    }
}
