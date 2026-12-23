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

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.UiComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarInfo
import breezyweather.domain.radar.model.RadarUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MapUiOptions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.RenderStats
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.style.TransitionOptions
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position
import kotlin.time.Duration

private const val DEFAULT_RADAR_PALETTE = "6"
private const val MAP_STARTUP_TIMEOUT_MILLIS = 5_000L
internal const val PLAYBACK_FRAME_MILLIS = 650L

internal fun RadarInfo.preferredRadarPalette(savedPalette: String?): String? {
    val palettes = colorSchemes.orEmpty()
    return palettes.firstOrNull { it.replacePath == savedPalette }?.replacePath
        ?: palettes.firstOrNull { it.name.equals("NEXRAD Level III", ignoreCase = true) }?.replacePath
        ?: palettes.firstOrNull {
            it.replacePath != "255" &&
                !it.name.contains("grayscale", ignoreCase = true) &&
                !it.name.contains("black", ignoreCase = true)
        }?.replacePath
        ?: palettes.firstOrNull()?.replacePath
}

internal fun RadarUrl.withRadarPalette(palette: String?): String = url.replace(
    "\$color",
    palette ?: DEFAULT_RADAR_PALETTE
)

internal const val RADAR_MAP_INITIAL_ZOOM = 7.5

// The screen keeps the viewport while each source owns its own MapLibre runtime and layers.
internal class WeatherMapCamera {
    private var lastPosition: CameraPosition? = null

    fun initialPosition(center: Position): CameraPosition =
        lastPosition ?: CameraPosition(center = center, zoom = RADAR_MAP_INITIAL_ZOOM)

    suspend fun track(state: MapState) {
        snapshotFlow { state.cameraPosition }.collect { lastPosition = it }
    }
}

private val northUp = MapInteractions {
    camera {
        rotate { enabled = false }
        pitch { enabled = false }
    }
}

