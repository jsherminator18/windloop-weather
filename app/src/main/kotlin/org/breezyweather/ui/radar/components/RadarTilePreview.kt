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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.breezyweather.R
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.MapSnapshotException
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.spatialk.geojson.Position
import kotlin.time.Duration

private const val PREVIEW_MAX_WIDTH = 640
private const val PREVIEW_MAX_HEIGHT = 320
private const val SNAPSHOT_TIMEOUT_MILLIS = 8_000L

@Composable
internal fun RadarTilePreview(
    location: Location,
    timeline: RadarTimelineState,
    palette: String?,
    isLightTheme: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val runtime = remember(context) { LibreWxrTileProvider.getInstance(context).runtime }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val center = Position(latitude = location.latitude, longitude = location.longitude)
    val canRender by rememberUpdatedState(active)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val frames = remember(timeline.playbackFrames, palette) {
        timeline.playbackFrames.map { it.withRadarPalette(palette) }.distinct()
    }
    val requestedFrame = timeline.frame
    val requested = requestedFrame?.withRadarPalette(palette)
    val requestedFrames by rememberUpdatedState(
        if (timeline.playing) frames.asReversed() else listOfNotNull(requested)
    )
    val images = remember(center, isLightTheme, palette, size, density, direction) {
        mutableStateMapOf<String, ImageBitmap>()
    }
    var lastSnapshot by remember(center, isLightTheme, palette) {
        mutableStateOf<Pair<RadarUrl, ImageBitmap>?>(null)
    }
    var failedFrame by remember(images) { mutableStateOf<String?>(null) }

    LaunchedEffect(images, frames) {
        images.keys.retainAll(frames.toSet())
    }
    LaunchedEffect(runtime, lifecycle, images) {
        if (size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val scale = minOf(1f, PREVIEW_MAX_WIDTH.toFloat() / size.width, PREVIEW_MAX_HEIGHT.toFloat() / size.height)
        val renderDensity = Density(density.density * scale, density.fontScale)
        val renderSize = with(density) { DpSize(size.width.toDp(), size.height.toDp()) }
        var renderUrl by mutableStateOf<String?>(null)
        val snapshotter = lazy {
            runtime.createSnapshotter(baseStyle = radarBaseStyle(isLightTheme)) {
                renderUrl?.let { url ->
                    RasterLayer(
                        id = "radar-preview",
                        source = rememberRasterTileSource(tiles = listOf(url), tileSize = 256),
                        opacity = const(0.8f),
                        fadeDuration = const(Duration.ZERO)
                    )
                }
                if (location.isUsable) RadarLocationDot(center, isLightTheme)
            }
        }
        try {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                snapshotFlow { if (canRender) requestedFrames else emptyList() }.collectLatest { urls ->
                    urls.forEach { url ->
                        if (url !in images) {
                            renderUrl = url
                            val image = try {
                                withTimeoutOrNull(SNAPSHOT_TIMEOUT_MILLIS) {
                                    snapshotter.value.capture(renderSize) {
                                        cameraPosition = CameraPosition(center = center, zoom = RADAR_MAP_INITIAL_ZOOM)
                                        this.density = renderDensity
                                        layoutDirection = direction
                                    }
                                }
                            } catch (_: MapSnapshotException) {
                                null
                            }
                            if (image != null) {
                                images[url] = image
                            } else {
                                failedFrame = url
                            }
                        }
                    }
                }
            }
        } finally {
            if (snapshotter.isInitialized()) snapshotter.value.close()
        }
    }
    LaunchedEffect(timeline, timeline.playing, active, images, frames, lifecycle) {
        if (!timeline.playing || !active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                if (images.size < 2) {
                    timeline.buffering = true
                    snapshotFlow { frames.count { it in images } >= 2 || failedFrame != null }.first { it }
                    timeline.buffering = false
                }
                while (timeline.playing) {
                    delay(PLAYBACK_FRAME_MILLIS)
                    timeline.advance { it.withRadarPalette(palette) in images }
                }
            } finally {
                timeline.buffering = false
            }
        }
    }

    val image = requested?.let { images[it] }
    val snapshot = if (requestedFrame != null && image != null) requestedFrame to image else lastSnapshot
    SideEffect {
        lastSnapshot = snapshot
        timeline.displayedFrame = snapshot?.first
    }
    Box(modifier.onSizeChanged { size = it }, contentAlignment = Alignment.Center) {
        val visibleImage = snapshot?.second
        if (visibleImage != null) {
            Image(
                visibleImage,
                contentDescription = null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
        } else if (requested != null && requested == failedFrame) {
            Text(stringResource(R.string.message_radar_unavailable))
        } else if (active) {
            CircularProgressIndicator()
        }
    }
}
