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

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Weather
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetTextProvider
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getFormattedMediumDayAndMonthInAdditionalCalendar
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.getShortWeekdayDayMonth
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.spToPx
import org.breezyweather.common.source.PollenIndexSource
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getIndex
import org.breezyweather.domain.weather.model.getName
import org.breezyweather.domain.weather.model.getShortDescription
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetLayout
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.formatting.format
import org.breezyweather.unit.temperature.TemperatureUnit
import java.util.Date

object TextWidgetIMP : AbstractRemoteViewsPresenter() {

    fun updateWidgetView(
        context: Context,
        location: Location?,
        pollenIndexSource: PollenIndexSource?,
    ) {
        val config = getWidgetConfig(context, context.getString(R.string.sp_widget_text_setting))
        WidgetAppearance.updateResizableWidgets(
            context,
            ComponentName(context, WidgetTextProvider::class.java),
            config.appearance()
        ) { appearance, size ->
            getRemoteViews(
                context,
                location,
                appearance.background,
                appearance.opacity,
                appearance.textColor,
                size,
                config.alignEnd,
                config.hideSubtitle,
                config.subtitleData,
                pollenIndexSource
            )
        }
    }

    fun getRemoteViews(
        context: Context,
        location: Location?,
        cardStyle: String?,
        cardAlpha: Int,
        textColor: String?,
        size: WidgetSize?,
        alignEnd: Boolean,
        hideHeader: Boolean,
        subtitleData: String?,
        pollenIndexSource: PollenIndexSource?,
    ): RemoteViews {
        val fit = WidgetLayout.TEXT.fit(size, context.resources.configuration.fontScale)
        val textSize = fit.textSize
        val views = RemoteViews(
            context.packageName,
            if (alignEnd) R.layout.widget_text_end else R.layout.widget_text
        )
        val color = WidgetColor(context, cardStyle!!, textColor!!, location?.isDaylight ?: true)
        color.applyCard(views, R.id.widget_text_card, cardAlpha)
        val weather = location?.weather ?: return views
        val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

        val showDetails = !hideHeader && !fit.compactHeight
        val subtitle = getTimeText(context, location, weather, subtitleData, temperatureUnit, pollenIndexSource)
        val temperature = weather.current?.temperature?.temperature?.formatMeasure(
            context,
            temperatureUnit,
            valueWidth = UnitWidth.NARROW,
            unitWidth = UnitWidth.NARROW
        )
        val bounds = size?.takeIf { it.widthDp > 0 && it.heightDp > 0 } ?: WidgetLayout.TEXT.defaultSize
        val height = context.dpToPx(bounds.heightDp)
        val contentSize = context.resources.getDimension(R.dimen.widget_content_text_size) * textSize / 100f
        val lineHeight = contentSize * 1.25f
        val showSubtitle = !subtitle.isNullOrBlank() &&
            (hideHeader || showDetails || height >= context.dpToPx(34f) + lineHeight)
        views.apply {
            setViewVisibility(R.id.widget_text_date, if (showDetails) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_text_weather, if (showDetails) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_text_temperature, if (hideHeader) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.widget_text_subtitle, if (showSubtitle) View.VISIBLE else View.GONE)

            if (showDetails) {
                val dateFormat = getShortWeekdayDayMonth(context)
                setString(R.id.widget_text_date, "setTimeZone", location.timeZone.id)
                setCharSequence(R.id.widget_text_date, "setFormat12Hour", dateFormat)
                setCharSequence(R.id.widget_text_date, "setFormat24Hour", dateFormat)
                setTextViewText(
                    R.id.widget_text_weather,
                    weather.current?.weatherText ?: context.getString(R.string.null_data_text)
                )
                setTextViewTextSize(R.id.widget_text_date, TypedValue.COMPLEX_UNIT_PX, contentSize)
                setTextViewTextSize(R.id.widget_text_weather, TypedValue.COMPLEX_UNIT_PX, contentSize)
                color.applyTextColor(this, R.id.widget_text_date)
                color.applyTextColor(this, R.id.widget_text_weather)
            }
            if (!hideHeader) {
                // Reserve space for the visible supporting rows and the card's vertical padding.
                val supportingLines = (if (showDetails) 2 else 0) + (if (showSubtitle) 1 else 0)
                val maxHeight = (height - context.dpToPx(12f) - supportingLines * lineHeight) / 1.25f
                val maxWidth = context.dpToPx((bounds.widthDp - 16f).coerceAtLeast(1f))
                val preferredSize = context.spToPx(48) * textSize / 100f
                val labelWidth = Paint().apply { this.textSize = preferredSize }.measureText(temperature.orEmpty())
                val widthLimitedSize = preferredSize * maxWidth / labelWidth.coerceAtLeast(1f)
                val temperatureSize = minOf(preferredSize, widthLimitedSize, maxHeight).coerceAtLeast(1f)
                setTextViewText(R.id.widget_text_temperature, temperature)
                setTextViewTextSize(R.id.widget_text_temperature, TypedValue.COMPLEX_UNIT_PX, temperatureSize)
                color.applyTextColor(this, R.id.widget_text_temperature)
            }
            if (showSubtitle) {
                setTextViewText(R.id.widget_text_subtitle, subtitle)
                setTextViewTextSize(R.id.widget_text_subtitle, TypedValue.COMPLEX_UNIT_PX, contentSize)
                color.applyTextColor(this, R.id.widget_text_subtitle)
            }
        }
        setOnClickPendingIntent(context, views, location)
        return views
    }

    fun isInUse(context: Context): Boolean {
        val widgetIds = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, WidgetTextProvider::class.java))
        return widgetIds != null && widgetIds.isNotEmpty()
    }

    private fun getTimeText(
        context: Context,
        location: Location,
        weather: Weather,
        subtitleData: String?,
        temperatureUnit: TemperatureUnit,
        pollenIndexSource: PollenIndexSource?,
    ): String? {
        return when (subtitleData) {
            "time" -> weather.base.refreshTime?.getFormattedTime(location, context, context.is12Hour)
            "aqi" -> weather.current?.airQuality?.let { airQuality ->
                if (airQuality.getIndex() != null && airQuality.getName(context) != null) {
                    context.getString(
                        R.string.parenthesis,
                        airQuality.getIndex()!!.format(decimals = 0, locale = context.currentLocale),
                        airQuality.getName(context, null)
                    )
                } else {
                    null
                }
            }
            "wind" -> weather.current?.wind?.getShortDescription(context)
            "lunar" -> Date().getFormattedMediumDayAndMonthInAdditionalCalendar(location, context)
            "feels_like" -> weather.current?.temperature?.feelsLikeTemperature?.let {
                context.getString(
                    R.string.temperature_feels_like_with_unit,
                    it.formatMeasure(
                        context,
                        temperatureUnit,
                        valueWidth = UnitWidth.NARROW,
                        unitWidth = UnitWidth.NARROW
                    )
                )
            }
            else -> getCustomSubtitle(context, subtitleData, location, weather, temperatureUnit, pollenIndexSource)
        }
    }

    private fun setOnClickPendingIntent(
        context: Context,
        views: RemoteViews,
        location: Location,
    ) {
        // headerContainer.
        views.setOnClickPendingIntent(
            R.id.widget_text_container,
            getWeatherPendingIntent(context, location, Widgets.TEXT_PENDING_INTENT_CODE_WEATHER)
        )

        // date.
        views.setOnClickPendingIntent(
            R.id.widget_text_date,
            getCalendarPendingIntent(context, Widgets.TEXT_PENDING_INTENT_CODE_CALENDAR)
        )
    }
}
