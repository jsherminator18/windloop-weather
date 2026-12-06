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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import org.breezyweather.R
import org.breezyweather.common.extensions.setSystemBarStyle
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.insets.BWCenterAlignedTopAppBar
import org.breezyweather.ui.radar.components.RadarLegendSheet
import org.breezyweather.ui.radar.components.RadarTile
import org.breezyweather.ui.radar.components.RadarWebView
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

    val dialogSettingsOpenState = remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    val activity = LocalActivity.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    var selectedSource by remember(settings) { mutableStateOf(settings.radarSource) }
    var retryCount by remember { mutableIntStateOf(0) }
    val radarInfo = radarUiState.wrapper?.info.orEmpty()
    var preferredType by remember(selectedSource) { mutableStateOf<String?>(null) }
    val selectedType = preferredType?.takeIf { it in radarInfo } ?: radarInfo.keys.firstOrNull()
    val selectedInfo = radarInfo[selectedType]
    val savedPalette by settings.radarPalette.collectAsStateWithLifecycle()
    val selectedPalette = selectedInfo?.preferredRadarPalette(savedPalette)
    val legendPalette = selectedInfo?.colorSchemes?.firstOrNull { it.replacePath == selectedPalette }
    var showLegend by remember(selectedSource, selectedType) { mutableStateOf(false) }

    val isLightTheme = initialLightTheme ?: ThemeManager.isLightTheme(context, radarUiState.location)

    LaunchedEffect(activity, isLightTheme) {
        activity?.window?.setSystemBarStyle(isLightTheme)
    }
    LaunchedEffect(radarUiState.location, selectedSource, retryCount) {
        if (radarUiState.location != null) {
            radarViewModel.loadRadarInfos(context)
        }
    }

    BreezyWeatherTheme(!isLightTheme) {
        Material3Scaffold(
            topBar = {
                BWCenterAlignedTopAppBar(
                    title = stringResource(R.string.radar_title),
                    onBackPressed = onBackPressed,
                    actions = {
                        // TODO: Icon to switch source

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

                        if (radarUiState.wrapper != null) {
                            if (legendPalette != null) {
                                IconButton(onClick = { showLegend = true }) {
                                    Icon(
                                        painterResource(R.drawable.ic_palette),
                                        contentDescription = stringResource(R.string.radar_legend),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    dialogSettingsOpenState.value = true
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
            if (radarUiState.wrapper != null) {
                RadarTile(
                    radarUiState = radarUiState,
                    selectedType = selectedType,
                    onSelectType = { preferredType = it },
                    selectedPalette = selectedPalette,
                    onSelectPalette = settings::setRadarPalette,
                    dialogSettingsOpenState = dialogSettingsOpenState.value,
                    closeSettings = {
                        dialogSettingsOpenState.value = false
                    },
                    isLightTheme = isLightTheme,
                    modifier = Modifier.padding(it)
                )
            } else if (radarUiState.webViewUrl != null) {
                RadarWebView(
                    radarUiState = radarUiState,
                    modifier = Modifier.padding(it)
                )
            } else {
                Box(modifier = Modifier.padding(it).fillMaxSize(), contentAlignment = Alignment.Center) {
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
        if (showLegend && legendPalette != null) {
            RadarLegendSheet(
                scheme = legendPalette,
                loadLegend = radarViewModel::loadLegend,
                onDismissRequest = { showLegend = false }
            )
        }
    }
}

internal const val INITIAL_ZOOM_LEVEL = 10
