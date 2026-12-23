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

import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.breezyweather.BreezyWeather
import org.maplibre.compose.map.createMapRuntime
import org.maplibre.compose.resource.MapResourceError
import org.maplibre.compose.resource.MapResourceKind
import org.maplibre.compose.resource.MapResourceLoad
import org.maplibre.compose.resource.MapResourceLoadRequest
import org.maplibre.compose.resource.MapResourceProvider
import org.maplibre.compose.resource.MapResourceRequest
import org.maplibre.compose.util.VisibleBounds
import org.maplibre.spatialk.geojson.Position
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlin.time.Instant

private const val MAX_PREFETCH_ZOOM = 12
private const val MAX_PREFETCH_REQUESTS = 48
internal const val PRIORITY_FRAME_COUNT = 3
internal const val MAX_TRACKED_TILES_PER_FRAME = 96
private const val RADAR_TILE_CACHE_BYTES = 64L * 1024 * 1024

// Route the live map and speculative requests through the same HTTP cache.
internal class LibreWxrTileProvider private constructor(context: Context) : MapResourceProvider {
    private val client = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "librewxr-tiles"), RADAR_TILE_CACHE_BYTES))
        .build()

    // Home previews share a runtime. Each expanded map tracks its own deliveries.
    val runtime by lazy { createMapRuntime { resourceProvider = this@LibreWxrTileProvider } }

    override fun accepts(request: MapResourceRequest): Boolean =
        request.kind == MapResourceKind.Tile && isLibreWxrRadarUrl(request.url)

    override suspend fun load(request: MapResourceLoadRequest): MapResourceLoad =
        fetch(request.url, cacheOnly = request.loadingMethod == MapResourceLoadRequest.LoadingMethod.CacheOnly)

    suspend fun cached(url: String): MapResourceLoad = fetch(url, cacheOnly = true)

    suspend fun prefetch(frameUrls: List<String>, current: String?, tiles: List<RadarTileCoordinate>) {
        val radarFrames = frameUrls.filter(::isLibreWxrRadarUrl)
        for (url in radarPrefetchUrls(radarFrames, current, tiles)) {
            if (fetch(url) is MapResourceLoad.Failed) return
        }
    }

    private suspend fun fetch(url: String, cacheOnly: Boolean = false): MapResourceLoad =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", BreezyWeather.instance.userAgent)
                .apply {
                    if (cacheOnly) cacheControl(CacheControl.Builder().onlyIfCached().build())
                }
                .build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(MapResourceLoad.Failed(MapResourceError.Connection, e.message.orEmpty()))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use {
                            when {
                                it.isSuccessful -> it.toTile()
                                it.code == 404 -> MapResourceLoad.NoContent()
                                cacheOnly && it.code == 504 ->
                                    MapResourceLoad.Failed(MapResourceError.NotFound, "Radar tile is not cached")
                                it.code == 429 -> MapResourceLoad.Failed(MapResourceError.RateLimit, it.message)
                                else -> MapResourceLoad.Failed(MapResourceError.Server, "HTTP ${it.code}")
                            }
                        }
                    } catch (e: IOException) {
                        MapResourceLoad.Failed(MapResourceError.Connection, e.message.orEmpty())
                    }
                    continuation.resume(result)
                }
            })
        }

    private fun Response.toTile(): MapResourceLoad {
        val bytes = body.bytes().takeIf { it.isNotEmpty() } ?: return MapResourceLoad.NoContent()
        if (!isRadarPng(bytes)) {
            return MapResourceLoad.Failed(MapResourceError.Server, "Invalid LibreWXR radar tile")
        }
        val freshness = cacheControl
        val expiresAt = if (freshness.maxAgeSeconds >= 0) {
            (headers.getDate("Date")?.time ?: receivedResponseAtMillis) + freshness.maxAgeSeconds * 1_000L
        } else {
            headers.getDate("Expires")?.time
        }
        return MapResourceLoad.Bytes(
            bytes = bytes,
            etag = header("ETag"),
            mustRevalidate = freshness.noCache || freshness.noStore || freshness.mustRevalidate,
            modified = headers.getDate("Last-Modified")?.time?.let(Instant::fromEpochMilliseconds),
            expires = expiresAt?.let(Instant::fromEpochMilliseconds)
        )
    }

    companion object {
        private var instance: LibreWxrTileProvider? = null

        @Synchronized
        fun getInstance(context: Context): LibreWxrTileProvider =
            instance ?: LibreWxrTileProvider(context.applicationContext).also { instance = it }
    }
}

internal fun isLibreWxrRadarUrl(url: String): Boolean = url.toHttpUrlOrNull()?.let {
    it.isHttps && it.host == "api.librewxr.net" && it.encodedPath.startsWith("/v2/radar/")
} == true

