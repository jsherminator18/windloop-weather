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

package org.breezyweather.domain.settings

import android.content.Context
import android.os.Build
import breezyweather.domain.source.SourceFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.breezyweather.BreezyWeather
import org.breezyweather.BuildConfig
import org.breezyweather.common.bus.EventBus
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.options.DarkMode
import org.breezyweather.common.options.NotificationStyle
import org.breezyweather.common.options.UpdateInterval
import org.breezyweather.common.options.WidgetWeekIconMode
import org.breezyweather.common.options.appearance.BackgroundAnimationMode
import org.breezyweather.common.options.appearance.CardDisplay
import org.breezyweather.common.options.appearance.DailyTrendDisplay
import org.breezyweather.common.options.appearance.HourlyTrendDisplay
import org.breezyweather.unit.distance.DistanceUnit
import org.breezyweather.unit.precipitation.PrecipitationUnit
import org.breezyweather.unit.pressure.PressureUnit
import org.breezyweather.unit.speed.SpeedUnit
import org.breezyweather.unit.temperature.TemperatureUnit

class SettingsChangedMessage

internal data class AvailableAppUpdate(val link: String, val versionLabel: String?)

class SettingsManager private constructor(
    context: Context,
) {

    companion object {

        @Volatile
        private var instance: SettingsManager? = null

        fun getInstance(context: Context): SettingsManager {
            if (instance == null) {
                synchronized(SettingsManager::class) {
                    if (instance == null) {
                        instance = SettingsManager(context)
                    }
                }
            }
            return instance!!
        }

        const val DEFAULT_CARD_DISPLAY = "nowcast&radar" +
            "&daily_forecast" +
            "&hourly_forecast" +
            "&precipitation" +
            "&wind" +
            "&air_quality" +
            "&pollen" +
            "&humidity" +
            "&uv" +
            "&visibility" +
            "&pressure" +
            "&sun" +
            "&moon"
        const val DEFAULT_DAILY_TREND_DISPLAY = "temperature"
        const val DEFAULT_HOURLY_TREND_DISPLAY = "temperature"

        const val DEFAULT_TODAY_FORECAST_TIME = "07:00"
        const val DEFAULT_TOMORROW_FORECAST_TIME = "21:00"
        private const val RADAR_PALETTE_KEY = "radar_palette"
    }

    private val config = ConfigStore(context)

    // App updates
    var lastVersionCode: Int
        set(value) {
            config.edit().putInt("last_version_code", value).apply()
        }
        get() = config.getInt("last_version_code", 0)

    var isAppUpdateCheckEnabled: Boolean
        set(value) {
            config.edit().putBoolean("app_update_check_switch", value).apply()
        }
        get() = config.getBoolean("app_update_check_switch", false)

    var isAppUpdateNotificationEnabled: Boolean
        set(value) {
            config.edit().putBoolean("app_update_notification_switch", value).apply()
        }
        get() = config.getBoolean("app_update_notification_switch", isAppUpdateCheckEnabled)

    internal var availableAppUpdate: AvailableAppUpdate?
        set(value) {
            config.edit()
                .putInt("app_update_checked_version", BuildConfig.VERSION_CODE)
                .putString("app_update_available_link", value?.link)
                .putString("app_update_available_version_label", value?.versionLabel)
                .apply()
        }
        get() = config.getString("app_update_available_link", null)
            .takeIf { config.getInt("app_update_checked_version", -1) == BuildConfig.VERSION_CODE }
            ?.let { AvailableAppUpdate(it, config.getString("app_update_available_version_label", null)) }

    var pendingBetaAppUpdate: String?
        set(value) {
            config.edit().putString("pending_beta_app_update", value).apply()
        }
        get() = config.getString("pending_beta_app_update", null)

    var isBetaAutoInstallEnabled: Boolean
        set(value) {
            config.edit().putBoolean("beta_auto_install", value).apply()
        }
        // Follows automatic checks until the user makes a choice, including on existing installs.
        get() = config.getBoolean("beta_auto_install", isAppUpdateCheckEnabled)

    /** Version that was installed when a silent update was last tried, or 0 if none was. */
    var silentUpdateTriedFromVersion: Int
        set(value) {
            config.edit().putInt("silent_update_tried_from_version", value).apply()
        }
        get() = config.getInt("silent_update_tried_from_version", 0)

    var isAppUpdateCheckPromptAlreadyAsked: Boolean
        set(value) {
            config.edit().putBoolean("app_update_check_prompt", value).apply()
        }
        get() = config.getBoolean("app_update_check_prompt", false)

    var appUpdateCheckLastTimestamp: Long
        set(value) {
            config.edit().putLong("app_update_check_last_timestamp", value).apply()
        }
        get() = config.getLong("app_update_check_last_timestamp", 0)

    // Weather updates
    var weatherUpdateLastTimestamp: Long
        set(value) {
            config.edit().putLong("weather_update_last_timestamp", value).apply()
        }
        get() = config.getLong("weather_update_last_timestamp", 0)

    var weatherManualUpdateLastTimestamp: Long
        set(value) {
            config.edit().putLong("weather_manual_update_last_timestamp", value).apply()
        }
        get() = config.getLong("weather_manual_update_last_timestamp", 0)

    var weatherManualUpdateLastLocationId: String
        set(value) {
            config.edit().putString("weather_manual_update_last_location_id", value).apply()
        }
        get() = config.getString("weather_manual_update_last_location_id", null) ?: ""

    // basic.
    var isAlertPushEnabled: Boolean
        set(value) {
            config.edit().putBoolean("alert_notification_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("alert_notification_switch", true)

    var isPrecipitationPushEnabled: Boolean
        set(value) {
            config.edit().putBoolean("precipitation_notification_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("precipitation_notification_switch", false)

    var updateInterval: UpdateInterval
        set(value) {
            config.edit().putString("refresh_rate", value.id).apply()
            notifySettingsChanged()
        }
        get() = UpdateInterval.getInstance(
            config.getString("refresh_rate", null)
                ?: (if (BreezyWeather.instance.debugMode) "never" else "1:30")
        )

    var refreshWeatherOnAppOpen: Boolean
        set(value) {
            config.edit().putBoolean("refresh_weather_on_app_open", value).apply()
        }
        get() = config.getBoolean("refresh_weather_on_app_open", true)

    var ignoreUpdatesWhenBatteryLow: Boolean
        set(value) {
            config.edit().putBoolean("refresh_ignore_battery_low", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("refresh_ignore_battery_low", true)

    var darkMode: DarkMode
        set(value) {
            config.edit().putString("dark_mode", value.id).apply()
            notifySettingsChanged()
        }
        get() = DarkMode.getInstance(
            config.getString("dark_mode", null) ?: "system"
        )

    // Default config is: follow system on Android 10+ (disabled), automatic day/night switch (enabled)
    // on Android < 10 where dark mode doesn’t exist natively
    var dayNightModeForLocations: Boolean
        set(value) {
            config.edit().putBoolean("day_night_mode_locations", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("day_night_mode_locations", Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)

    // service providers.
    var locationSource: String
        set(value) {
            config.edit().putString("location_service", value).apply()
            notifySettingsChanged()
        }
        get() = config.getString("location_service", null) ?: BuildConfig.DEFAULT_LOCATION_SOURCE

    fun getWeatherSource(feature: SourceFeature): String {
        val default = if (feature == SourceFeature.FORECAST) BuildConfig.DEFAULT_FORECAST_SOURCE else "auto"
        return config.getString(weatherSourceKey(feature), null) ?: default
    }

    fun setWeatherSource(feature: SourceFeature, sourceId: String) {
        config.edit().putString(weatherSourceKey(feature), sourceId).apply()
        notifySettingsChanged()
    }

    // Keep preferences separate from the provider IDs that describe cached weather.
    fun getWeatherSourceOverride(locationId: String, feature: SourceFeature): String? =
        storedWeatherSourceOverride(locationId, feature)?.takeUnless { it == "auto" }

    @Synchronized
    fun setWeatherSourceOverride(locationId: String, feature: SourceFeature, sourceId: String?) {
        val override = sourceId?.takeUnless { it == "auto" }
        if (storedWeatherSourceOverride(locationId, feature) == override) return
        config.edit().apply {
            putString(weatherSourceOverrideKey(locationId, feature), override)
            if (feature == SourceFeature.REVERSE_GEOCODING) {
                putBoolean(addressRefreshKey(locationId), true)
            }
        }.apply()
        notifySettingsChanged()
    }

    fun needsLocationAddressRefresh(locationId: String): Boolean =
        config.getBoolean(addressRefreshKey(locationId), false) ||
            storedWeatherSourceOverride(locationId, SourceFeature.REVERSE_GEOCODING) == "auto"

    @Synchronized
    fun completeLocationAddressRefresh(locationId: String, addressOverride: String?) {
        val feature = SourceFeature.REVERSE_GEOCODING
        if (getWeatherSourceOverride(locationId, feature) == addressOverride) {
            config.edit().apply {
                remove(addressRefreshKey(locationId))
                if (storedWeatherSourceOverride(locationId, feature) == "auto") {
                    remove(weatherSourceOverrideKey(locationId, feature))
                }
            }.apply()
        }
    }

    // Set while a location shows an offline address because its address provider failed.
    fun needsLocationAddressRetry(locationId: String): Boolean =
        config.getBoolean(addressRetryKey(locationId), false)

    fun setLocationAddressRetry(locationId: String, needed: Boolean) {
        if (needsLocationAddressRetry(locationId) == needed) return
        config.edit().apply {
            if (needed) putBoolean(addressRetryKey(locationId), true) else remove(addressRetryKey(locationId))
        }.apply()
    }

    private fun storedWeatherSourceOverride(locationId: String, feature: SourceFeature): String? =
        config.getString(weatherSourceOverrideKey(locationId, feature), null)

    private fun addressRetryKey(locationId: String): String = "location_address_retry:$locationId"

    private fun addressRefreshKey(locationId: String): String = "location_address_refresh:$locationId"

    private fun weatherSourceOverrideKey(locationId: String, feature: SourceFeature): String =
        "location_weather_source_${feature.name}:$locationId"

    private fun weatherSourceKey(feature: SourceFeature): String =
        if (feature == SourceFeature.FORECAST) "default_weather_source" else "weather_source_${feature.name}"

    var openMeteoDefaultModelId: String?
        set(value) {
            if (value == openMeteoDefaultModelId) return
            config.edit()
                .putString("open_meteo_default_model", value)
                .putLong("open_meteo_default_model_changed_at", System.currentTimeMillis())
                .apply()
            notifySettingsChanged()
        }
        get() = config.getString("open_meteo_default_model", null)

    fun getOpenMeteoModelOverride(locationId: String, legacyModelIds: String?): String? =
        config.getString("open_meteo_model:$locationId", legacyModelIds)?.takeIf { it.isNotBlank() }

    fun setOpenMeteoModelOverride(locationId: String, modelId: String?) {
        // An empty value explicitly restores inheritance for locations with a legacy model.
        config.edit()
            .putString("open_meteo_model:$locationId", modelId.orEmpty())
            .putLong("open_meteo_model_changed_at:$locationId", System.currentTimeMillis())
            .apply()
        notifySettingsChanged()
    }

    fun openMeteoModelChangedAt(locationId: String, usesAppDefault: Boolean): Long {
        val localChange = config.getLong("open_meteo_model_changed_at:$locationId", 0)
        return if (usesAppDefault) {
            maxOf(localChange, config.getLong("open_meteo_default_model_changed_at", 0))
        } else {
            localChange
        }
    }

    var radarSource: String
        set(value) {
            config.edit().putString("radar_source", value).apply()
            notifySettingsChanged()
        }
        get() = config.getString("radar_source", null) ?: BuildConfig.DEFAULT_RADAR_SOURCE

    private val _radarPalette = MutableStateFlow(config.getString(RADAR_PALETTE_KEY, null))
    val radarPalette = _radarPalette.asStateFlow()

    fun setRadarPalette(palette: String) {
        config.edit().putString(RADAR_PALETTE_KEY, palette).apply()
        _radarPalette.value = palette
    }

    fun mapLayerOpacity(layer: String, defaultOpacity: Float): Float =
        config.getFloat("map_layer_opacity:$layer", defaultOpacity)

    fun setMapLayerOpacity(layer: String, opacity: Float) {
        config.edit().putFloat("map_layer_opacity:$layer", opacity).apply()
    }

    // unit.
    var temperatureUnit: TemperatureUnit?
        set(value) {
            config.edit().putString("temperature_unit", value?.id ?: "auto").apply()
            notifySettingsChanged()
        }
        get() = TemperatureUnit.getUnit(config.getString("temperature_unit", "auto") ?: "auto")

    fun getTemperatureUnit(context: Context): TemperatureUnit {
        return temperatureUnit ?: TemperatureUnit.getDefaultUnit(context.currentLocale)
    }

    var distanceUnit: DistanceUnit?
        set(value) {
            config.edit().putString("distance_unit", value?.id ?: "auto").apply()
            notifySettingsChanged()
        }
        get() = DistanceUnit.getUnit(config.getString("distance_unit", "auto") ?: "auto")

    fun getDistanceUnit(context: Context): DistanceUnit {
        return distanceUnit ?: DistanceUnit.getDefaultUnit(context.currentLocale)
    }

    var precipitationUnit: PrecipitationUnit?
        set(value) {
            config.edit().putString("precipitation_unit", value?.id ?: "auto").apply()
            notifySettingsChanged()
        }
        get() = PrecipitationUnit.getUnit(config.getString("precipitation_unit", "auto") ?: "auto")

    fun getPrecipitationUnit(context: Context): PrecipitationUnit {
        return precipitationUnit ?: PrecipitationUnit.getDefaultUnit(context.currentLocale)
    }

    fun getSnowfallUnit(context: Context): PrecipitationUnit {
        return precipitationUnit ?: PrecipitationUnit.getDefaultSnowfallUnit(context.currentLocale)
    }

    var speedUnit: SpeedUnit?
        set(value) {
            config.edit().putString("speed_unit", value?.id ?: "auto").apply()
            notifySettingsChanged()
        }
        get() = SpeedUnit.getUnit(config.getString("speed_unit", "auto") ?: "auto")

    fun getSpeedUnit(context: Context): SpeedUnit {
        return speedUnit ?: SpeedUnit.getDefaultUnit(context.currentLocale)
    }

    var pressureUnit: PressureUnit?
        set(value) {
            config.edit().putString("pressure_unit", value?.id ?: "auto").apply()
            notifySettingsChanged()
        }
        get() = PressureUnit.getUnit(config.getString("pressure_unit", "auto") ?: "auto")

    fun getPressureUnit(context: Context): PressureUnit {
        return pressureUnit ?: PressureUnit.getDefaultUnit(context.currentLocale)
    }

    // appearance.
    var iconProvider: String
        set(value) {
            config
                .edit()
                .putString("iconProvider", value)
                .apply()
            notifySettingsChanged()
        }
        get() = config.getString("iconProvider", BreezyWeather.instance.packageName) ?: ""

    var cardDisplayList: List<CardDisplay>
        set(value) {
            config
                .edit()
                .putString("card_display", CardDisplay.toValue(value))
                .apply()
        }
        get() = CardDisplay
            .toCardDisplayList(
                config.getString("card_display", DEFAULT_CARD_DISPLAY)
            )
            .toMutableList()

    var dailyTrendDisplayList: List<DailyTrendDisplay>
        set(value) {
            config
                .edit()
                .putString("daily_trend_display", DailyTrendDisplay.toValue(value))
                .apply()
            notifySettingsChanged()
        }
        get() = DailyTrendDisplay
            .toDailyTrendDisplayList(
                config.getString("daily_trend_display", DEFAULT_DAILY_TREND_DISPLAY)
            )
            .toMutableList()

    var hourlyTrendDisplayList: List<HourlyTrendDisplay>
        set(value) {
            config
                .edit()
                .putString("hourly_trend_display", HourlyTrendDisplay.toValue(value))
                .apply()
            notifySettingsChanged()
        }
        get() = HourlyTrendDisplay
            .toHourlyTrendDisplayList(
                config.getString("hourly_trend_display", DEFAULT_HOURLY_TREND_DISPLAY)
            )
            .toMutableList()

    var mainScreenBackgroundEnabled: Boolean
        set(value) {
            config.edit().putBoolean("main_screen_background", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("main_screen_background", true)

    var isTrendHorizontalLinesEnabled: Boolean
        set(value) {
            config.edit().putBoolean("trend_horizontal_line_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("trend_horizontal_line_switch", false)

    var backgroundAnimationMode: BackgroundAnimationMode
        set(value) {
            config.edit().putString("background_animation_mode", value.id).apply()
            notifySettingsChanged()
        }
        get() = BackgroundAnimationMode.getInstance(
            config.getString("background_animation_mode", "system") ?: ""
        )

    var isGravitySensorEnabled: Boolean
        set(value) {
            config.edit().putBoolean("gravity_sensor_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("gravity_sensor_switch", false)

    var isCardsFadeInEnabled: Boolean
        set(value) {
            config.edit().putBoolean("list_animation_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("list_animation_switch", true)

    var isElementsAnimationEnabled: Boolean
        set(value) {
            config.edit().putBoolean("item_animation_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("item_animation_switch", true)

    var languageUpdateLastTimestamp: Long
        set(value) {
            config.edit().putLong("language_update_last_timestamp", value).apply()
        }
        get() = config.getLong("language_update_last_timestamp", 0)

    var alternateCalendar: String
        set(value) {
            config.edit().putString("calendar_alternate", value).apply()
        }
        get() = config.getString("calendar_alternate", null) ?: ""

    // forecast.
    var isTodayForecastEnabled: Boolean
        set(value) {
            config.edit().putBoolean("timing_forecast_switch_today", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("timing_forecast_switch_today", false)

    var todayForecastTime: String
        set(value) {
            config.edit().putString("forecast_time_today", value).apply()
            notifySettingsChanged()
        }
        get() = config
            .getString("forecast_time_today", DEFAULT_TODAY_FORECAST_TIME)
            ?: DEFAULT_TODAY_FORECAST_TIME

    var isTomorrowForecastEnabled: Boolean
        set(value) {
            config.edit().putBoolean("timing_forecast_switch_tomorrow", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("timing_forecast_switch_tomorrow", false)

    var tomorrowForecastTime: String
        set(value) {
            config.edit().putString("forecast_time_tomorrow", value).apply()
            notifySettingsChanged()
        }
        get() = config
            .getString("forecast_time_tomorrow", DEFAULT_TOMORROW_FORECAST_TIME)
            ?: DEFAULT_TOMORROW_FORECAST_TIME

    // widget.

    var widgetWeekIconMode: WidgetWeekIconMode
        set(value) {
            config.edit().putString("widget_week_icon_mode", value.id).apply()
            notifySettingsChanged()
        }
        get() = WidgetWeekIconMode.getInstance(
            config.getString("widget_week_icon_mode", "auto") ?: ""
        )

    var isWidgetUsingMonochromeIcons: Boolean
        set(value) {
            config.edit().putBoolean("widget_monochrome_icons", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("widget_monochrome_icons", false)

    // notification widget
    var isWidgetNotificationEnabled: Boolean
        set(value) {
            config.edit().putBoolean("notification_widget_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("notification_widget_switch", false)

    var isWidgetNotificationPersistent: Boolean
        set(value) {
            config.edit().putBoolean("notification_widget_persistent_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("notification_widget_persistent_switch", true)

    var widgetNotificationStyle: NotificationStyle
        set(value) {
            config.edit().putString("notification_widget_style", value.id).apply()
            notifySettingsChanged()
        }
        get() = NotificationStyle.getInstance(
            config.getString("notification_widget_style", "daily") ?: ""
        )

    var isWidgetNotificationTemperatureIconEnabled: Boolean
        set(value) {
            config.edit().putBoolean("notification_widget_temp_icon_switch", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("notification_widget_temp_icon_switch", false)

    var isWidgetNotificationUsingFeelsLike: Boolean
        set(value) {
            config.edit().putBoolean("notification_widget_feelslike", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("notification_widget_feelslike", false)

    var useNumberFormatter: Boolean
        set(value) {
            config.edit().putBoolean("use_number_formatter", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("use_number_formatter", true)

    var useMeasureFormat: Boolean
        set(value) {
            config.edit().putBoolean("use_measure_format", value).apply()
            notifySettingsChanged()
        }
        get() = config.getBoolean("use_measure_format", true)

    private fun notifySettingsChanged() {
        EventBus
            .instance
            .with(SettingsChangedMessage::class.java)
            .postValue(SettingsChangedMessage())
    }
}
