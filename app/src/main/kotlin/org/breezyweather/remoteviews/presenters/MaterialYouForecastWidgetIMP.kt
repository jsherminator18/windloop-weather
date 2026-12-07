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
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetMaterialYouForecastProvider
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getHour
import org.breezyweather.common.options.NotificationTextColor
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getWeek
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.presenters.AbstractRemoteViewsPresenter.WidgetColor
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.formatting.UnitWidth

class MaterialYouForecastWidgetIMP : AbstractRemoteViewsPresenter() {

    companion object {

        fun isEnabled(context: Context): Boolean {
            return AppWidgetManager.getInstance(context).getAppWidgetIds(
                ComponentName(context, WidgetMaterialYouForecastProvider::class.java)
            ).isNotEmpty()
        }

        fun updateWidgetView(context: Context, location: Location?) {
            WidgetAppearance.updateResizableWidgets(
                context,
                ComponentName(context, WidgetMaterialYouForecastProvider::class.java),
                WidgetAppearance()
            ) { appearance, size ->
                buildMaterialYouForecastRemoteViews(context, location, size, appearance)
            }
        }
    }
}

@LayoutRes
internal fun forecastLayout(size: WidgetSize): Int {
    val width = size.widthDp.takeIf { it > 0f } ?: 290f
    val height = size.heightDp.takeIf { it > 0f } ?: 180f
    return when {
        width >= 256f && height >= 218f -> R.layout.widget_material_you_forecast_4x3
        width >= 256f && height >= 146f -> R.layout.widget_material_you_forecast_4x2
        width >= 256f && height >= 85f -> R.layout.widget_material_you_forecast_4x1
        width >= 190f && height >= 144f -> R.layout.widget_material_you_forecast_3x2
        width >= 190f -> R.layout.widget_material_you_forecast_3x1
        width >= 148f && height >= 110f -> R.layout.widget_material_you_forecast_2x2
        width >= 110f -> R.layout.widget_material_you_forecast_2x1
        else -> R.layout.widget_material_you_forecast_1x1
    }
}

