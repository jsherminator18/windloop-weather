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

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import org.breezyweather.R
import org.breezyweather.background.receiver.NotificationReceiver
import org.breezyweather.remoteviews.Notifications

class BetaAppUpdateActivity : AppCompatActivity() {
    private var code = 0
    private var dialog: AlertDialog? = null
    private val installPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (BetaAppUpdate.canInstall(this)) beginInstall() else showPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        code = intent.getIntExtra(BetaAppUpdate.EXTRA_VERSION, 0)
        if (!BetaAppUpdate.enabled || !BetaAppUpdate.isNewVersion(code)) {
            finish()
            return
        }
        val confirmation = IntentCompat.getParcelableExtra(
            intent,
            BetaAppUpdate.EXTRA_CONFIRMATION,
            Intent::class.java
        )
        if (confirmation != null) {
            try {
                startActivity(confirmation)
                NotificationReceiver.dismissNotification(this, Notifications.ID_APP_UPDATE_PROMPT)
                finish()
            } catch (_: ActivityNotFoundException) {
                showFailure()
            }
            return
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                BetaAppUpdateReceiver.latestStatus.collect { update ->
                    if (update?.first != code || isFinishing) return@collect
                    when (update.second) {
                        BetaAppUpdateStatus.ConfirmationRequired -> openConfirmation()
                        BetaAppUpdateStatus.PermissionRequired -> showPermission()
                        BetaAppUpdateStatus.Failed -> showFailure()
                        BetaAppUpdateStatus.Installing -> showProgress(R.string.beta_update_installing)
                        BetaAppUpdateStatus.Downloading -> showProgress(R.string.beta_update_downloading)
                        BetaAppUpdateStatus.Available -> Unit
                    }
                }
            }
        }

        if (BetaAppUpdate.canInstall(this)) beginInstall() else showPermission()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private fun beginInstall() {
        if (openConfirmation()) return
        BetaAppUpdateReceiver.latestStatus.compareAndSet(code to BetaAppUpdateStatus.Failed, null)
        BetaAppUpdateReceiver.latestStatus.compareAndSet(code to BetaAppUpdateStatus.PermissionRequired, null)
        showProgress(R.string.beta_update_downloading)
        BetaAppUpdate.enqueue(this, code, automatic = false)
    }

    private fun openConfirmation(): Boolean {
        val pending = BetaAppUpdate.confirmation(this, code) ?: return false
        return try {
            startIntentSender(pending.intentSender, null, 0, 0, 0)
            finish()
            true
        } catch (_: IntentSender.SendIntentException) {
            false
        }
    }

    private fun showPermission() {
        showUpdateDialog(R.string.beta_update_permission) {
            setPositiveButton(R.string.beta_update_open_settings) { _, _ ->
                try {
                    installPermission.launch(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:$packageName".toUri())
                    )
                } catch (_: ActivityNotFoundException) {
                    showFailure()
                }
            }
        }
    }

    private fun showProgress(message: Int) = showUpdateDialog(message, R.string.action_close)

    private fun showFailure() {
        showUpdateDialog(R.string.beta_update_failed) {
            setPositiveButton(R.string.beta_update_open_release) { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, BetaAppUpdate.releaseUrl(code).toUri()))
                    finish()
                } catch (_: ActivityNotFoundException) {
                    showUpdateDialog(R.string.beta_update_failed)
                }
            }
        }
    }

    private fun showUpdateDialog(
        message: Int,
        dismissLabel: Int = android.R.string.cancel,
        actions: AlertDialog.Builder.() -> Unit = {},
    ) {
        dialog?.dismiss()
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.notification_channel_app_updates)
            .setMessage(message)
            .setOnCancelListener { finish() }
            .setNegativeButton(dismissLabel) { _, _ -> finish() }
            .apply(actions)
            .show()
    }
}
