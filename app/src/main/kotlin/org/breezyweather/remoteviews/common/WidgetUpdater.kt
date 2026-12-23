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

package org.breezyweather.remoteviews.common

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import breezyweather.domain.location.model.Location
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetClockDayVerticalProvider
import org.breezyweather.background.receiver.widget.WidgetMaterialYouCompactCurrentProvider
import org.breezyweather.background.receiver.widget.WidgetMaterialYouForecastProvider
import org.breezyweather.background.receiver.widget.WidgetMultiCityProvider
import org.breezyweather.background.receiver.widget.WidgetTrendHourlyProvider
import org.breezyweather.common.extensions.getTabletListAdaptiveWidth
import org.breezyweather.remoteviews.presenters.AbstractRemoteViewsPresenter.Companion.getWidgetConfig
import org.breezyweather.remoteviews.presenters.ClockDayVerticalWidgetIMP
import org.breezyweather.remoteviews.presenters.HourlyTrendWidgetIMP
import org.breezyweather.remoteviews.presenters.MaterialYouCurrentWidgetIMP
import org.breezyweather.remoteviews.presenters.MultiCityWidgetIMP
import org.breezyweather.remoteviews.presenters.buildMaterialYouForecastRemoteViews
import org.breezyweather.sources.SourceManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val sourceManager: SourceManager,
) {
    private val mutex = Mutex()

    suspend fun savedLocations(): List<Location> = locationRepository.getAllLocations(withParameters = false)

    suspend fun withWidgetWeather(location: Location): Location = location.copy(
        weather = weatherRepository.getWeatherByLocationId(location.formattedId, withMinutely = false)
    )

    fun selectedLocationIds(locations: List<Location>): Set<String> = widgetProviders().flatMap { (info, ids) ->
        ids.flatMap { WidgetLocations.forUpdate(context, info.provider, it, locations) }
    }.toSet()

    /**
     * @param reuseWeather true only when [locations] were just read from the database with their weather
     */
    suspend fun update(
        widgetIds: IntArray? = null,
        locations: List<Location>? = null,
        reuseWeather: Boolean = false,
    ) = mutex.withLock {
        val providers = widgetProviders().mapNotNull { (info, installedIds) ->
            val ids =
                widgetIds?.let { requested -> installedIds.filter { it in requested }.toIntArray() } ?: installedIds
            if (ids.isEmpty()) null else info to ids
        }
        if (providers.isEmpty()) return@withLock
        val saved = locations ?: savedLocations()
        val byId = saved.associateBy(Location::formattedId)
        val loaded = mutableMapOf<String, Location>()
        val manager = AppWidgetManager.getInstance(context)
        for ((info, ids) in providers) {
            for (id in ids) {
                val selected = WidgetLocations.forUpdate(context, info.provider, id, saved)
                val resolved = selected.mapNotNull(byId::get)
                if (resolved.isEmpty() || resolved.size != selected.size) {
                    manager.updateAppWidget(id, chooseLocationViews(info, id))
                    continue
                }
                val weather = resolved.map { location ->
                    loaded.getOrPut(location.formattedId) {
                        if (reuseWeather) location else withWidgetWeather(location)
                    }
                }
                val views = WidgetSizeUtils.initializeRemoteViews(manager, id) { size ->
                    render(info, id, size, weather)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun widgetProviders(): List<Pair<AppWidgetProviderInfo, IntArray>> {
        val manager = AppWidgetManager.getInstance(context)
        return manager.ownProviders(context)
            .map { it to manager.getAppWidgetIds(it.provider) }
            .filter { (_, ids) -> ids.isNotEmpty() }
    }

    private fun chooseLocationViews(info: AppWidgetProviderInfo, id: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_choose_location).apply {
            info.configure?.let { activity ->
                setOnClickPendingIntent(
                    R.id.widget_choose_location,
                    PendingIntent.getActivity(
                        context,
                        id,
                        Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(activity)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
        }

    private fun render(info: AppWidgetProviderInfo, id: Int, size: WidgetSize, locations: List<Location>): RemoteViews {
        val provider = info.provider
        val location = locations.first()
        val config = when (provider.className) {
            WidgetClockDayVerticalProvider::class.java.name ->
                getWidgetConfig(context, context.getString(R.string.sp_widget_clock_day_vertical_setting))
            WidgetTrendHourlyProvider::class.java.name ->
                getWidgetConfig(context, context.getString(R.string.sp_widget_hourly_trend_setting), "auto")
            WidgetMultiCityProvider::class.java.name ->
                getWidgetConfig(context, context.getString(R.string.sp_widget_multi_city))
            else -> null
        }
        val appearance = WidgetAppearance.read(context, provider, id) ?: config?.appearance() ?: WidgetAppearance()
        return when (provider.className) {
            WidgetClockDayVerticalProvider::class.java.name -> ClockDayVerticalWidgetIMP.getRemoteViews(
                context, location, appearance.background, appearance.opacity, appearance.textColor, size,
                config?.hideSubtitle ?: false, config?.subtitleData, config?.clockFont,
                sourceManager.getPollenIndexSource(location.pollenSource.orEmpty().ifEmpty { location.forecastSource })
            )
            WidgetTrendHourlyProvider::class.java.name -> HourlyTrendWidgetIMP.getRemoteViews(
                context,
                location,
                size.widthPx.takeIf { it > 0 }
                    ?: context.getTabletListAdaptiveWidth(context.resources.displayMetrics.widthPixels),
                if (appearance.background == WidgetAppearance.TRANSPARENT) "auto" else appearance.background,
                appearance.opacity,
                appearance.textColor,
                height = size.heightPx.takeIf { it > 0 },
                daily = appearance.dailyTrend
            )
            WidgetMultiCityProvider::class.java.name -> MultiCityWidgetIMP.getRemoteViews(
                context,
                locations,
                appearance.background,
                appearance.opacity,
                appearance.textColor,
                size
            )
            WidgetMaterialYouForecastProvider::class.java.name ->
                buildMaterialYouForecastRemoteViews(context, location, size, appearance)
            WidgetMaterialYouCompactCurrentProvider::class.java.name ->
                MaterialYouCurrentWidgetIMP.buildCompactRemoteViews(context, location, appearance, size)
            else -> chooseLocationViews(info, id)
        }
    }
}
