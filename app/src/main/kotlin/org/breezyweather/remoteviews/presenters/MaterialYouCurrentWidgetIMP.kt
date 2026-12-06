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
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetMaterialYouCompactCurrentProvider
import org.breezyweather.background.receiver.widget.WidgetMaterialYouCurrentProvider
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.options.NotificationTextColor
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.common.WidgetSizeUtils
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.temperature.Temperature
import kotlin.math.min
import kotlin.math.roundToInt

class MaterialYouCurrentWidgetIMP : AbstractRemoteViewsPresenter() {

    companion object {

        fun isEnabled(context: Context): Boolean {
            return AppWidgetManager.getInstance(context).getAppWidgetIds(
                ComponentName(context, WidgetMaterialYouCurrentProvider::class.java)
            ).isNotEmpty() || appWidgetIdsForCompactCurrent(context).isNotEmpty()
        }

        private fun appWidgetIdsForCompactCurrent(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(
                ComponentName(context, WidgetMaterialYouCompactCurrentProvider::class.java)
            )

        fun updateWidgetView(context: Context, location: Location?) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            WidgetAppearance.updateResizableWidgets(
                context,
                ComponentName(context, WidgetMaterialYouCompactCurrentProvider::class.java),
                WidgetAppearance()
            ) { appearance, size ->
                buildCompactRemoteViews(context, location, appearance, size)
            }

            val defaultDimension = context.resources.getDimensionPixelSize(
                R.dimen.widget_material_you_default_size
            ).toDouble()
            val component = ComponentName(context, WidgetMaterialYouCurrentProvider::class.java)
            appWidgetManager.getAppWidgetIds(component).forEach { widgetId ->
                val appearance = WidgetAppearance.read(context, component, widgetId) ?: WidgetAppearance()
                val views = WidgetSizeUtils.initializeRemoteViews(appWidgetManager, widgetId) { widgetSize ->
                    val remoteViews = buildSquareRemoteViews(context, location, appearance, widgetSize)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val size = min(min(widgetSize.widthPx, widgetSize.heightPx).toDouble(), defaultDimension)
                            .toFloat()
                        remoteViews.setViewLayoutWidth(
                            R.id.widget_material_you_current,
                            size,
                            TypedValue.COMPLEX_UNIT_PX
                        )
                        remoteViews.setViewLayoutHeight(
                            R.id.widget_material_you_current,
                            size,
                            TypedValue.COMPLEX_UNIT_PX
                        )
                    }
                    remoteViews
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        internal fun buildSquareRemoteViews(
            context: Context,
            location: Location?,
            appearance: WidgetAppearance,
            widgetSize: WidgetSize,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_material_you_current)
            val color = WidgetColor(context, appearance.background, appearance.textColor, location?.isDaylight ?: true)
            val background = if (color.showCard) {
                R.drawable.widget_m3_current_background
            } else {
                android.R.color.transparent
            }
            views.setInt(R.id.widget_material_you_current, "setBackgroundResource", background)
            color.applyTextColor(views, R.id.widget_material_you_current_currentTemperature)
            return buildRemoteViews(context, views, location, widgetSize)
        }

        internal fun buildCompactRemoteViews(
            context: Context,
            location: Location?,
            appearance: WidgetAppearance,
            size: WidgetSize = WidgetSize(152f, 64f),
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_material_you_compact_current)
            val density = context.resources.displayMetrics.density
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val roomy = size.widthPx >= 138 * density && size.heightPx >= 64 * density
                val iconSize = if (roomy) 48f else 38f
                val temperatureHeight = if (roomy) 46f else 35f
                val rangeTextSize = if (roomy) 14f else 13f
                views.setViewLayoutWidth(R.id.widget_compact_current_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(R.id.widget_compact_current_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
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

            views.setTextViewText(
                R.id.widget_compact_current_temperature,
                current?.temperature?.temperature?.format() ?: context.getString(R.string.widget_ellipsis)
            )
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

        private fun buildRemoteViews(
            context: Context,
            views: RemoteViews,
            location: Location?,
            widgetSize: WidgetSize,
        ): RemoteViews {
            val weather = location?.weather ?: return views

            val provider = ResourcesProviderFactory.newInstance
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

            // current.
            weather.current?.weatherCode?.let {
                views.setViewVisibility(R.id.widget_material_you_current_currentIcon, View.VISIBLE)
                views.setImageViewUri(
                    R.id.widget_material_you_current_currentIcon,
                    ResourceHelper.getWidgetNotificationIconUri(
                        provider,
                        it,
                        location.isDaylight,
                        false,
                        NotificationTextColor.LIGHT
                    )
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val defaultDimension = context.resources.getDimensionPixelSize(
                        R.dimen.widget_material_you_default_size
                    ).toDouble()
                    var ratio = min(
                        defaultDimension,
                        min(widgetSize.heightPx, widgetSize.widthPx).toDouble()
                    ).div(defaultDimension)
                    val iconDimension = context.resources.getDimensionPixelSize(
                        R.dimen.widget_material_you_current_default_icon_size
                    )
                    val ratioIcon = ((iconDimension * ratio).roundToInt()).toFloat()
                    views.setViewLayoutWidth(
                        R.id.widget_material_you_current_currentIcon,
                        ratioIcon,
                        TypedValue.COMPLEX_UNIT_PX
                    )
                    views.setViewLayoutHeight(
                        R.id.widget_material_you_current_currentIcon,
                        ratioIcon,
                        TypedValue.COMPLEX_UNIT_PX
                    )
                    if (ratio < 1.0) {
                        ratio *= 0.7
                    }
                    val iconMarginDimension = context.resources.getDimensionPixelSize(
                        R.dimen.widget_material_you_current_default_icon_margin
                    ).toDouble()
                    val ratioIconMargin = (iconMarginDimension * ratio).toInt().toFloat()
                    views.setViewLayoutMargin(
                        R.id.widget_material_you_current_currentIcon,
                        RemoteViews.MARGIN_BOTTOM,
                        ratioIconMargin,
                        TypedValue.COMPLEX_UNIT_PX
                    )
                    views.setViewLayoutMargin(
                        R.id.widget_material_you_current_currentIcon,
                        RemoteViews.MARGIN_START,
                        ratioIconMargin,
                        TypedValue.COMPLEX_UNIT_PX
                    )
                }
            } ?: views.setViewVisibility(R.id.widget_material_you_current_currentIcon, View.INVISIBLE)

            val temperatureText = weather.current?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            )
            views.setTextViewText(
                R.id.widget_material_you_current_currentTemperature,
                temperatureText
            )

            views.setTextViewTextSize(
                R.id.widget_material_you_current_currentTemperature,
                TypedValue.COMPLEX_UNIT_DIP,
                if ((temperatureText?.length ?: 0) > 1) 62.0f else 70.0f
            )

            // pending intent.
            views.setOnClickPendingIntent(
                R.id.widget_material_you_current,
                getWeatherPendingIntent(
                    context,
                    location,
                    Widgets.MATERIAL_YOU_CURRENT_PENDING_INTENT_CODE_WEATHER
                )
            )

            return views
        }
    }
}
