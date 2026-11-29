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

package org.breezyweather.sources.wundermap

import android.content.Context
import org.breezyweather.ui.radar.INITIAL_ZOOM_LEVEL
import javax.inject.Inject

class WunderMapService @Inject constructor() : WunderMapServiceStub() {
    override val allowedDomains = arrayOf(
        "www.wunderground.com",
        "wunderground.com",
        "s.w-x.co",
        "api.weather.com",
        "tiles.weather.com",
        "api.mapbox.com",
        "tiles.mapbox.com"
    )
    override val blockedUrls = emptyArray<String>()

    override fun getWebViewUrl(context: Context, longitude: Double, latitude: Double): String =
        "https://www.wunderground.com/wundermap?lat=$latitude&lon=$longitude&zoom=$INITIAL_ZOOM_LEVEL&radar=1&wxstn=0"
}
