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

package org.breezyweather.ui.radar

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.breezyweather.BuildConfig
import org.breezyweather.R
import org.breezyweather.common.extensions.setSystemBarStyle
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.sources.librewxr.LibreWxrService
import org.breezyweather.sources.lorenz.LorenzAtlas
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.insets.BWCenterAlignedTopAppBar
import org.breezyweather.ui.radar.components.DarkSkyMap
import org.breezyweather.ui.radar.components.MapSettingsDialog
import org.breezyweather.ui.radar.components.RadarMapTabs
import org.breezyweather.ui.radar.components.RadarTile
import org.breezyweather.ui.radar.components.RadarWebView
import org.breezyweather.ui.radar.components.WeatherMapCamera
import org.breezyweather.ui.radar.components.preferredRadarPalette
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme

/**
 * TODO:
 * - Add onboarding screen (tile selector, radar source selector)
 * - Add configuration for tiles (change URL)
 * - Save configuration (opacity (global), color scheme (source-specific), preferred type radar/sattelite (source-specific))
 */
@Composable
internal fun RadarScreen(
    onBackPressed: () -> Unit,
    initialLightTheme: Boolean? = null,
    radarViewModel: RadarViewModel = viewModel(),
) {
    val radarUiState by radarViewModel.uiState.collectAsState()

    var settingsOpen by remember { mutableStateOf(false) }
    var opacity by rememberSaveable { mutableFloatStateOf(0.8f) }
    var expanded by remember { mutableStateOf(false) }

    val activity = LocalActivity.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    // Older betas stored the atlas as a standalone provider.
    val initialSource = remember(settings) { settings.radarSource }
    var selectedSource by remember(settings) {
        mutableStateOf(if (initialSource == LorenzAtlas.ID) LibreWxrService.ID else initialSource)
    }
    var retryCount by remember { mutableIntStateOf(0) }
    val mapCamera = remember(radarUiState.location?.formattedId) { WeatherMapCamera() }
    val radarInfo = radarUiState.wrapper?.info.orEmpty()
    var preferredType by rememberSaveable {
        mutableStateOf(initialSource.takeIf { it == LorenzAtlas.ID })
    }
    val tabs = radarInfo.mapValuesTo(linkedMapOf()) { it.value.name }
    if (selectedSource == LibreWxrService.ID && BuildConfig.FLAVOR != "freenet" && radarUiState.location != null) {
        // Keep the atlas accessible even when the weather feed is unavailable.
        if (tabs.isEmpty()) tabs["radar"] = stringResource(R.string.map_radar)
        tabs[LorenzAtlas.ID] = LorenzAtlas.NAME
    }
    val selectedType = preferredType?.takeIf { it in tabs } ?: tabs.keys.firstOrNull()
    val showDarkSky = selectedType == LorenzAtlas.ID
    val hasMapSettings = showDarkSky || radarUiState.wrapper != null
    val selectedInfo = radarInfo[selectedType]
    val savedPalette by settings.radarPalette.collectAsStateWithLifecycle()
    val selectedPalette = selectedInfo?.preferredRadarPalette(savedPalette)

    val isLightTheme = initialLightTheme ?: ThemeManager.isLightTheme(context, radarUiState.location)

    LaunchedEffect(activity, isLightTheme) {
        activity?.window?.setSystemBarStyle(isLightTheme)
    }
    LaunchedEffect(radarUiState.location, selectedSource, retryCount) {
        if (settings.radarSource == LorenzAtlas.ID) settings.radarSource = LibreWxrService.ID
        if (radarUiState.location != null) {
            radarViewModel.loadRadarInfos(context)
        }
    }

    BreezyWeatherTheme(!isLightTheme) {
        if (settingsOpen && hasMapSettings) {
            MapSettingsDialog(
                selectedInfo = selectedInfo,
                selectedPalette = selectedPalette,
                onSelectPalette = settings::setRadarPalette,
                opacity = opacity,
                onOpacityChange = { opacity = it },
                closeSettings = { settingsOpen = false }
            )
        }
        Material3Scaffold(
            topBar = {
                BWCenterAlignedTopAppBar(
                    title = stringResource(R.string.radar_title),
                    onBackPressed = onBackPressed,
                    actions = {
                        Box {
                            IconButton(
                                onClick = {
                                    expanded = !expanded
                                }
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_factory),
                                    contentDescription = stringResource(R.string.action_change_radar_source),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                radarUiState.sourceList?.forEach {
                                    // TODO: Highlight selected
                                    DropdownMenuItem(
                                        text = {
                                            Text(it.name)
                                        },
                                        onClick = {
                                            settings.radarSource = it.id
                                            selectedSource = it.id
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (hasMapSettings) {
                            IconButton(
                                onClick = {
                                    settingsOpen = true
                                }
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_settings),
                                    contentDescription = stringResource(R.string.action_settings),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else if (radarUiState.webViewUrl != null) {
                            IconButton(
                                onClick = {
                                    uriHandler.openUri(radarUiState.webViewUrl!!)
                                }
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_open_in_new),
                                    contentDescription = stringResource(R.string.action_open_in_external_browser),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                )
            }
        ) {
            Column(Modifier.padding(it).fillMaxSize()) {
                if (tabs.size > 1) {
                    RadarMapTabs(tabs, selectedType) { type -> preferredType = type }
                }
                if (showDarkSky) {
                    DarkSkyMap(
                        mapCamera = mapCamera,
                        location = requireNotNull(radarUiState.location),
                        opacity = opacity,
                        isLightTheme = isLightTheme
                    )
                } else if (radarUiState.wrapper != null) {
                    RadarTile(
                        mapCamera = mapCamera,
                        radarUiState = radarUiState,
                        selectedType = selectedType,
                        selectedPalette = selectedPalette,
                        opacity = opacity,
                        isLightTheme = isLightTheme
                    )
                } else if (radarUiState.webViewUrl != null) {
                    RadarWebView(radarUiState = radarUiState)
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (radarUiState.isLoading) {
                            CircularProgressIndicator()
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(stringResource(R.string.message_radar_unavailable))
                                TextButton(onClick = { retryCount++ }) {
                                    Text(stringResource(R.string.action_refresh))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal const val INITIAL_ZOOM_LEVEL = 10