internal fun buildMaterialYouForecastRemoteViews(
    context: Context,
    location: Location?,
    size: WidgetSize,
    appearance: WidgetAppearance,
): RemoteViews {
    val views = RemoteViews(context.packageName, forecastLayout(size))

    val dayTime = location?.isDaylight ?: true
    val color = WidgetColor(context, appearance.background, appearance.textColor, dayTime)
    views.setInt(
        android.R.id.background,
        "setBackgroundResource",
        AbstractRemoteViewsPresenter.getCardBackgroundId(color)
    )
    color.applyTextColor(views, R.id.widget_material_you_forecast_city)
    color.applyTextColor(views, R.id.widget_material_you_forecast_currentTemperature)
    color.applyTextColor(views, R.id.widget_material_you_forecast_daytimeTemperature, secondary = true)
    color.applyTextColor(views, R.id.widget_material_you_forecast_nighttimeTemperature, secondary = true)
    color.applyTextColor(views, R.id.widget_material_you_forecast_weatherText, secondary = true)
    color.applyTextColor(views, R.id.widget_material_you_forecast_hourlyHeading, secondary = true)
    color.applyTextColor(views, R.id.widget_material_you_forecast_dailyHeading, secondary = true)
    val weather = location?.weather ?: return views

    val provider = ResourcesProviderFactory.newInstance
    val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

    views.setTextViewText(
        R.id.widget_material_you_forecast_city,
        location.getPlace(context)
    )

    // current.
    weather.current?.weatherCode?.let {
        views.setViewVisibility(R.id.widget_material_you_forecast_currentIcon, View.VISIBLE)
        views.setImageViewUri(
            R.id.widget_material_you_forecast_currentIcon,
            ResourceHelper.getWidgetNotificationIconUri(
                provider,
                it,
                dayTime,
                false,
                NotificationTextColor.LIGHT
            )
        )
    } ?: views.setViewVisibility(R.id.widget_material_you_forecast_currentIcon, View.INVISIBLE)

    views.apply {
        setTextViewText(
            R.id.widget_material_you_forecast_currentTemperature,
            weather.current?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
        setTextViewText(
            R.id.widget_material_you_forecast_daytimeTemperature,
            weather.today?.day?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
        setTextViewText(
            R.id.widget_material_you_forecast_nighttimeTemperature,
            weather.today?.night?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
        setTextViewText(
            R.id.widget_material_you_forecast_weatherText,
            weather.current?.weatherText
        )
    }

    // Hourly
    val hourlyIds = arrayOf(
        arrayOf(
            R.id.widget_material_you_forecast_hour_1,
            R.id.widget_material_you_forecast_hourlyIcon_1,
            R.id.widget_material_you_forecast_hourlyTemperature_1
        ),
        arrayOf(
            R.id.widget_material_you_forecast_hour_2,
            R.id.widget_material_you_forecast_hourlyIcon_2,
            R.id.widget_material_you_forecast_hourlyTemperature_2
        ),
        arrayOf(
            R.id.widget_material_you_forecast_hour_3,
            R.id.widget_material_you_forecast_hourlyIcon_3,
            R.id.widget_material_you_forecast_hourlyTemperature_3
        ),
        arrayOf(
            R.id.widget_material_you_forecast_hour_4,
            R.id.widget_material_you_forecast_hourlyIcon_4,
            R.id.widget_material_you_forecast_hourlyTemperature_4
        ),
        arrayOf(
            R.id.widget_material_you_forecast_hour_5,
            R.id.widget_material_you_forecast_hourlyIcon_5,
            R.id.widget_material_you_forecast_hourlyTemperature_5
        )
    )
    hourlyIds.forEachIndexed { i, hourlyId ->
        color.applyTextColor(views, hourlyId[0], secondary = true)
        color.applyTextColor(views, hourlyId[2])
        views.setTextViewText(hourlyId[0], weather.nextHourlyForecast.getOrNull(i)?.date?.getHour(location, context))
        weather.nextHourlyForecast.getOrNull(i)?.weatherCode?.let {
            views.setViewVisibility(hourlyId[1], View.VISIBLE)
            views.setImageViewUri(
                hourlyId[1],
                ResourceHelper.getWidgetNotificationIconUri(
                    provider,
                    it,
                    weather.nextHourlyForecast[i].isDaylight,
                    false,
                    NotificationTextColor.LIGHT
                )
            )
        } ?: views.setViewVisibility(hourlyId[1], View.INVISIBLE)
        views.setTextViewText(
            hourlyId[2],
            weather.nextHourlyForecast.getOrNull(i)?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
    }

    // Daily
    val dailyIds = arrayOf(
        arrayOf(
            R.id.widget_material_you_forecast_week_1,
            R.id.widget_material_you_forecast_dayIcon_1,
            R.id.widget_material_you_forecast_dayTemperature_1,
            R.id.widget_material_you_forecast_nightTemperature_1
        ),
        arrayOf(
            R.id.widget_material_you_forecast_week_2,
            R.id.widget_material_you_forecast_dayIcon_2,
            R.id.widget_material_you_forecast_dayTemperature_2,
            R.id.widget_material_you_forecast_nightTemperature_2
        ),
        arrayOf(
            R.id.widget_material_you_forecast_week_3,
            R.id.widget_material_you_forecast_dayIcon_3,
            R.id.widget_material_you_forecast_dayTemperature_3,
            R.id.widget_material_you_forecast_nightTemperature_3
        ),
        arrayOf(
            R.id.widget_material_you_forecast_week_4,
            R.id.widget_material_you_forecast_dayIcon_4,
            R.id.widget_material_you_forecast_dayTemperature_4,
            R.id.widget_material_you_forecast_nightTemperature_4
        ),
        arrayOf(
            R.id.widget_material_you_forecast_week_5,
            R.id.widget_material_you_forecast_dayIcon_5,
            R.id.widget_material_you_forecast_dayTemperature_5,
            R.id.widget_material_you_forecast_nightTemperature_5
        )
    )
    // Keep day columns aligned with the hourly row.
    dailyIds.forEachIndexed { i, dailyId ->
        color.applyTextColor(views, dailyId[0], secondary = true)
        color.applyTextColor(views, dailyId[2])
        color.applyTextColor(views, dailyId[3], secondary = true)
        weather.dailyForecastStartingToday.getOrNull(i)?.let {
            views.setTextViewText(
                dailyId[0],
                if (it.isToday(location)) {
                    context.getString(R.string.daily_today_short)
                } else {
                    it.getWeek(location, context)
                }
            )
        } ?: views.setTextViewText(dailyId[0], null)
        weather.dailyForecastStartingToday.getOrNull(i)?.day?.weatherCode?.let {
            views.setViewVisibility(dailyId[1], View.VISIBLE)
            views.setImageViewUri(
                dailyId[1],
                ResourceHelper.getWidgetNotificationIconUri(
                    provider,
                    it,
                    dayTime = true,
                    minimal = false,
                    NotificationTextColor.LIGHT
                )
            )
        } ?: views.setViewVisibility(dailyId[1], View.INVISIBLE)
        views.setTextViewText(
            dailyId[2],
            weather.dailyForecastStartingToday.getOrNull(i)?.day?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
        views.setTextViewText(
            dailyId[3],
            weather.dailyForecastStartingToday.getOrNull(i)?.night?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
    }

    // pending intent.
    views.setOnClickPendingIntent(
        android.R.id.background,
        AbstractRemoteViewsPresenter.getWeatherPendingIntent(
            context,
            location,
            Widgets.MATERIAL_YOU_FORECAST_PENDING_INTENT_CODE_WEATHER
        )
    )

    return views
}
