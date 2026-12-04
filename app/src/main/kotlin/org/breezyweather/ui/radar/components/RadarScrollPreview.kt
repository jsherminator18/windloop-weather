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

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.core.view.allViews
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.suspendCancellableCoroutine
import org.maplibre.compose.map.MapEvent
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.RenderStats
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val PREVIEW_MAX_WIDTH = 720
private const val PREVIEW_CAPTURE_INTERVAL_MS = 2_000L

@Composable
internal fun rememberRadarScrollPreview(
    mapState: MapState,
    attachment: Int,
    attached: Boolean,
    displayedFrame: String?,
    scrolling: Boolean,
): ImageBitmap? {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame by rememberUpdatedState(displayedFrame)
    val listScrolling by rememberUpdatedState(scrolling)
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var renderedAttachment by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(mapState, view, lifecycle, attachment, attached) {
        if (!attached) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastCaptureAt = -PREVIEW_CAPTURE_INTERVAL_MS
            var lastCapturedFrame: String? = null
            mapState.events.combine(snapshotFlow { listScrolling }) { event, moving ->
                event.takeUnless { moving }
            }.collect { event ->
                // A full frame can still be in the middle of placing or fading map labels.
                val settled = when (event) {
                    MapEvent.Idle -> true
                    is MapEvent.FrameRendered -> event.stats?.let { stats ->
                        stats.mode == RenderStats.Mode.Full && !stats.needsRepaint && !stats.placementChanged
                    } == true
                    else -> false
                }
                if (!settled) return@collect
                val currentFrame = frame ?: return@collect
                val returning = renderedAttachment != attachment
                val now = SystemClock.elapsedRealtime()
                if (!returning &&
                    (currentFrame == lastCapturedFrame || now - lastCaptureAt < PREVIEW_CAPTURE_INTERVAL_MS)
                ) {
                    return@collect
                }
                lastCaptureAt = now
                val bitmap = view.copyRadarSurface() ?: run {
                    if (!returning) return@collect
                    // The draw event can precede the surface posting its first buffer.
                    delay(64)
                    view.copyRadarSurface()
                }
                if (bitmap != null) {
                    preview = bitmap.asImageBitmap()
                    lastCapturedFrame = currentFrame
                }
                // The map has settled even on devices that do not support copying its surface.
                renderedAttachment = attachment
            }
        }
    }

    return if (renderedAttachment != attachment) preview else null
}

private suspend fun View.copyRadarSurface(): Bitmap? {
    // An Android map surface can extend past the scroll viewport. Read its complete buffer.
    val surface = allViews.filterIsInstance<SurfaceView>().firstOrNull {
        it.isAttachedToWindow && it.holder.surface.isValid && it.width > 0 && it.height > 0
    } ?: return null
    val width = surface.width.coerceAtMost(PREVIEW_MAX_WIDTH)
    val height = (surface.height * width.toFloat() / surface.width).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(
                surface,
                bitmap,
                { status -> continuation.resume(bitmap.takeIf { status == PixelCopy.SUCCESS }) },
                Handler(Looper.getMainLooper())
            )
        } catch (_: IllegalArgumentException) {
            // The surface can be destroyed between the validity check and the request.
            continuation.resume(null)
        }
    }
}
