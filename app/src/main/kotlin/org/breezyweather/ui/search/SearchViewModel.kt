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

package org.breezyweather.ui.search

import android.app.Application
import androidx.lifecycle.viewModelScope
import breezyweather.domain.location.model.Location
import breezyweather.domain.location.model.LocationAddressInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.breezyweather.BreezyWeather
import org.breezyweather.common.activities.BreezyViewModel
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.launchIO
import org.breezyweather.common.source.LocationSearchSource
import org.breezyweather.common.utils.helpers.SnackbarHelper
import org.breezyweather.ui.main.utils.RefreshErrorType
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    application: Application?,
    repository: SearchActivityRepository,
) : BreezyViewModel(application!!) {
    private val _listResource = MutableStateFlow<Pair<List<Location>, LoadableLocationStatus>>(
        Pair(emptyList(), LoadableLocationStatus.SUCCESS)
    )
    val listResource = _listResource.asStateFlow()
    private val _locationSearchSource: MutableStateFlow<String> = MutableStateFlow(
        repository.lastSelectedLocationSearchSource
    )
    val locationSearchSource = _locationSearchSource.asStateFlow()
    private val _dialogLocationSearchSourceOpenState: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val dialogLocationSearchSourceOpenState = _dialogLocationSearchSourceOpenState.asStateFlow()
    private val _selectedLocation: MutableStateFlow<Location?> = MutableStateFlow(null)
    val selectedLocation = _selectedLocation.asStateFlow()
    private val _dialogAddLocationOpenState: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val dialogAddLocationOpenState = _dialogAddLocationOpenState.asStateFlow()
    private val _isLoading: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    private val mRepository: SearchActivityRepository = repository
    private var mTypingJob: Job? = null

    /**
     * Searches once typing pauses, and keeps the previous results visible until the new ones arrive.
     */
    fun requestLocationListWhileTyping(str: String) {
        cancelSearch()
        if (str.trim().length < MIN_TYPED_LENGTH) {
            _listResource.value = Pair(emptyList(), LoadableLocationStatus.SUCCESS)
            return
        }
        _listResource.value = Pair(_listResource.value.first, LoadableLocationStatus.LOADING)
        mTypingJob = viewModelScope.launch {
            delay(TYPING_PAUSE_MILLIS)
            searchLocationList(str, showErrors = false)
        }
    }

    fun requestLocationList(str: String) {
        cancelSearch()
        searchLocationList(str, showErrors = true)
        _listResource.value = Pair(emptyList(), LoadableLocationStatus.LOADING)
    }

    private fun cancelSearch() {
        mTypingJob?.cancel()
        mRepository.cancel()
    }

    private fun searchLocationList(str: String, showErrors: Boolean) {
        mRepository.searchLocationList(
            getApplication(),
            str.trim(),
            locationSearchSource.value
        ) { result: Pair<List<LocationAddressInfo>?, RefreshErrorType?>?, _: Boolean ->
            result?.second?.let { msg ->
                _listResource.value = Pair(emptyList(), LoadableLocationStatus.ERROR)
                // Don't interrupt typing. Pressing search on the keyboard shows the error.
                if (!showErrors) return@let
                msg.showDialogAction?.let { showDialogAction ->
                    SnackbarHelper.showSnackbar(
                        content = (getApplication() as Application).getString(msg.shortMessage),
                        action = (getApplication() as Application).getString(msg.actionButtonMessage)
                    ) {
                        BreezyWeather.instance.topActivity?.let { topActivity ->
                            showDialogAction(topActivity)
                        }
                    }
                } ?: SnackbarHelper.showSnackbar((getApplication() as Application).getString(msg.shortMessage))
            } ?: run {
                result?.first?.let {
                    _listResource.value = Pair(
                        it.filter { locAddrInfo ->
                            locAddrInfo.longitude != null &&
                                locAddrInfo.latitude != null &&
                                (locAddrInfo.longitude != 0.0 || locAddrInfo.latitude != 0.0)
                        }
                            .map { locAddrInfo ->
                                Location().toLocationWithAddressInfo(
                                    (getApplication() as Application).currentLocale,
                                    locAddrInfo,
                                    overwriteCoordinates = true
                                )
                            }.filter { loc ->
                                loc.hasValidCountryCode
                            },
                        LoadableLocationStatus.SUCCESS
                    )
                } ?: run {
                    _listResource.value = Pair(emptyList(), LoadableLocationStatus.ERROR)
                }
            }
        }
    }

    fun setEnabledSource(locSearchSource: String) {
        mRepository.lastSelectedLocationSearchSource = locSearchSource
        _locationSearchSource.value = locSearchSource
    }

    fun setSelectedLocation(
        location: Location,
        locationSearchSource: LocationSearchSource,
    ) {
        // Keep the list the user picked from.
        cancelSearch()
        _listResource.value = Pair(_listResource.value.first, LoadableLocationStatus.SUCCESS)
        viewModelScope.launchIO {
            _isLoading.value = true
            _selectedLocation.value =
                mRepository.getLocationWithDisambiguatedCountryCode(location, locationSearchSource, getApplication())
            _isLoading.value = false
            _dialogAddLocationOpenState.value = true
        }
    }

    fun openDialogLocationSearchSource() {
        _dialogLocationSearchSourceOpenState.value = true
    }

    fun closeDialogLocationSearchSource() {
        _dialogLocationSearchSourceOpenState.value = false
    }

    fun closeAddLocationDialog() {
        _dialogAddLocationOpenState.value = false
    }

    override fun onCleared() {
        super.onCleared()
        mRepository.cancel()
    }

    companion object {
        // Open-Meteo only finds exact names below three characters.
        internal const val MIN_TYPED_LENGTH = 3
        internal const val TYPING_PAUSE_MILLIS = 400L
    }
}
