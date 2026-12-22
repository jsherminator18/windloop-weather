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
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.options.NotificationTextColor
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.temperature.Temperature
import kotlin.math.roundToInt

class MaterialYouCurrentWidgetIMP : AbstractRemoteViewsPresenter() {

    companion object {

        internal fun buildCompactRemoteViews(
            context: Context,
            location: Location?,
            appearance: WidgetAppearance,
            size: WidgetSize = WidgetSize(152f, 64f),
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_material_you_compact_current)
            val density = context.resources.displayMetrics.density
            val roomy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                size.widthPx >= 138 * density && size.heightPx >= 64 * density
            val iconSize = if (roomy) 48f else 38f
            val temperatureWidth = if (roomy) 78f else 60f
            val temperatureHeight = if (roomy) 46f else 35f
            val rangeTextSize = if (roomy) 14f else 13f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setViewLayoutWidth(R.id.widget_compact_current_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(R.id.widget_compact_current_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutWidth(
                    R.id.widget_compact_current_temperatures,
                    temperatureWidth,
                    TypedValue.COMPLEX_UNIT_DIP
                )
                views.setViewLayoutHeight(
                    R.id.widget_compact_current_temperature,
                    temperatureHeight,
                    TypedValue.COMPLEX_UNIT_DIP
                )
                views.setTextViewTextSize(R.id.widget_compact_current_high, TypedValue.COMPLEX_UNIT_SP, rangeTextSize)
                views.setTextViewTextSize(R.id.widget_compact_current_low, TypedValue.COMPLEX_UNIT_SP, rangeTextSize)
            }
            val color = WidgetColor(context, appearance.background, appearance.textColor, location?.isDaylight ?: true)
            views.setInt(R.id.widget_compact_current, "setBackgroundResource", getCardBackgroundId(color))
            color.applyTextColor(views, R.id.widget_compact_current_temperature)
            color.applyTextColor(views, R.id.widget_compact_current_high)
            color.applyTextColor(views, R.id.widget_compact_current_low, secondary = true)
            val weather = location?.weather
            val current = weather?.current
            val today = location?.let { selectedLocation ->
                weather?.dailyForecast?.firstOrNull { it.isToday(selectedLocation) }
            }
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

            fun Temperature.format(): String = formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )

            val iconId = R.id.widget_compact_current_icon
            val weatherCode = current?.weatherCode
            if (location != null && weatherCode != null) {
                views.setImageViewUri(
                    iconId,
                    ResourceHelper.getWidgetNotificationIconUri(
                        ResourcesProviderFactory.newInstance,
                        weatherCode,
                        location.isDaylight,
                        false,
                        NotificationTextColor.LIGHT
                    )
                )
                views.setContentDescription(iconId, current.weatherText)
                views.setViewVisibility(R.id.widget_compact_current_icon_container, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_compact_current_icon_container, View.GONE)
            }

            val currentTemperature = current?.temperature?.temperature?.format()
                ?: context.getString(R.string.widget_ellipsis)
            views.setTextViewText(R.id.widget_compact_current_temperature, currentTemperature)
            views.setContentDescription(R.id.widget_compact_current_temperature, currentTemperature)
            val high = today?.day?.temperature?.temperature?.format()
            val low = today?.night?.temperature?.temperature?.format()
            views.setTextViewText(R.id.widget_compact_current_high, high)
            views.setTextViewText(R.id.widget_compact_current_low, low)
            views.setContentDescription(
                R.id.widget_compact_current_high,
                high?.let { context.getString(R.string.widget_temperature_high, it) }
            )
            views.setContentDescription(
                R.id.widget_compact_current_low,
                low?.let { context.getString(R.string.widget_temperature_low, it) }
            )
            views.setViewVisibility(R.id.widget_compact_current_high, if (high == null) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_compact_current_low, if (low == null) View.GONE else View.VISIBLE)
            views.setViewVisibility(
                R.id.widget_compact_current_range_gap,
                if (high != null && low != null) View.VISIBLE else View.GONE
            )
            // Let the root's center gravity position the entire group, independent of the temperature text.
            val iconWidth = if (weatherCode != null) {
                (iconSize * density).roundToInt() + (4 * density).roundToInt()
            } else {
                0
            }
            val space = (size.widthPx - iconWidth - (temperatureWidth * density).roundToInt()).coerceAtLeast(0)
            val horizontal = minOf((4 * density).roundToInt(), space / 2)
            val vertical = (2 * density).roundToInt()
            views.setViewPadding(R.id.widget_compact_current, horizontal, vertical, horizontal, vertical)
            views.setOnClickPendingIntent(
                R.id.widget_compact_current,
                getWeatherPendingIntent(
                    context,
                    location,
                    Widgets.MATERIAL_YOU_COMPACT_CURRENT_PENDING_INTENT_CODE_WEATHER
                )
            )
            return views
        }
    }
}
