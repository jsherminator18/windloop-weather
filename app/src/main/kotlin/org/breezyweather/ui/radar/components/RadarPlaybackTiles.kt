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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.compose.map.createMapRuntime
import org.maplibre.compose.resource.MapResourceError
import org.maplibre.compose.resource.MapResourceLoad
import org.maplibre.compose.resource.MapResourceLoadRequest
import org.maplibre.compose.resource.MapResourceProvider

internal const val CONCURRENT_RADAR_LOADS = 8
private const val TILE_LOAD_TIMEOUT_MILLIS = 5_000L

// Queue only cache misses. MapLibre can cancel queued requests for a discarded viewport.
internal class RadarPlaybackTiles(private val provider: LibreWxrTileProvider) : MapResourceProvider by provider {
    val runtime = createMapRuntime { resourceProvider = this@RadarPlaybackTiles }
    val coverage = RadarTileCoverage()

    private class Request(val frame: String, val tile: RadarTileCoordinate)

    private val queue = mutableListOf<Request>()
    private val queueRevision = MutableStateFlow(0L)
    private var inFlight = 0
    private var frames = emptyList<String>()
    private var visible = emptySet<RadarTileCoordinate>()

    fun prioritize(order: List<String>, viewport: Set<RadarTileCoordinate>) = synchronized(queue) {
        if (frames != order || visible != viewport) {
            frames = order
            visible = viewport
            queueRevision.value++
        }
    }

    override suspend fun load(request: MapResourceLoadRequest): MapResourceLoad {
        val (frame, tile) = parseRadarTile(request.url) ?: return provider.load(request)
        val cacheOnly = request.loadingMethod == MapResourceLoadRequest.LoadingMethod.CacheOnly
        val cached = when (request.loadingMethod) {
            MapResourceLoadRequest.LoadingMethod.CacheOnly -> provider.load(request)
            MapResourceLoadRequest.LoadingMethod.All -> provider.cached(request.url)
            else -> null
        }
        val result = if (cacheOnly || cached is MapResourceLoad.Bytes) {
            requireNotNull(cached)
        } else {
            loadQueued(request, Request(frame, tile))
        }
        // An empty tile is a valid observation without precipitation.
        if (result is MapResourceLoad.Bytes || result is MapResourceLoad.NoContent) {
            coverage.record(frame, tile)
        } else if (!cacheOnly) {
            coverage.recordFailure(frame, tile)
        }
        return result
    }

    private suspend fun loadQueued(request: MapResourceLoadRequest, pending: Request): MapResourceLoad {
        synchronized(queue) {
            queue.add(pending)
            queueRevision.value++
        }
        var admitted = false
        try {
            queueRevision.first {
                synchronized(queue) {
                    if (inFlight < CONCURRENT_RADAR_LOADS && queue.minByOrNull(::rank) === pending) {
                        queue.remove(pending)
                        inFlight++
                        admitted = true
                        queueRevision.value++
                    }
                    admitted
                }
            }
            return withTimeoutOrNull(TILE_LOAD_TIMEOUT_MILLIS) { provider.load(request) }
                ?: MapResourceLoad.Failed(MapResourceError.Connection, "Radar tile request timed out")
        } finally {
            synchronized(queue) {
                if (admitted) inFlight-- else queue.remove(pending)
                queueRevision.value++
            }
        }
    }

    private fun rank(request: Request): Int {
        val frameRank = frames.indexOf(request.frame).takeIf { it >= 0 } ?: frames.size
        val outsideViewport = visible.isNotEmpty() && request.tile !in visible
        return frameRank + if (outsideViewport) frames.size + 1 else 0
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

    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()

    private var activeFrames = emptySet<String>()

    @Synchronized
    fun retain(frames: Set<String>) {
        if (frames == activeFrames) return
        activeFrames = frames
        delivered.keys.retainAll(frames)
        failed.keys.retainAll(frames)
        changes.value++
    }

    @Synchronized
    fun record(frame: String, tile: RadarTileCoordinate) {
        if (frame !in activeFrames) return
        val recovered = failed[frame]?.remove(tile) == true
        val tiles = delivered.getOrPut(frame) { linkedSetOf() }
        val added = !tiles.remove(tile)
        tiles.add(tile)
        if (tiles.size > MAX_TRACKED_TILES_PER_FRAME) tiles.remove(tiles.first())
        if (added || recovered) changes.value++
    }

    @Synchronized
    fun recordFailure(frame: String, tile: RadarTileCoordinate) {
        if (frame !in activeFrames) return
        delivered[frame]?.remove(tile)
        val tiles = failed.getOrPut(frame) { linkedSetOf() }
        val added = !tiles.remove(tile)
        tiles.add(tile)
        if (tiles.size > MAX_TRACKED_TILES_PER_FRAME) tiles.remove(tiles.first())
        if (added) changes.value++
    }

    // A frame is only unavailable when none of its visible tiles can be shown.
    @Synchronized
    fun hasFailed(frame: String, visible: List<RadarTileCoordinate>): Boolean {
        val missing = failed[frame] ?: return false
        return if (visible.isEmpty()) {
            missing.isNotEmpty() && delivered[frame].isNullOrEmpty()
        } else {
            missing.containsAll(visible)
        }
    }

    // Failed tiles leave a gap, so they do not hold back the tiles that loaded.
    @Synchronized
    fun covers(frame: String, visible: List<RadarTileCoordinate>): Boolean {
        val loaded = delivered[frame].orEmpty()
        val missing = failed[frame].orEmpty()
        return visible.any { it in loaded } && visible.all { it in loaded || it in missing }
    }
}
