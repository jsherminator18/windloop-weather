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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.sources.lorenz.LorenzAtlas
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.Anchor
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.spatialk.geojson.Position

@Composable
internal fun DarkSkyMap(
    mapCamera: WeatherMapCamera,
    location: Location,
    opacity: Float,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val center = Position(latitude = location.latitude, longitude = location.longitude)
    var retry by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        key(center, isLightTheme, retry) {
            val state = rememberMapState(
                baseStyle = radarBaseStyle(isLightTheme),
                initialCameraPosition = mapCamera.initialPosition(center)
            ) {
                Anchor.Below(predicate = { it.type == "symbol" && it.sourceLayer == "place" }) {
                    RasterLayer(
                        id = LorenzAtlas.ID,
                        source = rememberRasterTileSource(tiles = listOf(LorenzAtlas.TILES), tileSize = 1024) {
                            // Lorenz's Leaflet map uses native zoom 8 with a URL zoom offset of -2.
                            maxZoom = 6
                            attributionHtml = "<a href='${LorenzAtlas.INFO_URL}'>David Lorenz</a>"
                        },
                        opacity = const(atlasOpacity(opacity, isLightTheme))
                    )
                }
                if (location.isUsable) RadarLocationDot(center, isLightTheme)
            }
            LaunchedEffect(mapCamera, state) { mapCamera.track(state) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(state) {
                state.events.collect { event ->
                    if (event is MapEvent.StyleLoadFailed || event is MapEvent.SourceDataFailed) {
                        failed = true
                    }
                }
            }
            val loading by rememberMapLoadingCover(state)
            WeatherMapSurface(state, loading && !failed, Modifier.fillMaxSize())
            if (failed) {
                Surface {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.dark_sky_error))
                        TextButton(onClick = { retry++ }) {
                            Text(stringResource(R.string.action_refresh))
                        }
                    }
                }
            }
        }
    }
}

// The atlas colours the whole map. At the shared 80% default, use a lighter touch
// on the dark basemap to keep roads visible. Preserve both slider endpoints.
private fun atlasOpacity(value: Float, isLightTheme: Boolean): Float {
    val atDefault = if (isLightTheme) 0.4f else 0.3f
    return if (value <= 0.8f) {
        value * atDefault / 0.8f
    } else {
        1f - (1f - value) * (1f - atDefault) / 0.2f
    }
}
