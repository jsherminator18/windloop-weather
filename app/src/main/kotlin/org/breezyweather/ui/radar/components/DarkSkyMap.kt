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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.sources.lorenz.LorenzAtlas
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.spatialk.geojson.Position

@Composable
internal fun DarkSkyMap(
    location: Location,
    isLightTheme: Boolean,
    onOpenAtlas: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val center = Position(latitude = location.latitude, longitude = location.longitude)
    var retry by remember { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        key(center, isLightTheme, retry) {
            val state = rememberMapState(
                baseStyle = radarBaseStyle(isLightTheme),
                initialCameraPosition = CameraPosition(center = center, zoom = RADAR_MAP_INITIAL_ZOOM)
            ) {
                RasterLayer(
                    id = LorenzAtlas.id,
                    source = rememberRasterTileSource(tiles = listOf(LorenzAtlas.TILES), tileSize = 1024) {
                        // Lorenz's Leaflet map uses native zoom 8 with a URL zoom offset of -2.
                        maxZoom = 6
                        attributionHtml = "<a href='${LorenzAtlas.INFO_URL}'>David Lorenz</a>"
                    },
                    opacity = const(0.5f)
                )
                if (location.isUsable) RadarLocationDot(center, isLightTheme)
            }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(state) {
                state.events.collect { event ->
                    if (event is MapEvent.StyleLoadFailed || event is MapEvent.SourceDataFailed) {
                        failed = true
                    }
                }
            }
            MaplibreMap(
                modifier = Modifier.fillMaxWidth().weight(1f),
                state = state,
                interactions = northUp
            )
            if (failed) {
                Text(stringResource(R.string.dark_sky_error))
                TextButton(onClick = { retry++ }) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
        }
        TextButton(onClick = onOpenAtlas) {
            Text(stringResource(R.string.dark_sky_atlas))
        }
        Text(
            text = stringResource(R.string.dark_sky_description),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}
