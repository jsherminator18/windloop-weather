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
import kotlin.time.Duration.Companion.milliseconds

private const val DEFAULT_RADAR_PALETTE = "6"
private const val MAP_STARTUP_TIMEOUT_MILLIS = 5_000L
private const val PLAYBACK_BUFFER_MILLIS = 1_500L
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
        var sharpReady by remember(timeline, palette, playbackUrls, playing) { mutableStateOf(false) }
        var sharpPlayback by remember(timeline, palette, playbackUrls, playing) { mutableStateOf(false) }
        val buffered = buildList {
            if (playing) addAll(playbackUrls)
            add(displayed)
            add(requested)
        }.filterNotNull().distinct()
        val tiles = remember(tileProvider) { RadarPlaybackTiles(tileProvider) }
        DisposableEffect(tiles) {
            onDispose { tiles.runtime.close() }
        }
        val priority = if (playing) {
            playbackOrder(playbackUrls, requested).take(PRIORITY_FRAME_COUNT)
        } else {
            listOfNotNull(requested)
        }
        SideEffect {
            tiles.priorityFrames = priority
            tiles.coverage.retain(buffered.toSet())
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
                        source = rememberRasterTileSource(tiles = listOf(url), tileSize = 256),
                        // A nonzero opacity lets the engine fetch tiles before the frame is shown.
                        opacity = const(if (url == displayed && (!playing || sharpPlayback)) opacity else 0.001f),
                        opacityTransition = TransitionOptions(duration = Duration.ZERO),
                        fadeDuration = const(if (playing) Duration.ZERO else 160.milliseconds)
                    )
                    if (playing) {
                        RasterLayer(
                            id = radarLayerId(url, coarse = true),
                            // A 512px source requests the parent zoom. The provider still returns 256px images.
                            source = rememberRasterTileSource(tiles = listOf(url), tileSize = 512),
                            opacity = const(if (url == displayed && !sharpPlayback) opacity else 0.001f),
                            opacityTransition = TransitionOptions(duration = Duration.ZERO),
                            fadeDuration = const(Duration.ZERO)
                        )
                    }
                }
            }
            if (location?.isUsable == true) RadarLocationDot(center, isLightTheme)
        }
        var viewportRendered by remember(mapState) { mutableStateOf(false) }
        LaunchedEffect(mapCamera, mapState) { mapCamera.track(mapState) }
        LaunchedEffect(mapState) {
            snapshotFlow { mapState.isCameraMoving }.collect { tiles.moving = it }
        }
        LaunchedEffect(mapState, buffered, timeline, palette, playbackUrls, playing) {
            val frames = buffered.toSet()
            loaded = loaded.intersect(frames)
            viewportRendered = false
            mapState.events.collect { event ->
                when {
                    event is MapEvent.CameraMoveStarted || event == MapEvent.CameraMoved -> {
                        viewportRendered = false
                        sharpReady = false
                        sharpPlayback = false
                        if (!playing) loaded = emptySet()
                    }
                    mapState.isCameraMoving -> Unit
                    event == MapEvent.Idle || event is MapEvent.FrameRendered -> {
                        val full = event == MapEvent.Idle ||
                            (event is MapEvent.FrameRendered && event.stats?.mode == RenderStats.Mode.Full)
                        if (full) viewportRendered = true
                        val camera = mapState.cameraPosition
                        val bounds = mapState.getVisibleBounds()
                        if (playing && bounds != null &&
                            ((!sharpReady && full) || (sharpReady && tiles.coverage.hasFailures))
                        ) {
                            val sharpTiles = visibleRadarTiles(bounds, camera.center, camera.zoom)
                            sharpReady = playbackUrls.all { mapState.style.layers[radarLayerId(it)] != null } &&
                                tiles.coverage.coversLoop(playbackUrls, sharpTiles)
                            if (!sharpReady) sharpPlayback = false
                        }
                        if (loaded == frames && !tiles.coverage.hasFailures) return@collect
                        val visible = bounds?.let {
                            visibleRadarTiles(it, camera.center, camera.zoom, tileSize = if (playing) 512 else 256)
                        }.orEmpty()
                        loaded = buffered.filterTo(mutableSetOf()) { url ->
                            // A complete render can reuse resident tiles. For early playback
                            // while the basemap loads, require exact coverage for each layer.
                            tiles.coverage.covers(url, visible, full || url in loaded) &&
                                mapState.style.layers[radarLayerId(url, coarse = playing)] != null
                        }
                    }
                }
            }
        }
        val prefetchUrls = if (playing) playbackUrls else listOfNotNull(requested)
        LaunchedEffect(mapState, prefetchUrls, timeline, palette, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                snapshotFlow {
                    if (mapState.isCameraMoving || !viewportRendered || loaded.isEmpty()) {
                        emptyList()
                    } else {
                        val camera = mapState.cameraPosition
                        mapState.getVisibleBounds()
                            ?.let { nearbyRadarTiles(it, camera.center, camera.zoom) }
                            .orEmpty()
                    }
                }.collectLatest { tiles ->
                    if (tiles.isNotEmpty()) {
                        delay(300)
                        // Sample once per idle period so advancing the loop never restarts downloads.
                        val current = timeline.frame?.withRadarPalette(palette)
                        tileProvider.prefetch(prefetchUrls, current, tiles)
                    }
                }
            }
        }
        // A layer can exist before its tiles are ready. Keep the previous frame visible until then.
        val canShowRequested = requested == null || requested in loaded
        LaunchedEffect(requestedFrame, canShowRequested) {
            if (canShowRequested) displayedFrame = requestedFrame
        }
        LaunchedEffect(mapState, timeline, playing, playbackUrls, palette, lifecycle) {
            if (playing) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    fun ready(frame: RadarUrl) = frame.withRadarPalette(palette) in loaded

                    while (timeline.playing) {
                        if (!timeline.hasReadyPair(::ready)) {
                            withTimeoutOrNull(PLAYBACK_BUFFER_MILLIS) {
                                snapshotFlow { timeline.hasReadyPair(::ready) }.first { it }
                            }
                            timeline.recoverPair(::ready)
                            if (!timeline.hasReadyPair(::ready)) continue
                        }
                        delay(PLAYBACK_FRAME_MILLIS)
                        // A tile failure can invalidate a frame during the delay.
                        if (timeline.hasReadyPair(::ready)) {
                            val previousIndex = timeline.index
                            timeline.advance(::ready)
                            if (timeline.index < previousIndex && sharpReady &&
                                !sharpPlayback && !mapState.isCameraMoving
                            ) {
                                // The new loop's first displayed frame must switch tiers with the rest.
                                displayedFrame = timeline.frame
                                sharpPlayback = true
                            }
                        }
                    }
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

private fun radarLayerId(url: String, coarse: Boolean = false): String {
    val id = "radar-frame-${url.hashCode().toUInt()}"
    return if (coarse) "$id-coarse" else id
}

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
