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

package org.breezyweather.ui.radar.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import breezyweather.domain.radar.model.RadarColorScheme
import org.breezyweather.R
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.sources.librewxr.LibreWxrLegend
import org.breezyweather.ui.common.composables.AlertDialogNoPadding
import org.breezyweather.ui.radar.RadarUiState
import org.breezyweather.ui.settings.preference.composables.ListPreferenceViewWithCard
import org.breezyweather.unit.ratio.Ratio.Companion.fraction

@Composable
internal fun RadarTile(
    radarUiState: RadarUiState,
    selectedType: String?,
    onSelectType: (String) -> Unit,
    selectedPalette: String?,
    onSelectPalette: (String) -> Unit,
    loadLegend: suspend (RadarColorScheme) -> LibreWxrLegend?,
    dialogSettingsOpenState: Boolean,
    closeSettings: () -> Unit,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val radarInfo = radarUiState.wrapper?.info.orEmpty()
    val selectedInfo = radarInfo[selectedType]
    val timeline = rememberRadarTimeline(selectedInfo?.url.orEmpty(), radarUiState.location?.formattedId, selectedType)
    val colorSchemes = selectedInfo?.colorSchemes.orEmpty()
    val legendScheme = colorSchemes.firstOrNull { it.replacePath == selectedPalette }
    var opacity by remember { mutableFloatStateOf(0.8f) }
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        if (radarInfo.size > 1 && selectedType != null) {
            ButtonGroup(
                modifier = Modifier.padding(
                    start = dimensionResource(R.dimen.normal_margin),
                    end = dimensionResource(R.dimen.normal_margin),
                    bottom = dimensionResource(R.dimen.normal_margin)
                ),
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                },
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                radarInfo.forEach { (key, info) ->
                    toggleableItem(
                        checked = selectedType == key,
                        onCheckedChange = { onSelectType(key) },
                        label = info.name
                    )
                }
            }
        }
        RadarMap(
            location = radarUiState.location,
            timeline = timeline,
            palette = selectedPalette,
            opacity = opacity,
            isLightTheme = isLightTheme,
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            if (legendScheme != null) {
                key(selectedType) {
                    RadarLegend(
                        scheme = legendScheme,
                        loadLegend = loadLegend,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(dimensionResource(R.dimen.small_margin))
                    )
                }
            }
        }
        RadarTimeline(timeline, radarUiState.location, showCurrentLabel = selectedType == "radar")
    }
    if (dialogSettingsOpenState) {
        AlertDialogNoPadding(
            onDismissRequest = {
                closeSettings()
            },
            title = {
                Text(
                    text = stringResource(R.string.action_settings),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column {
                    if (colorSchemes.isNotEmpty() && selectedPalette != null) {
                        Column(
                            modifier = Modifier.padding(dimensionResource(R.dimen.normal_margin))
                        ) {
                            ListPreferenceViewWithCard(
                                title = stringResource(R.string.radar_color_scheme),
                                summary = { _, value ->
                                    colorSchemes.firstOrNull { it.replacePath == value }?.name.orEmpty()
                                },
                                selectedKey = selectedPalette,
                                valueArray = colorSchemes.map { value -> value.replacePath }.toTypedArray(),
                                nameArray = colorSchemes.map { value -> value.name }.toTypedArray(),
                                withState = false,
                                isFirst = true,
                                isLast = true,
                                onValueChanged = onSelectPalette
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.padding(dimensionResource(R.dimen.normal_margin))
                    ) {
                        Slider(
                            value = opacity,
                            onValueChange = { newValue ->
                                opacity = newValue
                            },
                            steps = 9,
                            valueRange = 0f..1f
                        )

                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = opacity.toDouble().fraction.formatPercent(context),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        closeSettings()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}
