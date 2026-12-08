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

package org.breezyweather.background.receiver.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetLocations
import org.breezyweather.remoteviews.common.WidgetUpdater
import javax.inject.Inject

abstract class WeatherWidgetProvider : AppWidgetProvider() {
    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isNotEmpty()) updateInBackground { widgetUpdater.update(appWidgetIds) }
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun updateInBackground(update: suspend () -> Unit) {
        val pendingResult = goAsync()
        GlobalScope.launch(Dispatchers.IO) {
            try {
                update()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.e(javaClass.simpleName, "Unable to update the home-screen widget", error)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetAppearance.remove(context, ComponentName(context, javaClass), appWidgetIds)
        WidgetLocations.remove(context, ComponentName(context, javaClass), appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        WidgetAppearance.restore(context, ComponentName(context, javaClass), oldWidgetIds, newWidgetIds)
        WidgetLocations.restore(context, ComponentName(context, javaClass), oldWidgetIds, newWidgetIds)
        super.onRestored(context, oldWidgetIds, newWidgetIds)
    }
}
