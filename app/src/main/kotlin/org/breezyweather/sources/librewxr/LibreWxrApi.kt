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

package org.breezyweather.sources.librewxr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import org.breezyweather.sources.librewxr.json.LibreWxrWeatherMapsResult
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

interface LibreWxrApi {
    @GET("public/weather-maps.json")
    suspend fun getWeatherMaps(): LibreWxrWeatherMapsResult

    @GET("health")
    suspend fun getHealth(): LibreWxrHealth

    @Streaming
    @GET
    suspend fun getColorTable(@Url url: String): ResponseBody
}

@Serializable
data class LibreWxrHealth(
    @SerialName("color_schemes") val colorSchemes: Palette? = null,
) {
    @Serializable
    data class Palette(val version: String? = null)
}
