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
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import org.breezyweather.domain.settings.ConfigStore

internal data class WidgetAppearance(
    val background: String = MATERIAL_YOU,
    val opacity: Int = 100,
    val textColor: String = "light",
) {
    private fun encode() = "$background/$opacity/$textColor"

    fun save(context: Context, provider: ComponentName, widgetId: Int) {
        store(context, provider).edit().putString(widgetId.toString(), encode()).apply()
    }

    companion object {
        const val MATERIAL_YOU = "material_you"
        const val TRANSPARENT = "none"

        private fun store(context: Context, provider: ComponentName) =
            ConfigStore(context, "widget_appearance_${provider.shortClassName}")

        fun read(context: Context, provider: ComponentName, widgetId: Int): WidgetAppearance? {
            val stored = store(context, provider).getString(widgetId.toString(), null)
            return decode(stored)
        }

        private fun decode(stored: String?): WidgetAppearance? {
            val parts = stored?.split('/') ?: return null
            if (parts.size != 3) return null
            return WidgetAppearance(parts[0], parts[1].toIntOrNull() ?: 100, parts[2])
        }

        fun remove(context: Context, provider: ComponentName, widgetIds: IntArray) {
            val edit = store(context, provider).edit()
            widgetIds.forEach { edit.remove(it.toString()) }
            edit.apply()
        }

        fun restore(context: Context, provider: ComponentName, oldIds: IntArray, newIds: IntArray) {
            val store = store(context, provider)
            val appearances = oldIds.map { store.getString(it.toString(), null) }
            val edit = store.edit()
            oldIds.forEach { edit.remove(it.toString()) }
            newIds.zip(appearances).forEach { (newId, appearance) ->
                edit.putString(newId.toString(), appearance)
            }
            edit.apply()
        }

        fun updateResizableWidgets(
            context: Context,
            component: ComponentName,
            defaultAppearance: WidgetAppearance,
            render: (WidgetAppearance, WidgetSize) -> RemoteViews,
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val rendered = mutableMapOf<Pair<WidgetAppearance, WidgetSize>, RemoteViews>()
            manager.getAppWidgetIds(component).forEach { widgetId ->
                val appearance = read(context, component, widgetId) ?: defaultAppearance
                val views = WidgetSizeUtils.initializeRemoteViews(manager, widgetId) { size ->
                    rendered.getOrPut(appearance to size) { render(appearance, size) }
                }
                manager.updateAppWidget(widgetId, views)
            }
        }

        fun updateWidgets(
            context: Context,
            component: ComponentName,
            defaultAppearance: WidgetAppearance,
            render: (WidgetAppearance) -> RemoteViews,
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val store = store(context, component)
            manager.getAppWidgetIds(component)
                .groupBy { decode(store.getString(it.toString(), null)) ?: defaultAppearance }
                .forEach { (appearance, ids) ->
                    manager.updateAppWidget(ids.toIntArray(), render(appearance))
                }
        }
    }
}
