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

package org.breezyweather.background.weather

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.background.receiver.NotificationReceiver
import org.breezyweather.common.extensions.cancelNotification
import org.breezyweather.common.extensions.chop
import org.breezyweather.common.extensions.notificationBuilder
import org.breezyweather.common.extensions.notificationManager
import org.breezyweather.common.extensions.notify
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.settings.ConfigStore
import org.breezyweather.remoteviews.Notifications
import org.breezyweather.ui.main.WeatherUpdateErrorsActivity

/**
 * Based on Mihon
 * Apache License, Version 2.0
 * https://github.com/mihonapp/mihon/blob/aa498360db90350f2642e6320dc55e7d474df1fd/app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateNotifier.kt
 */
class WeatherUpdateNotifier(
    private val context: Context,
) {

    /**
     * Pending intent of action that cancels the weather update
     */
    private val cancelIntent by lazy {
        NotificationReceiver.cancelWeatherUpdatePendingBroadcast(context)
    }

    /**
     * Cached progress notification to avoid creating a lot.
     */
    val progressNotificationBuilder by lazy {
        context.notificationBuilder(Notifications.CHANNEL_BACKGROUND) {
            setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            setContentTitle(context.getString(R.string.app_name))
            setSmallIcon(R.drawable.ic_running_in_background)
            setOngoing(true)
            setOnlyAlertOnce(true)
            addAction(R.drawable.ic_close, context.getString(android.R.string.cancel), cancelIntent)
        }
    }

    /**
     * Shows the notification containing the currently updating manga and the progress.
     *
     * @param locations the manga that are being updated.
     * @param current the current progress.
     * @param total the total progress.
     */
    fun showProgressNotification(locations: List<Location>, current: Int, total: Int) {
        val updatingText = locations.joinToString("\n") { it.city.chop(40) }
        progressNotificationBuilder
            .setContentTitle(
                context.getString(R.string.notification_updating_weather_data, current, total)
            )
            .setStyle(NotificationCompat.BigTextStyle().bigText(updatingText))

        context.notify(
            Notifications.ID_WEATHER_PROGRESS,
            progressNotificationBuilder
                .setProgress(total, current, false)
                .build()
        )
    }

    /**
     * Shows a notification for the affected locations that opens the full report.
     *
     * @param affectedLocations Distinct locations with refresh errors.
     * @param uri URI for the refresh error report.
     */
    fun showUpdateErrorNotification(
        affectedLocations: List<Location>,
        uri: Uri?,
    ) = synchronized(errorNotificationLock) {
        if (affectedLocations.isEmpty()) {
            return@synchronized
        }

        ConfigStore(context).edit()
            .putStringSet(FAILED_LOCATION_IDS, affectedLocations.map { it.formattedId }.toSet())
            .apply()
        val affected = affectedLocations.singleOrNull()?.getPlace(context)
            ?: context.resources.getQuantityString(
                R.plurals.notification_update_error,
                affectedLocations.size,
                affectedLocations.size
            )
        context.notify(
            Notifications.ID_WEATHER_ERROR,
            Notifications.CHANNEL_BACKGROUND
        ) {
            setContentTitle(context.getString(R.string.notification_weather_update_incomplete))
            setContentText(context.getString(R.string.notification_weather_update_incomplete_details, affected))
            setSmallIcon(R.drawable.ic_running_in_background)

            setAutoCancel(true)
            setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, WeatherUpdateErrorsActivity::class.java)
                        .setData(uri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
    }

    fun clearResolvedUpdateErrors(successfulLocationIds: Set<String>) {
        if (successfulLocationIds.isEmpty()) return
        synchronized(errorNotificationLock) {
            val config = ConfigStore(context)
            val failedLocationIds = config.getStringSet(FAILED_LOCATION_IDS, null)
            if (failedLocationIds == null) {
                // Existing notifications from older builds have no location tracking.
                if (context.notificationManager.activeNotifications.any { it.id == Notifications.ID_WEATHER_ERROR }) {
                    context.cancelNotification(Notifications.ID_WEATHER_ERROR)
                }
            } else {
                val remaining = failedLocationIds - successfulLocationIds
                if (remaining.isEmpty()) {
                    context.cancelNotification(Notifications.ID_WEATHER_ERROR)
                    config.edit().remove(FAILED_LOCATION_IDS).apply()
                } else if (remaining != failedLocationIds) {
                    config.edit().putStringSet(FAILED_LOCATION_IDS, remaining).apply()
                }
            }
        }
    }

    /**
     * Cancels the progress notification.
     */
    fun cancelProgressNotification() {
        context.cancelNotification(Notifications.ID_WEATHER_PROGRESS)
    }

    private companion object {
        val errorNotificationLock = Any()
        const val FAILED_LOCATION_IDS = "weather_update_error_location_ids"
    }
}