// Reject HTML error pages, wrong-size images and truncated responses before
// counting a delivery. Transparent 256px tiles are valid observations.
internal fun isRadarPng(bytes: ByteArray): Boolean {
    if (bytes.size < 57) return false
    val data = java.nio.ByteBuffer.wrap(bytes)
    return data.getLong(0) == 0x89504E470D0A1A0AuL.toLong() &&
        data.getInt(8) == 13 && data.getInt(12) == 0x49484452 &&
        data.getInt(16) == 256 && data.getInt(20) == 256 &&
        data.getLong(bytes.size - 8) == 0x49454E44AE426082L
}

internal data class RadarTileCoordinate(val zoom: Int, val x: Int, val y: Int) {
    fun resolve(template: String): String = template
        .replace("{z}", zoom.toString())
        .replace("{x}", x.toString())
        .replace("{y}", y.toString())
}

internal fun radarPrefetchUrls(
    frames: List<String>,
    current: String?,
    tiles: List<RadarTileCoordinate>,
): Sequence<String> {
    val ordered = playbackOrder(frames, current)
    // Warm the current and next two frames across nearby tiles before spending requests on later frames.
    return ordered.asSequence().chunked(PRIORITY_FRAME_COUNT)
        .flatMap { batch -> tiles.asSequence().flatMap { tile -> batch.asSequence().map(tile::resolve) } }
        .take(MAX_PREFETCH_REQUESTS)
}

internal fun visibleRadarTiles(
    bounds: VisibleBounds,
    center: Position,
    mapZoom: Double,
    tileSize: Int = 256,
): List<RadarTileCoordinate> {
    // Unwrapping both ends of a world-wide view can collapse them into one column.
    if (!mapZoom.isFinite() || abs(bounds.east - bounds.west) >= 360.0) return emptyList()
    // A 512px source covers the viewport with tiles one zoom level below the 256px source.
    val zoom = (mapZoom.roundToInt() + if (tileSize == 256) 1 else 0).coerceIn(0, 22)
    val worldSize = 1 shl zoom
    val west = tileX(unwrapLongitude(bounds.west, center.longitude), zoom)
    val east = tileX(unwrapLongitude(bounds.east, center.longitude), zoom)
    val north = tileY(bounds.north, zoom)
    val south = tileY(bounds.south, zoom)
    // For very wide views defer to the renderer's full-frame signal.
    if (east < west || (east - west + 1L) * (south - north + 1L) > MAX_TRACKED_TILES_PER_FRAME) return emptyList()
    return buildList {
        for (x in west..east) {
            for (y in north..south) add(RadarTileCoordinate(zoom, Math.floorMod(x, worldSize), y))
        }
    }
}

internal fun nearbyRadarTiles(bounds: VisibleBounds, center: Position, mapZoom: Double): List<RadarTileCoordinate> {
    // MapLibre rounds the covering zoom for 256-pixel raster tiles, one level above its 512-pixel camera scale.
    val zoom = mapZoom.roundToInt() + 1
    if (zoom !in 0..MAX_PREFETCH_ZOOM) return emptyList()

    val centerX = tileX(center.longitude, zoom)
    val centerY = tileY(center.latitude, zoom)
    val west = tileX(unwrapLongitude(bounds.west, center.longitude), zoom)
    val east = tileX(unwrapLongitude(bounds.east, center.longitude), zoom)
    val north = tileY(bounds.north, zoom)
    val south = tileY(bounds.south, zoom)
    val worldSize = 1 shl zoom

    val nearby = buildList {
        for (x in maxOf(west - 1, centerX - 8)..minOf(east + 1, centerX + 8)) {
            add(x to north - 1)
            add(x to south + 1)
        }
        for (y in maxOf(north, centerY - 8)..minOf(south, centerY + 8)) {
            add(west - 1 to y)
            add(east + 1 to y)
        }
    }.asSequence()
        .filter { (x, y) -> y in 0 until worldSize && abs(x - centerX) <= 8 }
        .sortedBy { (x, y) -> abs(x - centerX) + abs(y - centerY) }
        .map { (x, y) -> RadarTileCoordinate(zoom, Math.floorMod(x, worldSize), y) }
        .distinct()
        .take(8)
        .toList()

    if (zoom == MAX_PREFETCH_ZOOM) return nearby
    val closerX = Math.floorMod(centerX, worldSize) * 2
    val closerY = centerY * 2
    val closer = List(4) { index ->
        RadarTileCoordinate(zoom + 1, closerX + index % 2, closerY + index / 2)
    }
    return closer + nearby
}

private fun unwrapLongitude(longitude: Double, around: Double): Double =
    around + ((longitude - around + 180) % 360 + 360) % 360 - 180

private fun tileX(longitude: Double, zoom: Int): Int =
    floor((longitude + 180) / 360 * (1 shl zoom)).toInt()

private fun tileY(latitude: Double, zoom: Int): Int {
    val worldSize = 1 shl zoom
    val radians = latitude.coerceIn(-85.05112878, 85.05112878) * PI / 180
    return floor((1 - asinh(tan(radians)) / PI) / 2 * worldSize).toInt().coerceIn(0, worldSize - 1)
}