@Composable
@UiComposable
internal fun RadarMap(
    mapCamera: WeatherMapCamera,
    location: Location?,
    timeline: RadarTimelineState,
    palette: String?,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
    opacity: Float = 0.8f,
) {
    val style = radarBaseStyle(isLightTheme)
    val center = Position(latitude = location?.latitude ?: 0.0, longitude = location?.longitude ?: 0.0)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current.applicationContext
    val tileProvider = remember(context) { LibreWxrTileProvider.getInstance(context) }
    val requestedFrame = timeline.frame
    val requested = requestedFrame?.withRadarPalette(palette)
    val playbackFrames = timeline.playbackFrames
    val playbackUrls = remember(playbackFrames, palette) {
        playbackFrames.map { it.withRadarPalette(palette) }.distinct()
    }
    val playing = timeline.playing
    key(style, center) {
        var displayedFrame by remember(timeline, palette) { mutableStateOf<RadarUrl?>(null) }
        val displayed = displayedFrame?.withRadarPalette(palette)
        var loaded by remember(timeline, palette) { mutableStateOf(emptySet<String>()) }
        var failed by remember(timeline, palette) { mutableStateOf(emptySet<String>()) }
        var visible by remember { mutableStateOf<List<RadarTileCoordinate>?>(null) }
        val tiles = remember(tileProvider) { RadarPlaybackTiles(tileProvider) }
        DisposableEffect(tiles) {
            onDispose { tiles.runtime.close() }
        }
        val buffered = buildList {
            if (playing) addAll(playbackUrls)
            add(displayed)
            add(requested)
        }.filterNotNull().distinct()
        val visibleTiles = visible.orEmpty().toSet()
        SideEffect {
            tiles.coverage.retain((playbackUrls + buffered).toSet())
            val order = if (playing) playbackOrder(playbackUrls, displayed ?: requested) else listOfNotNull(requested)
            tiles.prioritize(order, visibleTiles)
        }
        val mapState = rememberMapState(
            runtime = tiles.runtime,
            baseStyle = style,
            initialCameraPosition = mapCamera.initialPosition(center)
        ) {
            for (url in buffered) {
                key(url) {
                    RasterLayer(
                        id = radarLayerId(url),
                        source = rememberRasterTileSource(tiles = listOf(url), tileSize = 256) {
                            maxZoom = MAX_RADAR_TILE_ZOOM
                        },
                        // A nonzero opacity lets the engine fetch tiles before the frame is shown.
                        opacity = const(if (url == displayed) opacity else 0.001f),
                        opacityTransition = TransitionOptions(duration = Duration.ZERO),
                        fadeDuration = const(Duration.ZERO)
                    )
                }
            }
            if (location?.isUsable == true) RadarLocationDot(center, isLightTheme)
        }
        LaunchedEffect(mapCamera, mapState) { mapCamera.track(mapState) }
        LaunchedEffect(mapState, buffered, timeline, palette) {
            val trackedFrames = buffered.filter(::isLibreWxrRadarUrl).toSet()
            var fullRender = false
            merge(mapState.events, tiles.coverage.revision.map { null }).collect { event ->
                val camera = mapState.cameraPosition
                val viewport = mapState.getVisibleBounds()?.let {
                    visibleRadarTiles(it, camera.center, camera.zoom)
                }
                if (viewport != visible || event is MapEvent.CameraMoveStarted) fullRender = false
                visible = viewport
                val rendered = event == MapEvent.Idle ||
                    (event is MapEvent.FrameRendered && event.stats?.mode == RenderStats.Mode.Full)
                if (rendered && !mapState.isCameraMoving) fullRender = true

                val coordinates = viewport.orEmpty()
                val missingFrames = buffered.filterTo(mutableSetOf()) { tiles.coverage.hasFailed(it, coordinates) }
                failed = missingFrames
                loaded = buffered.filterTo(mutableSetOf()) { url ->
                    val trackable = url in trackedFrames && coordinates.isNotEmpty()
                    val ready = if (trackable) tiles.coverage.covers(url, coordinates) else fullRender
                    ready && url !in missingFrames && mapState.style.layers[radarLayerId(url)] != null
                }
            }
        }
        val prefetchUrls = if (playing) playbackUrls else listOfNotNull(requested)
        LaunchedEffect(mapState, prefetchUrls, timeline, palette, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                snapshotFlow {
                    if (mapState.isCameraMoving || prefetchUrls.isEmpty() || !loaded.containsAll(prefetchUrls)) {
                        emptyList()
                    } else {
                        val camera = mapState.cameraPosition
                        mapState.getVisibleBounds()
                            ?.let { nearbyRadarTiles(it, camera.center, camera.zoom) }
                            .orEmpty()
                    }
                }.collectLatest { nearby ->
                    if (nearby.isNotEmpty()) {
                        delay(300)
                        tileProvider.prefetch(prefetchUrls, timeline.frame?.withRadarPalette(palette), nearby)
                    }
                }
            }
        }
        // Keep the displayed observation on the map while its successors load.
        val canShowRequested = requested == null || requested in loaded
        LaunchedEffect(requestedFrame, canShowRequested) {
            if (canShowRequested) displayedFrame = requestedFrame
        }
        var lastAdvance by remember(timeline, palette, playing) { mutableStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(mapState, timeline, playing, playbackUrls, palette, lifecycle) {
            if (!playing) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                fun ready(frame: RadarUrl) = frame.withRadarPalette(palette) in loaded
                fun unavailable(frame: RadarUrl) = frame.withRadarPalette(palette) in failed
                try {
                    var started = false
                    while (timeline.playing) {
                        // Refill the buffer whenever playback catches up with the downloads or the map moves past them.
                        if (!started || timeline.nextBufferedIndex(::ready, ::unavailable) == null) {
                            if (!timeline.hasPlaybackBuffer(::ready, ::unavailable)) {
                                timeline.buffering = true
                                snapshotFlow { timeline.hasPlaybackBuffer(::ready, ::unavailable) }.first { it }
                            }
                            timeline.buffering = false
                            started = true
                        }
                        delay((lastAdvance + PLAYBACK_FRAME_MILLIS - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                        val next = timeline.nextBufferedIndex(::ready, ::unavailable) ?: continue
                        timeline.advanceBuffered(next)
                        displayedFrame = timeline.frame
                        lastAdvance = SystemClock.elapsedRealtime()
                    }
                } finally {
                    timeline.buffering = false
                }
            }
        }
        var showLoadingCover by rememberMapLoadingCover(mapState)
        LaunchedEffect(displayedFrame) {
            if (displayedFrame != null) showLoadingCover = false
        }
        SideEffect { timeline.displayedFrame = displayedFrame.takeUnless { showLoadingCover } }
        WeatherMapSurface(mapState, showLoadingCover, modifier)
    }
}

@Composable
internal fun rememberMapLoadingCover(mapState: MapState): MutableState<Boolean> {
    val loading = remember(mapState) { mutableStateOf(true) }
    LaunchedEffect(mapState) {
        withTimeoutOrNull(MAP_STARTUP_TIMEOUT_MILLIS) {
            mapState.events.first { event ->
                event == MapEvent.Idle || event is MapEvent.StyleLoadFailed ||
                    (event is MapEvent.FrameRendered && event.stats?.mode == RenderStats.Mode.Full)
            }
        }
        loading.value = false
    }
    return loading
}

@Composable
internal fun WeatherMapSurface(
    mapState: MapState,
    showLoadingCover: Boolean,
    modifier: Modifier = Modifier,
    viewportInsets: PaddingValues = PaddingValues(),
) {
    val loadingColor = MaterialTheme.colorScheme.surface
    MaplibreMap(
        modifier = modifier,
        state = mapState,
        viewportInsets = viewportInsets,
        interactions = northUp,
        uiOptions = MapUiOptions.Standard,
        // An explicit overlay also keeps MapLibre's default logo and controls hidden.
        overlay = {
            Box(Modifier.fillMaxSize()) {
                if (showLoadingCover) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(loadingColor),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    )
}

private fun radarLayerId(url: String): String = "radar-frame-${url.hashCode().toUInt()}"

internal fun radarBaseStyle(isLightTheme: Boolean): BaseStyle {
    val style = if (isLightTheme) "liberty" else "dark"
    return BaseStyle.Uri("https://tiles.openfreemap.org/styles/$style")
}

@Composable
internal fun RadarLocationDot(center: Position, isLightTheme: Boolean) {
    val marker = remember(center) { GeoJsonData.Features(Point(center)) }
    CircleLayer(
        id = "radar-location-dot",
        source = rememberGeoJsonSource(data = marker),
        color = const(if (isLightTheme) Color(0xFF627887) else Color(0xFF8298A6)),
        radius = const(3.dp)
    )
}
