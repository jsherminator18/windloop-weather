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

    // Use up to three of OkHttp's five per-host slots to fill later frames.
    private val background = Semaphore(3)

    @Volatile
    var priorityFrames: List<String> = emptyList()

    @Volatile
    var moving = false

    override suspend fun load(request: MapResourceLoadRequest): MapResourceLoad {
        val tile = parseRadarTile(request.url) ?: return provider.load(request)
        val (frame, coordinate) = tile
        val generation = coverage.generation
        val result = loadFrame(request, frame)
        // A cache miss can still be satisfied by a subsequent network request.
        if (result is MapResourceLoad.Bytes) {
            coverage.record(frame, coordinate, generation)
        } else if (request.loadingMethod != MapResourceLoadRequest.LoadingMethod.CacheOnly) {
            coverage.recordFailure(frame, coordinate, generation)
        }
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

    private val failed = mutableMapOf<String, LinkedHashSet<RadarTileCoordinate>>()

    @Volatile
    var hasFailures = false
        private set

    private var activeFrames = emptySet<String>()

    @Volatile
    var generation = 0L
        private set

    @Synchronized
    fun retain(frames: Set<String>) {
        if (activeFrames.any { it !in frames }) generation++
        activeFrames = frames
        delivered.keys.retainAll(frames)
        failed.keys.retainAll(frames)
        hasFailures = failed.isNotEmpty()
    }

    @Synchronized
    fun record(frame: String, tile: RadarTileCoordinate, started: Long) {
        if (started != generation || frame !in activeFrames) return
        failed[frame]?.let {
            it.remove(tile)
            if (it.isEmpty()) failed.remove(frame)
            hasFailures = failed.isNotEmpty()
        }
        val tiles = delivered.getOrPut(frame) { linkedSetOf() }
        tiles.remove(tile)
        tiles.add(tile)
        if (tiles.size > MAX_TRACKED_TILES_PER_FRAME) tiles.remove(tiles.first())
    }

    @Synchronized
    fun recordFailure(frame: String, tile: RadarTileCoordinate, started: Long) {
        if (started != generation || frame !in activeFrames) return
        delivered[frame]?.remove(tile)
        val tiles = failed.getOrPut(frame) { linkedSetOf() }
        tiles.remove(tile)
        tiles.add(tile)
        if (tiles.size > MAX_TRACKED_TILES_PER_FRAME) tiles.remove(tiles.first())
        hasFailures = true
    }

    @Synchronized
    fun coversLoop(frames: List<String>, visible: List<RadarTileCoordinate>): Boolean =
        frames.isNotEmpty() && frames.all { covers(it, visible, rendered = visible.isEmpty()) }

    @Synchronized
    fun covers(frame: String, visible: List<RadarTileCoordinate>, rendered: Boolean = false): Boolean {
        // MapLibre may report idle even after a failed request. A known hole
        // overrides that signal until the tile succeeds or leaves the viewport.
        val missing = failed[frame]
        if (missing != null && (visible.isEmpty() || visible.any { it in missing })) return false
        if (rendered) return true
        val tiles = delivered[frame] ?: return false
        return visible.isNotEmpty() && tiles.containsAll(visible)
    }
}
