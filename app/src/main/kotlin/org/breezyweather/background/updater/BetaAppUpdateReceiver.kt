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

package org.breezyweather.background.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.breezyweather.R
import org.breezyweather.background.receiver.NotificationReceiver
import org.breezyweather.common.extensions.notify
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.remoteviews.Notifications

internal enum class BetaAppUpdateStatus {
    Available,
    PermissionRequired,
    Downloading,
    Installing,
    ConfirmationRequired,
    Failed,
}

class BetaAppUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BetaAppUpdate.enabled) return
        val code = intent.getIntExtra(BetaAppUpdate.EXTRA_VERSION, 0)
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> {
                savePendingStatus(context, code, null)
                BetaAppUpdate.confirmation(context, code)?.cancel()
                NotificationReceiver.dismissNotification(context, Notifications.ID_APP_UPDATE_PROMPT)
                NotificationReceiver.dismissNotification(context, Notifications.ID_APP_UPDATER)
            }

            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (!BetaAppUpdate.isNewVersion(code)) return
                val confirmation = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirmation == null) {
                    publish(context, code, BetaAppUpdateStatus.Failed)
                } else {
                    BetaAppUpdate.confirmation(context, code, confirmation)
                    publish(context, code, BetaAppUpdateStatus.ConfirmationRequired)
                }
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                BetaAppUpdate.confirmation(context, code)?.cancel()
                NotificationReceiver.dismissNotification(context, Notifications.ID_APP_UPDATE_PROMPT)
                savePendingStatus(context, code, null)
                // Replacing a waiting version aborts it. Keep the status of its replacement.
                latestStatus.update { live ->
                    if (live == null || live.first == code) code to BetaAppUpdateStatus.Available else live
                }
            }

            else -> {
                BetaAppUpdate.confirmation(context, code)?.cancel()
                publish(context, code, BetaAppUpdateStatus.Failed)
            }
        }
    }

    internal companion object {
        val latestStatus = MutableStateFlow<Pair<Int, BetaAppUpdateStatus>?>(null)

        fun pendingStatus(context: Context): Pair<Int, BetaAppUpdateStatus>? {
            if (!BetaAppUpdate.enabled) return null
            val saved = SettingsManager.getInstance(context).pendingBetaAppUpdate ?: return null
            val code = saved.substringBefore(':').toIntOrNull()?.takeIf(BetaAppUpdate::isNewVersion) ?: return null
            val status = BetaAppUpdateStatus.entries.firstOrNull { it.name == saved.substringAfter(':') } ?: return null
            return code to if (status == BetaAppUpdateStatus.ConfirmationRequired &&
                BetaAppUpdate.confirmation(context, code) == null
            ) {
                BetaAppUpdateStatus.Available
            } else {
                status
            }
        }

        @Synchronized
        private fun savePendingStatus(context: Context, code: Int, status: BetaAppUpdateStatus?) {
            val settings = SettingsManager.getInstance(context)
            val savedCode = settings.pendingBetaAppUpdate?.substringBefore(':')?.toIntOrNull()
            if (savedCode == null || code >= savedCode) {
                settings.pendingBetaAppUpdate = status?.let { "$code:${it.name}" }
            }
        }

        fun publish(context: Context, code: Int, status: BetaAppUpdateStatus) {
            latestStatus.value = code to status
            savePendingStatus(
                context,
                code,
                status.takeIf {
                    it == BetaAppUpdateStatus.ConfirmationRequired ||
                        it == BetaAppUpdateStatus.Failed ||
                        it == BetaAppUpdateStatus.PermissionRequired
                }
            )
            if (!SettingsManager.getInstance(context).isAppUpdateNotificationEnabled) return
            val title = when (status) {
                BetaAppUpdateStatus.Available, BetaAppUpdateStatus.PermissionRequired ->
                    R.string.notification_app_update_available
                BetaAppUpdateStatus.ConfirmationRequired -> R.string.beta_update_ready
                BetaAppUpdateStatus.Failed -> R.string.beta_update_failed
                else -> return
            }
            val action = BetaAppUpdate.confirmation(context, code) ?: PendingIntent.getActivity(
                context,
                code,
                BetaAppUpdate.activityIntent(context, code),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            context.notify(Notifications.ID_APP_UPDATE_PROMPT, Notifications.CHANNEL_APP_UPDATE) {
                setSmallIcon(android.R.drawable.stat_sys_download_done)
                setContentTitle(context.getString(title))
                setContentIntent(action)
                setAutoCancel(true)
            }
        }
    }
}
