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

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import breezyweather.domain.location.model.Location
import org.breezyweather.background.receiver.widget.WidgetMultiCityProvider
import org.breezyweather.domain.settings.ConfigStore
import org.json.JSONArray
import org.json.JSONException

internal fun AppWidgetManager.ownProviders(context: Context): List<AppWidgetProviderInfo> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        getInstalledProvidersForPackage(context.packageName, null)
    } else {
        installedProviders.filter { it.provider.packageName == context.packageName }
    }

object WidgetLocations {
    internal const val MAX_MULTI_CITY_LOCATIONS = 3
    private const val LAST_VIEWED = "last_viewed"
    private fun store(context: Context) = ConfigStore(context, "widget_locations")
    private fun key(provider: ComponentName, id: Int) = "${provider.shortClassName}/$id"

    fun isMultiCity(provider: ComponentName) = provider.className == WidgetMultiCityProvider::class.java.name

    fun lastViewed(context: Context): String? = store(context).getString(LAST_VIEWED, null)

    fun rememberViewed(context: Context, location: Location) {
        val store = store(context)
        if (store.getString(LAST_VIEWED, null) != location.formattedId) {
            store.edit().putString(LAST_VIEWED, location.formattedId).apply()
        }
    }

    @Synchronized
    fun read(context: Context, provider: ComponentName, id: Int): List<String>? {
        val value = store(context).getString(key(provider, id), null) ?: return null
        return try {
            val array = JSONArray(value)
            List(array.length()) { array.getString(it) }
        } catch (_: JSONException) {
            null
        }
    }

    @Synchronized
    fun save(context: Context, provider: ComponentName, id: Int, ids: List<String>) {
        store(context).edit().putString(key(provider, id), JSONArray(ids).toString()).apply()
    }

    @Synchronized
    fun remove(context: Context, provider: ComponentName, ids: IntArray) {
        val editor = store(context).edit()
        ids.forEach { editor.remove(key(provider, it)) }
        editor.apply()
    }

    @Synchronized
    fun restore(context: Context, provider: ComponentName, oldIds: IntArray, newIds: IntArray) {
        val store = store(context)
        val previous = oldIds.map { store.getString(key(provider, it), null) }
        val editor = store.edit()
        oldIds.forEach { editor.remove(key(provider, it)) }
        newIds.zip(previous).forEach { (id, value) -> editor.putString(key(provider, id), value) }
        editor.apply()
    }

    @Synchronized
    fun forUpdate(context: Context, provider: ComponentName, id: Int, locations: List<Location>): List<String> {
        read(context, provider, id)?.let { return it }
        val defaults = defaultSelection(locations, isMultiCity(provider))
        if (defaults.isNotEmpty()) save(context, provider, id, defaults)
        return defaults
    }

    internal fun defaultSelection(
        locations: List<Location>,
        multiCity: Boolean,
        lastViewed: String? = null,
    ): List<String> {
        if (multiCity) return locations.take(MAX_MULTI_CITY_LOCATIONS).map(Location::formattedId)
        val location = locations.firstOrNull { it.formattedId == lastViewed } ?: locations.firstOrNull()
        return listOfNotNull(location?.formattedId)
    }

    internal fun selectSlot(slots: MutableList<String?>, index: Int, locationId: String?) {
        if (locationId != null) {
            val previousIndex = slots.indexOf(locationId)
            if (previousIndex >= 0 && previousIndex != index) slots[previousIndex] = slots[index]
        }
        slots[index] = locationId
    }

    fun preserveExisting(context: Context, locations: List<Location>) {
        if (locations.isEmpty()) return
        val manager = AppWidgetManager.getInstance(context)
        manager.ownProviders(context).forEach { info ->
            manager.getAppWidgetIds(info.provider).forEach {
                forUpdate(context, info.provider, it, locations)
            }
        }
    }
}
