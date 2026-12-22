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

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.maplibre.compose.map.createMapRuntime
import org.maplibre.compose.resource.MapResourceLoad
import org.maplibre.compose.resource.MapResourceLoadRequest
import org.maplibre.compose.resource.MapResourceProvider

// Each map tracks only its own tile deliveries. Home snapshots and speculative cache fills
// share the HTTP cache but cannot make a frame eligible for playback.
internal class RadarPlaybackTiles(private val provider: LibreWxrTileProvider) : MapResourceProvider by provider {
    val runtime = createMapRuntime { resourceProvider = this@RadarPlaybackTiles }
    val coverage = RadarTileCoverage()
    private val background = Semaphore(2)

    @Volatile
    var priorityFrames: List<String> = emptyList()

    @Volatile
    var moving = false

    override suspend fun load(request: MapResourceLoadRequest): MapResourceLoad {
        val tile = parseRadarTile(request.url) ?: return provider.load(request)
        val (frame, coordinate) = tile
        val result = loadFrame(request, frame)
        if (result is MapResourceLoad.Bytes) coverage.record(frame, coordinate)
        return result
    }

    private suspend fun loadFrame(request: MapResourceLoadRequest, frame: String): MapResourceLoad {
        if (request.loadingMethod == MapResourceLoadRequest.LoadingMethod.CacheOnly) return provider.load(request)
        if (moving) {
            if (request.loadingMethod == MapResourceLoadRequest.LoadingMethod.All) {
                val cached = provider.cached(request.url)
                if (cached !is MapResourceLoad.Failed) return cached
            }
            // Give MapLibre time to cancel intermediate zoom levels without blocking cached parents.
            delay(120)
        }
        val priority = priorityFrames
        if (priority.isEmpty() || frame in priority) return provider.load(request)
        // Leave OkHttp host slots available for the displayed frame and its successors.
        return background.withPermit { provider.load(request) }
    }
}

private val radarTilePath = Regex("/256/(\\d+)/(\\d+)/(\\d+)/")

internal fun parseRadarTile(url: String): Pair<String, RadarTileCoordinate>? {
    val match = radarTilePath.find(url) ?: return null
    val (zoom, x, y) = match.destructured
    val coordinate = RadarTileCoordinate(
        zoom.toIntOrNull() ?: return null,
        x.toIntOrNull() ?: return null,
        y.toIntOrNull() ?: return null
    )
    return url.replaceRange(match.range, "/256/{z}/{x}/{y}/") to coordinate
}

internal fun playbackOrder(frames: List<String>, current: String?): List<String> {
    val start = frames.indexOf(current ?: return frames)
    return if (start <= 0) frames else frames.drop(start) + frames.take(start)
}

internal class RadarTileCoverage {
    private val delivered = mutableMapOf<String, LinkedHashSet<RadarTileCoordinate>>()

    @Synchronized
    fun retain(frames: Set<String>) {
        delivered.keys.retainAll(frames)
    }

    @Synchronized
    fun record(frame: String, tile: RadarTileCoordinate) {
        val tiles = delivered.getOrPut(frame) { linkedSetOf() }
        tiles.remove(tile)
        tiles.add(tile)
        if (tiles.size > MAX_TRACKED_TILES_PER_FRAME) tiles.remove(tiles.first())
    }

    @Synchronized
    fun covers(frame: String, visible: List<RadarTileCoordinate>): Boolean {
        val tiles = delivered[frame] ?: return false
        // MapLibre can overzoom an already drawn ancestor while the child tile is in flight.
        return visible.isNotEmpty() && visible.all { tile ->
            tile in tiles || (1..minOf(tile.zoom, 3)).any { levels ->
                RadarTileCoordinate(tile.zoom - levels, tile.x shr levels, tile.y shr levels) in tiles
            }
        }
    }
}
