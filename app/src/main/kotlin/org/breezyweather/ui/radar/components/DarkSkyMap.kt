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
import androidx.compose.foundation.layout.PaddingValues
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
import kotlinx.serialization.json.JsonPrimitive
import org.breezyweather.R
import org.breezyweather.sources.lorenz.LorenzAtlas
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.Anchor
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.StyleLoadState
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.spatialk.geojson.Position

// OpenFreeMap Liberty and Dark use different IDs for major roads.
private fun isMajorRoad(id: String): Boolean =
    id.startsWith("road_secondary_tertiary") || id.startsWith("road_trunk_primary") ||
        id.startsWith("road_motorway") || id.startsWith("highway_major") || id.startsWith("highway_motorway")

@Composable
internal fun DarkSkyMap(
    mapCamera: WeatherMapCamera,
    location: Location,
    opacity: Float,
    isLightTheme: Boolean,
    viewportInsets: PaddingValues,
) {
    val center = Position(latitude = location.latitude, longitude = location.longitude)
    var retry by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        key(center, isLightTheme, retry) {
            val state = rememberMapState(
                baseStyle = radarBaseStyle(isLightTheme),
                initialCameraPosition = mapCamera.initialPosition(center)
            ) {
                Anchor.Below(predicate = { layer ->
                    isMajorRoad(layer.id) || layer.sourceLayer == "boundary" || layer.sourceLayer == "place"
                }) {
                    val atlas = rememberRasterTileSource(tiles = listOf(LorenzAtlas.TILES), tileSize = 1024) {
                        // Lorenz's Leaflet map uses native zoom 8 with a URL zoom offset of -2.
                        maxZoom = 6
                        attributionHtml = "<a href='${LorenzAtlas.INFO_URL}'>David Lorenz</a>"
                    }
                    RasterLayer(
                        id = LorenzAtlas.ID,
                        source = atlas,
                        opacity = const(opacity),
                        saturation = const(0.25f),
                        contrast = const(0.12f)
                    )
                }
                if (location.isUsable) RadarLocationDot(center, isLightTheme)
            }
            val style = state.style
            LaunchedEffect(style, style.loadState) {
                if (style.loadState != StyleLoadState.Ready) return@LaunchedEffect
                for (layer in style.layers) {
                    val paint = layer.asMutable ?: continue
                    when {
                        layer.type == "symbol" && layer.sourceLayer == "place" -> {
                            val text = if (isLightTheme) "#16191E" else "#BFBFBF"
                            val halo = if (isLightTheme) "#FFFFFF" else "#101318"
                            paint.setPaintProperty("text-color", JsonPrimitive(text))
                            paint.setPaintProperty("text-halo-color", JsonPrimitive(halo))
                            paint.setPaintProperty("text-halo-width", JsonPrimitive(1.5f))
                            paint.setPaintProperty("text-halo-blur", JsonPrimitive(0.5f))
                        }
                        layer.type == "line" && layer.sourceLayer == "boundary" -> {
                            val color = if (isLightTheme) "#45485A" else "#777777"
                            paint.setPaintProperty("line-color", JsonPrimitive(color))
                            paint.setPaintProperty("line-opacity", JsonPrimitive(0.65f))
                        }
                        layer.type == "line" && isMajorRoad(layer.id) -> {
                            if (!isLightTheme && !layer.id.endsWith("_casing")) {
                                paint.setPaintProperty("line-color", JsonPrimitive("#999999"))
                            }
                            paint.setPaintProperty("line-opacity", JsonPrimitive(0.55f))
                        }
                    }
                }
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
            WeatherMapSurface(state, loading && !failed, Modifier.fillMaxSize(), viewportInsets)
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
