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

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarColorScheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.breezyweather.BuildConfig
import org.breezyweather.common.source.NonFreeNetSource
import org.breezyweather.common.source.RadarTileSource
import org.breezyweather.common.source.RadarWebViewSource
import org.breezyweather.common.source.RemovedSource
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.sources.SourceManager
import org.breezyweather.sources.librewxr.LibreWxrService
import javax.inject.Inject

@HiltViewModel
class RadarViewModel @Inject constructor(
    application: Application,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val sourceManager: SourceManager,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val selectedLocation = savedStateHandle.get<Location>(RadarActivity.KEY_LOCATION)
    private val formattedId = selectedLocation?.formattedId
        ?: savedStateHandle.get<String>(RadarActivity.KEY_FORMATTED_ID)

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    init {
        loadSources()
        reloadLocation()
    }

    private fun loadSources() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                sourceList = sourceManager.getRadarSources()
                    .filter {
                        // TODO: Actually allow non-freenet sources but make them greyed out
                        it !is RemovedSource &&
                            (BuildConfig.FLAVOR != "freenet" || it !is NonFreeNetSource)
                    }
                    .sortedBy { it.id != BuildConfig.DEFAULT_RADAR_SOURCE }
            )
        }
    }

    private fun reloadLocation() {
        viewModelScope.launch {
            val location = selectedLocation?.takeIf { it.isUsable }
                ?: formattedId?.takeIf { it.isNotEmpty() }?.let {
                    locationRepository.getLocation(it, withParameters = false)
                }
                ?: locationRepository.getFirstLocation(withParameters = false)
                ?: return@launch

            // Daily weather data is needed to check if the sun is still up or if it has set when
            // day/night mode per location is enabled.
            val weather = weatherRepository.getWeatherByLocationId(
                location.formattedId,
                withDaily = true,
                withHourly = false,
                withMinutely = false,
                withAlerts = false,
                withNormals = false
            )

            _uiState.value = _uiState.value.copy(
                location = location.copy(weather = weather)
            )
        }
    }

    internal suspend fun loadLegend(scheme: RadarColorScheme) =
        (sourceManager.getRadarSource("librewxr") as? LibreWxrService)?.getLegend(scheme)

    suspend fun loadRadarInfos(context: Context) {
        val location = _uiState.value.location ?: return
        val radarSource = sourceManager.getRadarSourceOrDefault(SettingsManager.getInstance(context).radarSource)
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            wrapper = null,
            webViewUrl = null,
            allowedDomains = null,
            blockedUrls = null
        )

        when (radarSource) {
            is RadarTileSource -> {
                val wrapper = radarSource.getRadarInfo(context)?.let { result ->
                    result.copy(info = result.info.filterValues { it.url.isNotEmpty() })
                        .takeIf { it.info.isNotEmpty() }
                }
                currentCoroutineContext().ensureActive()
                _uiState.value = _uiState.value.copy(isLoading = false, wrapper = wrapper)
            }
            is RadarWebViewSource -> {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    webViewUrl = radarSource.getWebViewUrl(
                        context,
                        longitude = location.longitude,
                        latitude = location.latitude
                    )
                        .takeIf { it.isNotBlank() },
                    allowedDomains = radarSource.allowedDomains,
                    blockedUrls = radarSource.blockedUrls
                )
            }
            else -> _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }
}
