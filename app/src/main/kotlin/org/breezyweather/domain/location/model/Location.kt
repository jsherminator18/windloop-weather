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

package org.breezyweather.domain.location.model

import android.content.Context
import breezyweather.domain.location.model.Location
import breezyweather.domain.location.model.Location.Companion.CLOSE_DISTANCE
import breezyweather.domain.source.SourceFeature
import com.google.maps.android.SphericalUtil
import com.google.maps.android.model.LatLng
import org.breezyweather.R
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getRiseProgress
import org.breezyweather.sources.SourceManager

fun Location.getPlace(context: Context, showCurrentPositionInPriority: Boolean = false): String {
    if (showCurrentPositionInPriority && isCurrentPosition) {
        return context.getString(R.string.location_current)
    }
    if (!customName.isNullOrEmpty()) {
        return customName!!
    }
    if (cityAndDistrict.isNotEmpty()) {
        return cityAndDistrict
    }
    if (cityAndDistrict.isEmpty() && isCurrentPosition) {
        return context.getString(R.string.location_current)
    }
    return "$latitude, $longitude"
}

val Location.isDaylight: Boolean
    get() {
        val sunRiseProgress = getRiseProgress(
            astro = this.weather?.today?.sun,
            location = this
        )
        return 0 < sunRiseProgress && sunRiseProgress < 1
    }

fun Location.withWeatherSources(sourceManager: SourceManager, settings: SettingsManager): Location {
    if (forecastSource == "debug") return this

    fun selectSource(feature: SourceFeature, forecastSourceId: String? = null): String =
        sourceManager.resolvePreferredWeatherSource(
            this,
            feature,
            settings.getWeatherSource(feature),
            settings.getWeatherSourceOverride(formattedId, feature),
            forecastSourceId
        )

    val forecast = selectSource(SourceFeature.FORECAST)
    val current = selectSource(SourceFeature.CURRENT, forecast)
    return copy(
        storedFormattedId = formattedId,
        forecastSource = forecast,
        currentSource = current,
        airQualitySource = selectSource(SourceFeature.AIR_QUALITY),
        pollenSource = selectSource(SourceFeature.POLLEN),
        minutelySource = selectSource(SourceFeature.MINUTELY),
        alertSource = selectSource(SourceFeature.ALERT),
        normalsSource = selectSource(SourceFeature.NORMALS)
    )
}

fun Location.hasSameWeatherSources(other: Location): Boolean =
    forecastSource == other.forecastSource &&
        currentSource.orEmpty() == other.currentSource.orEmpty() &&
        airQualitySource.orEmpty() == other.airQualitySource.orEmpty() &&
        pollenSource.orEmpty() == other.pollenSource.orEmpty() &&
        minutelySource.orEmpty() == other.minutelySource.orEmpty() &&
        alertSource.orEmpty() == other.alertSource.orEmpty() &&
        normalsSource.orEmpty() == other.normalsSource.orEmpty()

fun Location.isCloseTo(location: Location): Boolean {
    return cityId == location.cityId ||
        SphericalUtil.computeDistanceBetween(
            LatLng(location.latitude, location.longitude),
            LatLng(latitude, longitude)
        ) < CLOSE_DISTANCE
}
