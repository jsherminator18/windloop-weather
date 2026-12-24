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
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import org.breezyweather.BreezyWeather
import org.breezyweather.BuildConfig
import org.breezyweather.background.updater.model.Release
import org.breezyweather.common.extensions.workManager
import org.breezyweather.domain.settings.SettingsManager
import java.util.concurrent.TimeUnit

internal object BetaAppUpdate {
    const val EXTRA_VERSION = "version"
    const val EXTRA_AUTOMATIC = "automatic"
    const val EXTRA_CONFIRMATION = "confirmation"
    private val repositoryUrl = "https://github.com/${BuildConfig.GITHUB_ORG}/${BuildConfig.GITHUB_REPO}"
    private const val TAG_PREFIX = BuildConfig.UPDATE_TAG_PREFIX

    val enabled: Boolean
        get() = BuildConfig.WINDLOOP_UPDATE_CHANNEL.isNotEmpty() &&
            BreezyWeather.instance.isGitHubUpdateCheckerEnabled

    fun isNewVersion(code: Int): Boolean = code in (BuildConfig.VERSION_CODE + 1)..2100000000

    fun versionCode(release: Release): Int? = versionCode(release.version)

    fun versionCode(tag: String): Int? = tag.takeIf { enabled && it.startsWith(TAG_PREFIX) }
        ?.removePrefix(TAG_PREFIX)?.toIntOrNull()?.takeIf { isNewVersion(it) && tag == "$TAG_PREFIX$it" }

    fun canInstall(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()

    /** Whether silent installs are wanted but Android doesn't allow this app to install updates yet. */
    fun needsInstallPermission(context: Context): Boolean {
        val settings = SettingsManager.getInstance(context)
        return enabled &&
            settings.isAppUpdateCheckEnabled &&
            settings.isBetaAutoInstallEnabled &&
            !canInstall(context)
    }

    fun releaseUrl(code: Int): String = "$repositoryUrl/releases/tag/$TAG_PREFIX$code"

    fun apkUrl(code: Int): String = "$repositoryUrl/releases/download/$TAG_PREFIX$code/${BuildConfig.UPDATE_APK_NAME}"

    fun activityIntent(context: Context, code: Int): Intent = Intent(context, BetaAppUpdateActivity::class.java)
        .setData(Uri.fromParts("windloop-update", code.toString(), null))
        .putExtra(EXTRA_VERSION, code)

    fun confirmation(
        context: Context,
        code: Int,
        installerIntent: Intent? = null,
    ): PendingIntent? = PendingIntent.getActivity(
        context,
        code,
        activityIntent(context, code)
            .setAction("org.breezyweather.CONFIRM_BETA_UPDATE")
            .putExtra(EXTRA_CONFIRMATION, installerIntent),
        PendingIntent.FLAG_IMMUTABLE or
            if (installerIntent == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun enqueue(context: Context, code: Int, automatic: Boolean) {
        val request = OneTimeWorkRequestBuilder<BetaAppUpdateWorker>()
            .setInputData(workDataOf(EXTRA_VERSION to code, EXTRA_AUTOMATIC to automatic))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (automatic) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build()
            )
            // An automatic update retries until the app is no longer on screen.
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
            .build()
        context.workManager.enqueueUniqueWork(
            "windloop-beta-update-$code-${if (automatic) "automatic" else "manual"}",
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
