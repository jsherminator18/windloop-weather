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
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.hilt.work.HiltWorker
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.breezyweather.domain.settings.SettingsManager
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@HiltWorker
class BetaAppUpdateWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted parameters: WorkerParameters,
    private val httpClient: OkHttpClient,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val code = inputData.getInt(BetaAppUpdate.EXTRA_VERSION, 0)
        val automatic = inputData.getBoolean(BetaAppUpdate.EXTRA_AUTOMATIC, false)
        if (!BetaAppUpdate.enabled) return@withContext Result.failure()

        installLock.withLock {
            val apk = File(context.cacheDir, "windloop-beta-update.apk")
            if (!BetaAppUpdate.isNewVersion(code)) {
                apk.delete()
                return@withLock Result.failure()
            }
            if (automatic && !automaticEnabled()) {
                apk.delete()
                return@withLock Result.success()
            }
            if (!BetaAppUpdate.canInstall(context)) {
                BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.PermissionRequired)
                return@withLock Result.failure()
            }
            val installer = context.packageManager.packageInstaller
            var keepApk = false
            try {
                val sessions = installer.mySessions.filter { it.appPackageName == context.packageName }
                if (sessions.isNotEmpty()) {
                    if (BetaAppUpdate.confirmation(context, code) != null) {
                        BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.ConfirmationRequired)
                        return@withLock Result.success()
                    }
                    if (BetaAppUpdateReceiver.latestStatus.value == code to BetaAppUpdateStatus.Installing) {
                        return@withLock Result.success()
                    }
                    val waiting = BetaAppUpdateReceiver.pendingStatus(context)
                    if (automatic && waiting != null && waiting.first > code &&
                        waiting.second == BetaAppUpdateStatus.ConfirmationRequired
                    ) {
                        return@withLock Result.success()
                    }
                    // The rest are for another version, or unfinished because the app process died.
                    sessions.forEach { installer.abandonSession(it.sessionId) }
                }
                // An automatic update may have been downloaded earlier and be waiting for the app to close.
                if (!isDownloaded(code, apk)) {
                    BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Downloading)
                    download(code, apk)
                    ensureActive()
                    verifyApk(code, apk)
                }
                if (automatic && !automaticEnabled()) {
                    BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Available)
                    return@withLock Result.success()
                }
                if (!BetaAppUpdate.canInstall(context)) {
                    BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.PermissionRequired)
                    return@withLock Result.failure()
                }
                if (submit(installer, code, apk, automatic)) {
                    Result.success()
                } else {
                    keepApk = true
                    BetaAppUpdateReceiver.latestStatus.compareAndSet(
                        code to BetaAppUpdateStatus.Downloading,
                        code to BetaAppUpdateStatus.Available
                    )
                    Result.retry()
                }
            } catch (e: CancellationException) {
                BetaAppUpdateReceiver.latestStatus.compareAndSet(
                    code to BetaAppUpdateStatus.Downloading,
                    code to BetaAppUpdateStatus.Available
                )
                throw e
            } catch (e: IOException) {
                BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Failed)
                Result.failure()
            } catch (e: SecurityException) {
                BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Failed)
                Result.failure()
            } catch (e: IllegalStateException) {
                BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Failed)
                Result.failure()
            } finally {
                if (!keepApk) apk.delete()
            }
        }
    }

    private fun isAppOnScreen(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun isDownloaded(code: Int, apk: File): Boolean = apk.exists() &&
        try {
            verifyApk(code, apk)
            true
        } catch (_: IOException) {
            false
        }

    private fun automaticEnabled(): Boolean {
        val settings = SettingsManager.getInstance(context)
        return settings.isAppUpdateCheckEnabled && settings.isBetaAutoInstallEnabled
    }

    private suspend fun download(code: Int, apk: File) = withContext(Dispatchers.IO) {
        val client = httpClient.newBuilder()
            .followSslRedirects(false)
            .callTimeout(5, TimeUnit.MINUTES)
            .build()
        val request = Request.Builder()
            .url(BetaAppUpdate.apkUrl(code))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("APK download failed")
            response.body.byteStream().use { input ->
                apk.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_APK_BYTES) throw IOException("APK exceeds size limit")
                        output.write(buffer, 0, read)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(code: Int, apk: File) {
        val packages = context.packageManager
        val signingFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val installed = packages.getPackageInfo(context.packageName, signingFlag)
        val candidate = packages.getPackageArchiveInfo(apk.path, signingFlag)
            ?: throw IOException("Invalid APK")
        if (candidate.packageName != context.packageName ||
            PackageInfoCompat.getLongVersionCode(candidate) != code.toLong()
        ) {
            throw IOException("Unexpected APK identity")
        }

        val installedSigners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installed.signingInfo?.apkContentsSigners
        } else {
            installed.signatures
        }.orEmpty().toSet()
        val candidateSigners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            candidate.signingInfo?.apkContentsSigners
        } else {
            candidate.signatures
        }.orEmpty().toSet()
        if (installedSigners.isEmpty() || installedSigners != candidateSigners) {
            throw IOException("APK signing key does not match the installed app")
        }
    }

    /**
     * Installing closes the app, so an automatic update is not installed while the app is on screen.
     *
     * @return false if the update has to wait
     */
    private fun submit(installer: PackageInstaller, code: Int, apk: File, automatic: Boolean): Boolean {
        if (automatic && isAppOnScreen()) return false
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(apk.length())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        var committed = false
        try {
            installer.openSession(id).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val callback = PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(context, BetaAppUpdateReceiver::class.java).putExtra(BetaAppUpdate.EXTRA_VERSION, code),
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                )
                // The app may have been opened while the APK was being copied.
                if (automatic && isAppOnScreen()) return false
                BetaAppUpdateReceiver.publish(context, code, BetaAppUpdateStatus.Installing)
                session.commit(callback.intentSender)
                committed = true
            }
        } finally {
            if (!committed) installer.abandonSession(id)
        }
        return true
    }

    private companion object {
        val installLock = Mutex()
        const val MAX_APK_BYTES = 256L * 1024 * 1024
    }
}
