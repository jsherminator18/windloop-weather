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
    var availableRelease by remember(settings) { mutableStateOf(settings.availableAppUpdateLink) }
    var savedInstall by remember(context) { mutableStateOf(BetaAppUpdateReceiver.pendingStatus(context)) }
    val liveInstall by BetaAppUpdateReceiver.latestStatus.collectAsState()
    val pendingInstall = (liveInstall ?: savedInstall)?.takeIf {
        betaUpdaterEnabled &&
            BetaAppUpdate.isNewVersion(it.first)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        availableRelease = settings.availableAppUpdateLink
        savedInstall = BetaAppUpdateReceiver.pendingStatus(context)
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
                PreferenceViewWithCard(
                    titleId = id,
                    summaryId = if (checking) R.string.settings_app_updates_checking else null,
                    iconId = R.drawable.ic_sync,
                    enabled = !checking,
                    isFirst = true,
                    isLast = !supportsBackgroundChecks
                ) {
                    if (!supportsBackgroundChecks) {
                        showReleaseLink = true
                    } else if (!checking) {
                        checking = true
                        scope.launch {
                            try {
                                when (val result = checkForUpdate()) {
                                    is GetApplicationRelease.Result.NewUpdate -> {
                                        val betaVersion = BetaAppUpdate.versionCode(result.release)
                                        SnackbarHelper.showSnackbar(
                                            context.getString(R.string.notification_app_update_available),
                                            context.getString(
                                                if (betaVersion == null) {
                                                    R.string.action_download
                                                } else {
                                                    R.string.beta_update_install
                                                }
                                            )
                                        ) {
                                            if (betaVersion == null) {
                                                uriHandler.openUri(result.release.releaseLink)
                                            } else {
                                                context.startActivity(
                                                    BetaAppUpdate.activityIntent(context, betaVersion)
                                                )
                                            }
                                        }
                                    }
                                    is GetApplicationRelease.Result.NoNewUpdate ->
                                        SnackbarHelper.showSnackbar(context.getString(R.string.about_no_new_updates))
                                    is GetApplicationRelease.Result.OsTooOld ->
                                        SnackbarHelper.showSnackbar(context.getString(R.string.about_update_check_eol))
                                    else -> Unit
                                }
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (exception: Exception) {
                                exception.message?.let { SnackbarHelper.showSnackbar(it) }
                            } finally {
                                availableRelease = settings.availableAppUpdateLink
                                checking = false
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
                            // Preserve the old combined preference before changing its fallback value.
                            settings.isAppUpdateNotificationEnabled = notificationsEnabled
                            settings.isAppUpdateCheckEnabled = it
                            updateChecksEnabled = it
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
                            checked = settings.isBetaAutoInstallEnabled,
                            enabled = updateChecksEnabled,
                            isLast = hasNotificationPermission,
                            onValueChanged = { settings.isBetaAutoInstallEnabled = it }
                        )
                    }
                }
                if (!hasNotificationPermission) {
                    smallSeparatorItem()
                    clickablePreferenceItem(R.string.about_update_notification_settings) { id ->
                        PreferenceViewWithCard(titleId = id, iconId = R.drawable.ic_notifications, isLast = true) {
                            IntentHelper.startNotificationSettingsActivity(context)
                        }
                    }
                }
            }
            if (pendingInstall != null || availableRelease != null) {
                smallSeparatorItem()
                item {
                    val releaseLink = availableRelease
                    val code =
                        pendingInstall?.first ?: releaseLink?.substringAfterLast('/')?.let(BetaAppUpdate::versionCode)
                    val status = pendingInstall?.second
                    val busy = status == BetaAppUpdateStatus.Downloading || status == BetaAppUpdateStatus.Installing
                    val title = when (status) {
                        BetaAppUpdateStatus.ConfirmationRequired -> R.string.beta_update_ready
                        BetaAppUpdateStatus.Failed -> R.string.beta_update_failed
                        BetaAppUpdateStatus.Downloading -> R.string.beta_update_downloading
                        BetaAppUpdateStatus.Installing -> R.string.beta_update_installing
                        else -> R.string.notification_app_update_available
                    }
                    PreferenceViewWithCard(titleId = title, enabled = !busy, isFirst = true, isLast = true) {
                        if (code != null) {
                            context.startActivity(BetaAppUpdate.activityIntent(context, code))
                        } else if (releaseLink != null) {
                            uriHandler.openUri(releaseLink)
                        }
                    }
                }
            }
            bottomInsetItem()
        }
    }

    if (showReleaseLink) {
        AlertDialogLink(onClose = { showReleaseLink = false }, linkToOpen = BuildConfig.RELEASES_LINK)
    }
}
