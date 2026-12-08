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

package org.breezyweather.ui.main

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import breezyweather.domain.location.model.Location
import com.google.maps.android.SphericalUtil
import com.google.maps.android.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.breezyweather.BuildConfig
import org.breezyweather.R
import org.breezyweather.background.updater.AppUpdateChecker
import org.breezyweather.background.weather.WeatherUpdateNotifier
import org.breezyweather.common.activities.BreezyViewModel
import org.breezyweather.common.activities.livedata.BusLiveData
import org.breezyweather.common.extensions.hasPermission
import org.breezyweather.common.extensions.launchIO
import org.breezyweather.common.extensions.launchUI
import org.breezyweather.common.extensions.withIOContext
import org.breezyweather.common.extensions.withUIContext
import org.breezyweather.common.source.RefreshError
import org.breezyweather.common.utils.helpers.SnackbarHelper
import org.breezyweather.domain.location.model.isCloseTo
import org.breezyweather.domain.settings.CurrentLocationStore
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.remoteviews.common.WidgetLocations
import org.breezyweather.sources.RefreshHelper
import org.breezyweather.sources.SourceManager
import org.breezyweather.ui.main.utils.RefreshErrorType
import org.breezyweather.ui.main.utils.StatementManager
import java.util.Date
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
class MainActivityViewModel @Inject constructor(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    val statementManager: StatementManager,
    private val refreshHelper: RefreshHelper,
    private val sourceManager: SourceManager,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val currentLocationStore: CurrentLocationStore,
    private val updateChecker: AppUpdateChecker,
) : BreezyViewModel(application) {

    // flow
    private val _currentLocation: MutableStateFlow<DayNightLocation?> = MutableStateFlow(null)
    val currentLocation = _currentLocation.asStateFlow()
    private val _validLocationList = MutableStateFlow<List<Location>>(emptyList())
    val validLocationList = _validLocationList.asStateFlow()

    private val _dialogAddLocationOpen = MutableStateFlow(false)
    val dialogAddLocationOpen = _dialogAddLocationOpen.asStateFlow()

    private val _dialogChooseDebugLocationOpen = MutableStateFlow(false)
    val dialogChooseDebugLocationOpen = _dialogChooseDebugLocationOpen.asStateFlow()

    private val _dialogRefreshErrorDetails = MutableStateFlow(false)
    val dialogRefreshErrorDetails = _dialogRefreshErrorDetails.asStateFlow()

    /**
     * Location waiting for confirmation
     */
    private val _selectedLocation: MutableStateFlow<Location?> = MutableStateFlow(null)
    val selectedLocation = _selectedLocation.asStateFlow()

    private val _locationListLoading = MutableStateFlow(false)
    val locationListLoading = _locationListLoading.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()
    private val _refreshingOnAppOpen = MutableStateFlow(false)
    val refreshingOnAppOpen = _refreshingOnAppOpen.asStateFlow()
    private val _indicator = MutableStateFlow(
        Indicator(
            total = 0,
            index = 0
        )
    ) // Is overwritten on init
    val indicator = _indicator.asStateFlow()

    val locationPermissionsRequest: MutableStateFlow<PermissionsRequest?> = MutableStateFlow(null)
    val snackbarError = BusLiveData<List<RefreshError>>(Handler(Looper.getMainLooper()))

    // inner data.

    private val _initCompleted = MutableStateFlow(false)
    val initCompleted = _initCompleted.asStateFlow()
    private var refreshJob: Job? = null
    private var appOpenCheckJob: Job? = null

    // life cycle.
    fun init(formattedId: String? = null) {
        cancelRequest()

        // init live data.
        // TODO: Not doing that causes blinking, to be investigated
        runBlocking {
            val validList = initLocations()

            val id = formattedId ?: validList.getOrNull(0)?.formattedId
            val current = validList.firstOrNull { item -> item.formattedId == id }

            current?.let {
                _currentLocation.value = DayNightLocation(location = it)
                WidgetLocations.rememberViewed(getApplication(), it)
            }
            WidgetLocations.preserveExisting(getApplication(), validList)
            _validLocationList.value = validList
            postUpdate(validList)

            _loading.value = false
            _indicator.value = Indicator(
                total = validList.size,
                index = validList.indexOfFirst { it.formattedId == id }
            )

            locationPermissionsRequest.value = null
            snackbarError.setValue(emptyList())

            _initCompleted.value = true
        }
    }

    // update inner data.
    private fun updateInnerData(
        location: Location,
        oldLocation: Location? = null,
        checkForRefresh: Boolean = true,
    ) {
        val valid = validLocationList.value.toMutableList()

        for (i in valid.indices) {
            if (valid[i].formattedId == (oldLocation?.formattedId ?: location.formattedId)) {
                valid[i] = location
                break
            }
        }

        updateInnerData(valid, checkForRefresh)
        postUpdate(validLocationList.value, arrayOf(location.formattedId))
    }

    private fun openAddLocationDialog(location: Location) {
        _selectedLocation.value = location
        _dialogAddLocationOpen.value = true
    }

    fun addCurrentLocation() {
        if (validLocationList.value.any { it.isCurrentPosition } ||
            !_locationListLoading.compareAndSet(expect = false, update = true)
        ) {
            return
        }
        viewModelScope.launchIO {
            try {
                val context = getApplication<Application>()
                val newLocation = Location(isCurrentPosition = true, needsGeocodeRefresh = true)
                val errors = refreshHelper.updateCurrentCoordinates(context, background = false)
                val location = if (errors.isEmpty()) {
                    refreshHelper.getLocation(context, newLocation, persist = false).location
                } else {
                    newLocation
                }
                withUIContext {
                    val message = if (addLocation(location)) {
                        R.string.location_message_added
                    } else {
                        R.string.location_save_failed
                    }
                    SnackbarHelper.showSnackbar(context.getString(message))
                }
            } finally {
                _locationListLoading.value = false
            }
        }
    }

    fun closeAddLocationDialog() {
        _dialogAddLocationOpen.value = false
        _selectedLocation.value = null
    }

    fun openChooseDebugLocationDialog() {
        _dialogChooseDebugLocationOpen.value = true
    }

    fun closeChooseDebugLocationDialog() {
        _dialogChooseDebugLocationOpen.value = false
    }

    fun setRefreshErrorDetailsDialogVisible(visible: Boolean) {
        _dialogRefreshErrorDetails.value = visible
    }

    private fun updateInnerData(newValid: List<Location>, checkForRefresh: Boolean = true) {
        // get valid locations and current index.
        var index: Int? = null
        if (newValid.size != validLocationList.value.size) {
            if (newValid.size > validLocationList.value.size) {
                // New location added case
                index = newValid.size - 1
            } else {
                // Look for our location by formattedId in the new list (maybe the location deleted
                // is not the currently focused location!)
                for (i in newValid.indices) {
                    if (newValid[i].formattedId == currentLocation.value?.location?.formattedId) {
                        index = i
                        break
                    }
                }
            } // Deleted location case
        } else {
            // If the size didn't change, look for our location by formattedId in the new list
            for (i in newValid.indices) {
                if (newValid[i].formattedId == currentLocation.value?.location?.formattedId) {
                    index = i
                    break
                }
            }

            // If we didn't find it, it means formattedId changed (main weather source was changed)!
            // In that case, pick up latest known index for that location
            if (index == null) {
                for (i in validLocationList.value.indices) {
                    if (validLocationList.value[i].formattedId == currentLocation.value?.location?.formattedId) {
                        index = i
                        break
                    }
                }
            }
        }

        index = index ?: 0

        _indicator.value = Indicator(total = newValid.size, index = index)

        _validLocationList.value = newValid
        setCurrentLocation(newValid.getOrNull(index), checkForRefresh)
    }

    /**
     * A few things to do after an update to the list was done
     * @param locationList the full list of locations
     * @param updatedLocationIds list of locations which received a weather updated. Make empty if it was an added,
     * swapped, or removed locations. If you just want a refresh, leave null.
     */
    private fun postUpdate(locationList: List<Location>, updatedLocationIds: Array<String>? = null) {
        viewModelScope.launchIO {
            refreshHelper.updateWidgetIfNecessary(locationList)
        }
        if (locationList.isNotEmpty()) {
            viewModelScope.launchIO {
                refreshHelper.updateNotificationIfNecessary(getApplication(), locationList)
                refreshHelper.updateWallpaperIfNecessary(locationList)

                // If it's null, it's not coming from an update, so no need to broadcast anything
                if (updatedLocationIds != null) {
                    refreshHelper.broadcastDataIfNecessary(getApplication(), locationList, updatedLocationIds)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                    refreshHelper.refreshShortcuts(getApplication(), locationList)
                }
            }
        }
    }

    fun refreshBackgroundViews(locationList: List<Location>) {
        postUpdate(locationList)
    }

    private fun setCurrentLocation(location: Location?, checkForRefresh: Boolean = true) {
        val locationChanged = currentLocation.value?.location?.formattedId != location?.formattedId
        if (locationChanged && checkForRefresh) cancelRequest()
        _currentLocation.value = location?.let {
            DayNightLocation(location = it)
        }
        savedStateHandle[KEY_FORMATTED_ID] = location?.formattedId
        if (locationChanged && location != null) {
            WidgetLocations.rememberViewed(getApplication(), location)
        }

        if (checkForRefresh) checkToUpdateCurrentLocation()
    }

    fun locationListSize(): Int {
        return validLocationList.value.size
    }

    private fun checkToUpdateCurrentLocation() {
        val location = currentLocation.value?.location ?: return
        if (refreshJob?.isActive == true || currentLocationIsValid(location)) return

        if (initCompleted.value) {
            setRefreshErrorDetailsDialogVisible(false)
            updateWithUpdatingChecking(triggeredByUser = false, checkPermissions = true)
        } else {
            _loading.value = true
        }
    }

    private fun currentLocationIsValid(location: Location, onAppOpen: Boolean = false): Boolean {
        val application = getApplication<Application>()
        if (refreshHelper.weatherSourcesChanged(application, location)) return false
        val weather = location.weather ?: return false
        val settings = SettingsManager.getInstance(application)
        return if (onAppOpen) {
            !settings.refreshWeatherOnAppOpen || weather.isValid(15.minutes)
        } else {
            weather.isValid(settings.updateInterval.validity)
        }
    }

    // update.
    fun updateWithUpdatingChecking(
        triggeredByUser: Boolean,
        checkPermissions: Boolean,
        onAppOpen: Boolean = false,
    ) {
        if (refreshJob?.isActive == true) {
            // A pull gesture can start while the app-open refresh is running.
            if (triggeredByUser) _loading.value = true
            return
        }
        val locationToCheck = currentLocation.value?.location
        if (locationToCheck == null) {
            _loading.value = true
            _loading.value = false
            return
        }

        if (triggeredByUser &&
            SettingsManager.getInstance(getApplication()).weatherManualUpdateLastLocationId ==
            locationToCheck.formattedId &&
            SettingsManager.getInstance(getApplication()).weatherManualUpdateLastTimestamp +
            DELAY_BEFORE_NEXT_MANUAL_REFRESH >
            Date().time
        ) {
            _loading.value = true
            _loading.value = false
            SnackbarHelper.showSnackbar(
                getApplication<Application>()
                    .getString(R.string.weather_message_too_frequent_refreshes)
            )
            return
        }
        val quiet = onAppOpen && locationToCheck.weather != null
        _loading.value = !quiet
        _refreshingOnAppOpen.value = quiet

        if (BuildConfig.FLAVOR != "freenet" && SettingsManager.getInstance(getApplication()).isAppUpdateCheckEnabled) {
            viewModelScope.launchIO {
                try {
                    updateChecker.checkForUpdate(getApplication(), forceCheck = false)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        val missingPermissions = if (checkPermissions && locationToCheck.isCurrentPosition) {
            getLocatePermissionList(getApplication()).filter { !getApplication<Application>().hasPermission(it) }
        } else {
            emptyList()
        }
        if (missingPermissions.isNotEmpty()) {
            _refreshingOnAppOpen.value = false
            locationPermissionsRequest.value = PermissionsRequest(missingPermissions, locationToCheck, triggeredByUser)
            return
        }

        val settings = SettingsManager.getInstance(getApplication())
        settings.weatherManualUpdateLastTimestamp = Date().time
        settings.weatherManualUpdateLastLocationId = locationToCheck.formattedId
        refreshJob = viewModelScope.launchUI {
            try {
                val (location, errors) = withIOContext { getWeather(getApplication(), locationToCheck) }
                // The weather helper already combines successful readings with usable cached data.
                val keptOldWeather = location.weather?.base?.refreshTime == locationToCheck.weather?.base?.refreshTime
                if (!quiet || _loading.value || keptOldWeather) snackbarError.setValue(errors)
                updateInnerData(location, oldLocation = locationToCheck, checkForRefresh = false)
            } finally {
                if (refreshJob === coroutineContext[Job]) {
                    _loading.value = false
                    _refreshingOnAppOpen.value = false
                }
            }
        }
    }

    fun cancelRequest() {
        appOpenCheckJob?.cancel()
        refreshJob?.cancel()
        _loading.value = false
        _refreshingOnAppOpen.value = false
    }

    fun checkToUpdate(onAppOpen: Boolean = false) {
        if (!onAppOpen) {
            checkToUpdateCurrentLocation()
            return
        }
        val location = currentLocation.value?.location ?: return
        if (appOpenCheckJob?.isActive == true || refreshJob?.isActive == true) return
        appOpenCheckJob = viewModelScope.launchUI {
            val needsRefresh = withIOContext { !currentLocationIsValid(location, onAppOpen = true) }
            if (needsRefresh && currentLocation.value?.location === location) {
                updateWithUpdatingChecking(triggeredByUser = false, checkPermissions = true, onAppOpen = true)
            }
        }
    }

    fun updateLocationFromBackground(location: Location) {
        if (!initCompleted.value) {
            return
        }

        // Only updates are coming here (no location added or deleted)
        // If we don't find the formattedId in the current list, it means main source was changed
        // for currently focused location
        val oldLocation = validLocationList.value.firstOrNull {
            it.formattedId == location.formattedId
        } ?: currentLocation.value?.location

        if (currentLocation.value?.location?.formattedId == (oldLocation?.formattedId ?: location.formattedId)) {
            cancelRequest()
        }
        updateInnerData(location, oldLocation)
    }

    // set location.
    fun setLocation(formattedId: String) {
        val oldFormattedId = currentLocation.value?.location?.formattedId ?: ""
        if (formattedId != oldFormattedId) {
            cancelRequest()

            validLocationList.value.let { locationList ->
                val index = locationList.indexOfFirst { it.formattedId == formattedId }

                if (index >= 0) {
                    setCurrentLocation(locationList[index])

                    _indicator.value = Indicator(
                        total = locationList.size,
                        index = index
                    )
                }
            }
        }
    }

    // return true if current location changed.
    fun offsetLocation(offset: Int): Boolean {
        cancelRequest()

        val oldFormattedId = currentLocation.value?.location?.formattedId ?: ""

        // ensure current index.
        var index = 0
        validLocationList.value.let {
            for (i in it.indices) {
                if (it[i].formattedId == currentLocation.value?.location?.formattedId) {
                    index = i
                    break
                }
            }
        }

        // update index.
        index = (index + offset + (validLocationList.value.size)) % (validLocationList.value.size)

        // update location.
        setCurrentLocation(validLocationList.value[index])

        _indicator.value = Indicator(total = validLocationList.value.size, index = index)

        return currentLocation.value?.location?.formattedId != oldFormattedId
    }

    // list.

    fun addNewLocation(location: Location) {
        if (!_locationListLoading.compareAndSet(expect = false, update = true)) return
        viewModelScope.launchUI {
            val context = getApplication<Application>()
            try {
                val message = if (locationExists(location)) {
                    R.string.location_message_already_exists
                } else {
                    val locationWithTimeZone = if (location.isTimeZoneInvalid) {
                        withIOContext {
                            location.copy(timeZone = refreshHelper.getTimeZoneForLocation(context, location))
                        }
                    } else {
                        location
                    }
                    if (addLocation(locationWithTimeZone)) {
                        R.string.location_message_added
                    } else {
                        R.string.location_save_failed
                    }
                }
                SnackbarHelper.showSnackbar(context.getString(message))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BreezyWeather", "Could not add location", e)
                SnackbarHelper.showSnackbar(context.getString(R.string.location_save_failed))
            } finally {
                _locationListLoading.value = false
            }
        }
    }

    fun addLocation(location: Location, index: Int? = null): Boolean {
        if (locationExists(location)) return false

        val locations = validLocationList.value.toMutableList()
        locations.add(index ?: locations.size, location)

        // Store the location before selecting it, since selection can start its first refresh.
        if (runBlocking { locationRepository.addAll(locations) }.isEmpty()) return false

        updateInnerData(locations)
        postUpdate(locations, emptyArray())
        return true
    }

    /**
     * Does nothing when the location is invalid
     */
    fun askToAddLocation(
        context: Context,
        latitude: Double,
        longitude: Double,
    ) {
        val location = Location(latitude = latitude, longitude = longitude)
        if (validLocationList.value.firstOrNull { it.isCloseTo(location) } != null) {
            SnackbarHelper.showSnackbar(context.getString(R.string.location_message_already_exists))
        } else if (_locationListLoading.compareAndSet(expect = false, update = true)) {
            viewModelScope.launchIO {
                try {
                    val locationWithInfo = refreshHelper.requestReverseGeocoding(
                        sourceManager.getReverseGeocodingSource(BuildConfig.DEFAULT_GEOCODING_SOURCE)!!,
                        location,
                        context
                    )
                    if (locationWithInfo.hasValidCountryCode) {
                        openAddLocationDialog(
                            locationWithInfo.copy(needsGeocodeRefresh = true)
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Do nothing
                } finally {
                    _locationListLoading.value = false
                }
            }
        }
    }

    fun swapLocations(from: Int, to: Int) {
        /*val fromItem = _validLocationList.value.first[from]
        val toItem = _validLocationList.value.first[to]
        val newList = _validLocationList.value.first.toMutableList()
        newList[from] = toItem
        newList[to] = fromItem

        _validLocationList.value = Pair(newList, _validLocationList.value.second)*/
        if (from == to) {
            return
        }

        val valid = validLocationList.value.toMutableList()
        valid.add(to, valid.removeAt(from))

        updateInnerData(valid)

        writeLocationList(locationList = validLocationList.value)
        postUpdate(validLocationList.value, emptyArray())
    }

    // Settings updates of the location: sources, per-location settings
    fun updateLocation(newLocation: Location, oldLocation: Location?) {
        updateInnerData(newLocation, oldLocation)
        writeLocationList(locationList = validLocationList.value)
    }

    fun locationExists(location: Location): Boolean {
        return validLocationList.value.any { item ->
            item.formattedId == location.formattedId ||
                (
                    !item.isCurrentPosition && !location.isCurrentPosition &&
                        item.longitude == location.longitude && item.latitude == location.latitude &&
                        (item.forecastSource == "debug") == (location.forecastSource == "debug")
                    )
        }
    }

    fun deleteLocation(position: Int): Location {
        val valid = validLocationList.value.toMutableList()
        val location = valid.removeAt(position)

        updateInnerData(valid)
        deleteLocation(location = location)
        postUpdate(valid, emptyArray())
        // If we no longer have any current position locations, clear the current location store data9
        if (location.isCurrentPosition && !valid.any { it.isCurrentPosition }) {
            currentLocationStore.clearCurrentLocation()
        }

        return location
    }

    fun emptyLocationListFake() {
        updateInnerData(emptyList())
    }

    fun deleteAllLocations() {
        updateInnerData(emptyList())
        viewModelScope.launchIO {
            locationRepository.deleteAll()
            refreshHelper.updateWidgetIfNecessary(emptyList())
        }
    }

    // MARK: - getter.
    fun getValidLocation(offset: Int?): Location? {
        if (offset == null) return null
        // ensure current index.
        var index: Int? = null
        validLocationList.value.let {
            for (i in it.indices) {
                if (it[i].formattedId == currentLocation.value?.location?.formattedId) {
                    index = i
                    break
                }
            }
        }

        return index?.let {
            return validLocationList.value.getOrNull(
                (it + offset + validLocationList.value.size) % validLocationList.value.size
            )
        }
    }

    // impl.

    // Repository
    suspend fun initLocations(): List<Location> {
        val list = locationRepository.getAllLocations()

        return list.map {
            it.copy(weather = weatherRepository.getWeatherByLocationId(it.formattedId))
        }
    }

    fun writeLocationList(locationList: List<Location>) {
        viewModelScope.launchIO {
            locationRepository.addAll(locationList)
        }
    }

    fun deleteLocation(location: Location) {
        viewModelScope.launchIO {
            // Note: we will have a gap in the listOrder, but this doesn't cause any issue, and
            // it will fix by itself on next rewrite of the full location list
            locationRepository.delete(location.formattedId)
            // It cascades delete location parameters, weather and so on
        }
    }

    fun getLocatePermissionList(context: Context) = refreshHelper.getPermissions(context)

    private suspend fun getWeather(
        context: Context,
        location: Location,
    ): Pair<Location, List<RefreshError>> {
        return try {
            val locationPositionErrors = if (location.isCurrentPosition) {
                refreshHelper.updateCurrentCoordinates(context, false)
            } else {
                emptyList()
            }

            val locationResult = refreshHelper.getLocation(context, location)
            if (locationResult.location.isUsable && !locationResult.location.needsGeocodeRefresh) {
                val ignoreCaching = SphericalUtil.computeDistanceBetween(
                    LatLng(locationResult.location.latitude, locationResult.location.longitude),
                    LatLng(location.latitude, location.longitude)
                ) > RefreshHelper.CACHING_DISTANCE_LIMIT
                val weatherResult = refreshHelper.getWeather(
                    context,
                    locationResult.location,
                    location.longitude != locationResult.location.longitude ||
                        location.latitude != locationResult.location.latitude,
                    ignoreCaching
                )
                val errors = locationPositionErrors + locationResult.errors + weatherResult.errors
                if (weatherResult.hasFreshData && errors.isEmpty()) {
                    WeatherUpdateNotifier(context).clearResolvedUpdateErrors(setOf(location.formattedId))
                }
                locationResult.location.copy(weather = weatherResult.weather) to errors
            } else {
                locationResult.location to (locationPositionErrors + locationResult.errors)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("BreezyWeather", "Could not refresh weather", e)
            location to listOf(RefreshError(RefreshErrorType.DATA_REFRESH_FAILED))
        }
    }

    companion object {
        private const val KEY_FORMATTED_ID = "formatted_id"
        private val DELAY_BEFORE_NEXT_MANUAL_REFRESH = 10.seconds.inWholeMilliseconds
    }
}
