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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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

internal class RadarTimelineState(
    urls: List<RadarUrl>,
    nowMillis: Long = System.currentTimeMillis(),
) {
    private var frames by mutableStateOf(emptyList<RadarUrl>())
    private var history by mutableStateOf(emptyList<Int>())
    private var selectedFrame: RadarUrl? = null
    private var pausedIndex = 0

    val canPlay get() = history.size > 1
    val lastIndex get() = frames.lastIndex
    val frame get() = frames.getOrNull(index)
    val playbackDelayMillis get() = if (index == history.lastOrNull()) 1200L else 650L
    val playbackFrames get() = history.map { frames[it] }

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
        // An expired forecast is not an observation. Keep only the provider's observed frames in the past.
        val available = urls
            .filter { if (it.isNowcast) it.time.time > nowMillis else it.time.time <= nowMillis }
            .distinctBy { it.time }
            .sortedBy { it.time }
        if (frames == available) return

        val previousPlaybackFrame = frame
        frames = available
        history = frames.indices.filter { !frames[it].isNowcast }
        val defaultIndex = frames.indexOfFirst { it.isNowcast }.takeIf { it >= 0 } ?: history.lastOrNull() ?: 0
        pausedIndex = selectedFrame?.let { selected ->
            val matchingFrames = if (selected.isNowcast && selected.time.time <= nowMillis) {
                history
            } else {
                frames.indices.filter { frames[it].isNowcast == selected.isNowcast }
            }
            matchingFrames.minByOrNull { abs(frames[it].time.time - selected.time.time) }
        } ?: defaultIndex

        if (!canPlay) playing = false
        index = if (playing) {
            history.firstOrNull { frames[it].time == previousPlaybackFrame?.time } ?: history.first()
        } else {
            pausedIndex
        }
    }

    fun togglePlayback() {
        if (!canPlay) return
        playing = !playing
        index = if (playing) index.takeIf { it in history } ?: history.first() else pausedIndex
    }

    fun seek(position: Float) {
        if (frames.isEmpty()) return
        playing = false
        index = position.roundToInt().coerceIn(frames.indices)
        pausedIndex = index
        selectedFrame = frames[index]
    }

    fun advance() {
        if (playing) index = history.firstOrNull { it > index } ?: history.first()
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
                val next = urls.asSequence().map { it.time.time }.filter { it > now }.minOrNull() ?: break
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
) {
    val frame = timeline.frame ?: return
    val context = LocalContext.current
    Row(
        modifier = modifier.fillMaxWidth(),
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
                    if (timeline.buffering) stringResource(R.string.radar_buffering) else frame.label.orEmpty()
                )
                Text(frame.time.getFormattedTime(location, context, context.is12Hour))
            }
        }
    }
}
