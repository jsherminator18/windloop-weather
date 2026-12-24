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

package org.breezyweather.ui.settings.compose

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.breezyweather.BreezyWeather
import org.breezyweather.BuildConfig
import org.breezyweather.R
import org.breezyweather.background.updater.BetaAppUpdate
import org.breezyweather.background.updater.BetaAppUpdateReceiver
import org.breezyweather.background.updater.BetaAppUpdateStatus
import org.breezyweather.background.updater.interactor.GetApplicationRelease
import org.breezyweather.common.extensions.cancelNotification
import org.breezyweather.common.extensions.plus
import org.breezyweather.common.utils.helpers.IntentHelper
import org.breezyweather.common.utils.helpers.SnackbarHelper
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.remoteviews.Notifications
import org.breezyweather.ui.common.composables.AlertDialogInstallPermission
import org.breezyweather.ui.common.composables.AlertDialogLink
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.generateCollapsedScrollBehavior
import org.breezyweather.ui.common.widgets.insets.FitStatusBarTopAppBar
import org.breezyweather.ui.settings.preference.bottomInsetItem
import org.breezyweather.ui.settings.preference.clickablePreferenceItem
import org.breezyweather.ui.settings.preference.composables.PreferenceScreen
import org.breezyweather.ui.settings.preference.composables.PreferenceViewWithCard
import org.breezyweather.ui.settings.preference.composables.SwitchPreferenceView
import org.breezyweather.ui.settings.preference.smallSeparatorItem

internal val appUpdateSettingsAvailable: Boolean
    get() = BreezyWeather.instance.isGitHubUpdateCheckerEnabled ||
        (
            BuildConfig.RELEASES_LINK.isNotEmpty() &&
                (
                    !BuildConfig.RELEASES_LINK.contains("breezy", ignoreCase = true) ||
                        BreezyWeather.instance.isSignedByBreezy || BreezyWeather.instance.debugMode
                    )
            )

