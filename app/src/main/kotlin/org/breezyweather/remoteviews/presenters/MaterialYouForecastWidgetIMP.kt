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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.graphics.createBitmap
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.common.extensions.dpToPx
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
import kotlin.math.roundToInt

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
    val layout = forecastLayout(size)
    val views = RemoteViews(context.packageName, layout)
    val showDaily = layout == R.layout.widget_material_you_forecast_4x3
    val showHourly = showDaily || layout == R.layout.widget_material_you_forecast_4x2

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
    val icons = mutableMapOf<Pair<WeatherCode, Boolean>, Bitmap>()

    fun forecastIcon(code: WeatherCode, daytime: Boolean) = icons.getOrPut(code to daytime) {
        provider.getWeatherIcon(code, daytime).toCenteredForecastIcon(context.dpToPx(24f).roundToInt().coerceAtLeast(1))
    }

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
    } ?: views.setViewVisibility(
        R.id.widget_material_you_forecast_currentIcon,
        if (layout == R.layout.widget_material_you_forecast_2x1) View.GONE else View.INVISIBLE
    )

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
        if (!showHourly) return@forEachIndexed
        val hour = weather.nextHourlyForecast.getOrNull(i)
        color.applyTextColor(views, hourlyId[0], secondary = true)
        color.applyTextColor(views, hourlyId[2])
        views.setTextViewText(hourlyId[0], hour?.date?.getHour(location, context))
        hour?.weatherCode?.let {
            views.setViewVisibility(hourlyId[1], View.VISIBLE)
            views.setImageViewBitmap(hourlyId[1], forecastIcon(it, hour.isDaylight))
        } ?: views.setViewVisibility(hourlyId[1], View.INVISIBLE)
        views.setCenteredWidgetTemperature(
            hourlyId[2],
            hour?.temperature?.temperature?.formatMeasure(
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
        if (!showDaily) return@forEachIndexed
        val day = weather.dailyForecastStartingToday.getOrNull(i)
        color.applyTextColor(views, dailyId[0], secondary = true)
        color.applyTextColor(views, dailyId[2])
        color.applyTextColor(views, dailyId[3], secondary = true)
        day?.let {
            views.setTextViewText(
                dailyId[0],
                if (it.isToday(location)) {
                    context.getString(R.string.daily_today_short)
                } else {
                    it.getWeek(location, context)
                }
            )
        } ?: views.setTextViewText(dailyId[0], null)
        day?.day?.weatherCode?.let {
            views.setViewVisibility(dailyId[1], View.VISIBLE)
            views.setImageViewBitmap(dailyId[1], forecastIcon(it, true))
        } ?: views.setViewVisibility(dailyId[1], View.INVISIBLE)
        views.setCenteredWidgetTemperature(
            dailyId[2],
            day?.day?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
        )
        views.setCenteredWidgetTemperature(
            dailyId[3],
            day?.night?.temperature?.temperature?.formatMeasure(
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

private fun Drawable.toCenteredForecastIcon(size: Int): Bitmap {
    val bitmap = createBitmap(size, size)
    val width = intrinsicWidth.takeIf { it > 0 } ?: size
    val height = intrinsicHeight.takeIf { it > 0 } ?: size
    val scale = size.toFloat() / maxOf(width, height)
    val scaledWidth = (width * scale).roundToInt()
    val scaledHeight = (height * scale).roundToInt()
    val left = (size - scaledWidth) / 2
    val top = (size - scaledHeight) / 2
    val originalBounds = copyBounds()
    try {
        setBounds(left, top, left + scaledWidth, top + scaledHeight)
        draw(Canvas(bitmap))
    } finally {
        bounds = originalBounds
    }

    // Center the visible artwork. Crescent and cloud icons can lean inside the same image box.
    val pixels = IntArray(size * size)
    bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
    var totalAlpha = 0.0
    var weightedX = 0.0
    var firstX = size
    var lastX = -1
    pixels.forEachIndexed { index, pixel ->
        val alpha = Color.alpha(pixel)
        if (alpha != 0) {
            val x = index % size
            totalAlpha += alpha
            weightedX += (x + 0.5) * alpha
            firstX = minOf(firstX, x)
            lastX = maxOf(lastX, x)
        }
    }
    if (totalAlpha == 0.0) return bitmap
    val shift = (size / 2.0 - weightedX / totalAlpha).roundToInt().coerceIn(-firstX, size - 1 - lastX)
    if (shift == 0) return bitmap
    return createBitmap(size, size).also {
        Canvas(it).drawBitmap(bitmap, shift.toFloat(), 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
