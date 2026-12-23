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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarUrl
import kotlinx.coroutines.delay
import org.breezyweather.R
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import kotlin.math.abs
import kotlin.math.roundToInt

private const val CURRENT_RADAR_MAX_AGE_MILLIS = 20 * 60_000L

internal class RadarTimelineState(
    urls: List<RadarUrl>,
    nowMillis: Long = System.currentTimeMillis(),
) {
    private var frames by mutableStateOf(emptyList<RadarUrl>())
    private var selectedTime: Long? = null
    private var pausedIndex = 0

    val canPlay get() = frames.size > 1
    val lastIndex get() = frames.lastIndex
    val frame get() = frames.getOrNull(index)
    val playbackFrames get() = frames
    var displayedFrame by mutableStateOf<RadarUrl?>(null)
        internal set
    private var currentTime by mutableStateOf(nowMillis)
    val isCurrentFrame get() = (displayedFrame ?: frame)?.let {
        it == frames.lastOrNull() && currentTime - it.time.time in 0L until CURRENT_RADAR_MAX_AGE_MILLIS
    } == true

    var buffering by mutableStateOf(false)
        internal set

    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set

    init {
        updateFrames(urls, nowMillis)
    }

    fun updateFrames(urls: List<RadarUrl>, nowMillis: Long) {
        currentTime = nowMillis
        val observations = urls
            .filter { !it.isNowcast && it.time.time <= nowMillis }
            .distinctBy { it.time }
            .sortedBy { it.time }
        if (frames == observations) return

        val previousPlaybackTime = frame?.time
        frames = observations
        pausedIndex = selectedTime?.let { time ->
            frames.indices.minByOrNull { abs(frames[it].time.time - time) }
        } ?: lastIndex.coerceAtLeast(0)

        if (!canPlay) playing = false
        index = if (playing) {
            frames.indexOfFirst { it.time == previousPlaybackTime }.coerceAtLeast(0)
        } else {
            pausedIndex
        }
    }

    fun togglePlayback() {
        if (!canPlay) return
        playing = !playing
        if (!playing) index = pausedIndex
    }

    fun seek(position: Float) {
        if (frames.isEmpty()) return
        playing = false
        index = position.roundToInt().coerceIn(frames.indices)
        pausedIndex = index
        // Seeking to the end returns to following the newest observation as the feed updates.
        selectedTime = frames[index].time.time.takeUnless { index == lastIndex }
    }

    fun hasPlaybackBuffer(isReady: (RadarUrl) -> Boolean, hasFailed: (RadarUrl) -> Boolean): Boolean {
        val available = frames.count { !hasFailed(it) }
        if (available < 2) return false
        val needed = minOf(3, available)
        var ready = 0
        for (step in frames.indices) {
            val frame = frames[(index + step) % frames.size]
            if (hasFailed(frame)) continue
            if (!isReady(frame)) return false
            if (++ready == needed) return true
        }
        return false
    }

    // Only confirmed failures can be skipped. A pending observation keeps its place.
    fun nextBufferedIndex(isReady: (RadarUrl) -> Boolean, hasFailed: (RadarUrl) -> Boolean): Int? {
        for (step in 1..lastIndex) {
            val candidate = (index + step) % frames.size
            if (hasFailed(frames[candidate])) continue
            return candidate.takeIf { isReady(frames[it]) }
        }
        return null
    }

    fun advanceBuffered(next: Int) {
        if (playing && next in frames.indices) index = next
    }

    fun advance(isReady: (RadarUrl) -> Boolean) {
        if (!playing) return
        for (step in 1..lastIndex) {
            val next = (index + step) % frames.size
            if (isReady(frames[next])) {
                index = next
                return
            }
        }
    }
}

@Composable
internal fun rememberRadarTimeline(urls: List<RadarUrl>, vararg keys: Any?): RadarTimelineState {
    val timeline = remember(*keys) { RadarTimelineState(urls) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(timeline, urls, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var now = System.currentTimeMillis()
            while (true) {
                timeline.updateFrames(urls, now)
                val nextFrameTime = urls.asSequence()
                    .filter { !it.isNowcast && it.time.time > now }
                    .minOfOrNull { it.time.time }
                val currentExpiry = timeline.playbackFrames.lastOrNull()?.time?.time
                    ?.plus(CURRENT_RADAR_MAX_AGE_MILLIS)?.takeIf { it > now }
                val next = listOfNotNull(nextFrameTime, currentExpiry).minOrNull() ?: break
                delay(next - now)
                now = System.currentTimeMillis()
            }
        }
    }
    return timeline
}

@Composable
internal fun RadarTimeline(
    timeline: RadarTimelineState,
    location: Location?,
    modifier: Modifier = Modifier,
    showCurrentLabel: Boolean = true,
    reserveSpace: Boolean = false,
    expandedRadar: Boolean = false,
) {
    val frame = timeline.displayedFrame
    if (timeline.frame == null && !reserveSpace) return
    val context = LocalContext.current
    val visibility = if (timeline.frame == null) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier
    val maxLines = if (reserveSpace) 1 else Int.MAX_VALUE
    Row(
        modifier = modifier.fillMaxWidth().then(visibility),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            enabled = timeline.canPlay,
            onClick = timeline::togglePlayback,
            colors = IconButtonDefaults.iconButtonColors(contentColor = LocalContentColor.current)
        ) {
            Icon(
                painterResource(if (timeline.playing) R.drawable.ic_radar_pause else R.drawable.ic_radar_play),
                contentDescription = stringResource(
                    if (timeline.playing) R.string.action_pause_radar else R.string.action_play_radar
                )
            )
        }
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp, bottom = 8.dp)) {
            Slider(
                value = timeline.index.toFloat(),
                onValueChange = timeline::seek,
                enabled = timeline.lastIndex > 0,
                steps = (timeline.lastIndex - 1).coerceAtLeast(0),
                valueRange = 0f..timeline.lastIndex.coerceAtLeast(1).toFloat()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    when {
                        expandedRadar && timeline.buffering -> stringResource(R.string.radar_buffering)
                        showCurrentLabel && timeline.isCurrentFrame && (!expandedRadar || frame != null) ->
                            stringResource(R.string.map_current)
                        expandedRadar -> frame?.label.orEmpty()
                        else -> stringResource(R.string.map_past)
                    },
                    modifier = if (reserveSpace) Modifier.weight(1f) else Modifier,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    frame?.time?.getFormattedTime(location, context, context.is12Hour).orEmpty(),
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