@Composable
internal fun AppUpdatesSettingsScreen(
    checkForUpdate: suspend () -> GetApplicationRelease.Result,
    hasNotificationPermission: Boolean,
    requestNotificationPermission: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = generateCollapsedScrollBehavior()
    val settings = remember(context) { SettingsManager.getInstance(context) }
    val supportsBackgroundChecks = BreezyWeather.instance.isGitHubUpdateCheckerEnabled
    val betaUpdaterEnabled = BetaAppUpdate.enabled
    var updateChecksEnabled by remember(settings) { mutableStateOf(settings.isAppUpdateCheckEnabled) }
    var notificationsEnabled by remember(settings) { mutableStateOf(settings.isAppUpdateNotificationEnabled) }
    var autoInstallEnabled by remember(settings) { mutableStateOf(settings.isBetaAutoInstallEnabled) }
    // Android throws if a build without the in-app updater asks about this permission.
    var hasInstallPermission by remember(context) {
        mutableStateOf(!betaUpdaterEnabled || BetaAppUpdate.canInstall(context))
    }
    var showInstallPermissionDialog by rememberSaveable { mutableStateOf(false) }
    var availableRelease by remember(settings) { mutableStateOf(settings.availableAppUpdate) }
    var savedInstall by remember(context) { mutableStateOf(BetaAppUpdateReceiver.pendingStatus(context)) }
    val liveInstall by BetaAppUpdateReceiver.latestStatus.collectAsState()
    val pendingInstall = (liveInstall ?: savedInstall)?.takeIf {
        betaUpdaterEnabled &&
            BetaAppUpdate.isNewVersion(it.first)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        availableRelease = settings.availableAppUpdate
        savedInstall = BetaAppUpdateReceiver.pendingStatus(context)
        hasInstallPermission = !betaUpdaterEnabled || BetaAppUpdate.canInstall(context)
    }
    LaunchedEffect(liveInstall) {
        availableRelease = settings.availableAppUpdate
    }
    var checking by remember { mutableStateOf(false) }
    var showReleaseLink by rememberSaveable { mutableStateOf(false) }

    Material3Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            FitStatusBarTopAppBar(
                title = stringResource(R.string.notification_channel_app_updates),
                onBackPressed = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddings ->
        PreferenceScreen(
            paddingValues = paddings.plus(PaddingValues(horizontal = dimensionResource(R.dimen.normal_margin)))
        ) {
            clickablePreferenceItem(R.string.about_check_for_app_updates) { id ->
                val release = availableRelease
                val releaseLink = release?.link
                val releaseCode = releaseLink?.substringAfterLast('/')?.let(BetaAppUpdate::versionCode)
                val version = pendingInstall?.first ?: releaseCode
                val updateAvailable = version != null || releaseLink != null
                val status = pendingInstall?.second
                val busy = status == BetaAppUpdateStatus.Downloading || status == BetaAppUpdateStatus.Installing
                val summaryId = if (checking) {
                    R.string.settings_app_updates_checking
                } else {
                    when (status) {
                        BetaAppUpdateStatus.ConfirmationRequired -> R.string.beta_update_ready
                        BetaAppUpdateStatus.Failed -> R.string.beta_update_failed
                        BetaAppUpdateStatus.Downloading -> R.string.beta_update_downloading
                        BetaAppUpdateStatus.Installing -> R.string.beta_update_installing
                        else -> if (releaseLink != null && version == null) R.string.beta_update_open_release else null
                    }
                }
                val versionLabel = release?.versionLabel?.takeIf { version == releaseCode }
                val summary = listOfNotNull(versionLabel, summaryId?.let { stringResource(it) })
                    .joinToString(stringResource(R.string.dot_separator))
                    .ifEmpty { null }
                PreferenceViewWithCard(
                    title = stringResource(if (updateAvailable) R.string.beta_update_install else id),
                    summary = summary,
                    iconId = R.drawable.ic_sync,
                    enabled = !checking && !busy,
                    isFirst = true,
                    isLast = !supportsBackgroundChecks
                ) {
                    when {
                        version != null -> context.startActivity(BetaAppUpdate.activityIntent(context, version))
                        releaseLink != null -> uriHandler.openUri(releaseLink)
                        !supportsBackgroundChecks -> showReleaseLink = true
                        !checking -> {
                            checking = true
                            scope.launch {
                                try {
                                    when (val result = checkForUpdate()) {
                                        is GetApplicationRelease.Result.NewUpdate -> {
                                            val code = BetaAppUpdate.versionCode(result.release)
                                            val action = if (code != null) {
                                                R.string.beta_update_install
                                            } else {
                                                R.string.action_download
                                            }
                                            SnackbarHelper.showSnackbar(
                                                context.getString(R.string.notification_app_update_available),
                                                context.getString(action)
                                            ) {
                                                if (code != null) {
                                                    context.startActivity(BetaAppUpdate.activityIntent(context, code))
                                                } else {
                                                    uriHandler.openUri(result.release.releaseLink)
                                                }
                                            }
                                        }
                                        is GetApplicationRelease.Result.NoNewUpdate ->
                                            SnackbarHelper.showSnackbar(
                                                context.getString(R.string.about_no_new_updates)
                                            )
                                        is GetApplicationRelease.Result.OsTooOld ->
                                            SnackbarHelper.showSnackbar(
                                                context.getString(R.string.about_update_check_eol)
                                            )
                                        else -> Unit
                                    }
                                } catch (exception: CancellationException) {
                                    throw exception
                                } catch (exception: Exception) {
                                    exception.message?.let { SnackbarHelper.showSnackbar(it) }
                                } finally {
                                    availableRelease = settings.availableAppUpdate
                                    checking = false
                                }
                            }
                        }
                    }
                }
            }
            if (supportsBackgroundChecks) {
                smallSeparatorItem()
                item {
                    SwitchPreferenceView(
                        titleId = R.string.settings_app_updates_auto_check,
                        summaryOnId = R.string.settings_app_updates_auto_check_summary,
                        summaryOffId = R.string.settings_app_updates_auto_check_summary,
                        checked = updateChecksEnabled,
                        withState = false,
                        onValueChanged = {
                            settings.isAppUpdateCheckEnabled = it
                            updateChecksEnabled = it
                            // These follow automatic checks until the user changes them.
                            notificationsEnabled = settings.isAppUpdateNotificationEnabled
                            autoInstallEnabled = settings.isBetaAutoInstallEnabled
                            showInstallPermissionDialog = BetaAppUpdate.needsInstallPermission(context)
                        }
                    )
                }
                smallSeparatorItem()
                item {
                    SwitchPreferenceView(
                        titleId = R.string.settings_notifications_app_updates_check,
                        summaryOnId = R.string.settings_enabled,
                        summaryOffId = R.string.settings_disabled,
                        checked = notificationsEnabled,
                        withState = false,
                        enabled = updateChecksEnabled && hasNotificationPermission,
                        onDisabledClick = requestNotificationPermission.takeIf { updateChecksEnabled },
                        isLast = !betaUpdaterEnabled && hasNotificationPermission,
                        onValueChanged = {
                            settings.isAppUpdateNotificationEnabled = it
                            notificationsEnabled = it
                            if (!it) {
                                context.cancelNotification(Notifications.ID_APP_UPDATER)
                                context.cancelNotification(Notifications.ID_APP_UPDATE_PROMPT)
                            }
                        }
                    )
                }
                if (betaUpdaterEnabled) {
                    smallSeparatorItem()
                    item {
                        SwitchPreferenceView(
                            titleId = R.string.beta_update_auto_install,
                            summaryOnId = R.string.beta_update_auto_install_summary,
                            summaryOffId = R.string.beta_update_auto_install_summary,
                            checked = autoInstallEnabled,
                            withState = false,
                            enabled = updateChecksEnabled && hasInstallPermission,
                            onDisabledClick = { showInstallPermissionDialog = true }.takeIf { updateChecksEnabled },
                            isLast = hasNotificationPermission && hasInstallPermission,
                            onValueChanged = {
                                settings.isBetaAutoInstallEnabled = it
                                autoInstallEnabled = it
                            }
                        )
                    }
                }
                if (!hasNotificationPermission) {
                    smallSeparatorItem()
                    clickablePreferenceItem(R.string.about_update_notification_settings) { id ->
                        PreferenceViewWithCard(
                            titleId = id,
                            iconId = R.drawable.ic_notifications,
                            isLast = hasInstallPermission
                        ) {
                            IntentHelper.startNotificationSettingsActivity(context)
                        }
                    }
                }
                if (!hasInstallPermission) {
                    smallSeparatorItem()
                    clickablePreferenceItem(R.string.beta_update_permission_settings) { id ->
                        PreferenceViewWithCard(titleId = id, iconId = R.drawable.ic_shield_lock, isLast = true) {
                            IntentHelper.startInstallPermissionActivity(context)
                        }
                    }
                }
            }
            bottomInsetItem()
        }
    }

    if (showInstallPermissionDialog) {
        AlertDialogInstallPermission(onClose = { showInstallPermissionDialog = false })
    }
    if (showReleaseLink) {
        AlertDialogLink(onClose = { showReleaseLink = false }, linkToOpen = BuildConfig.RELEASES_LINK)
    }
}
