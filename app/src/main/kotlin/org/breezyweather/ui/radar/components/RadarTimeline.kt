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
import kotlin.math.roundToInt

internal class RadarTimelineState(urls: List<RadarUrl>) {
    private val frames = urls.distinctBy { it.time }.sortedBy { it.time }
    private val latestPast = frames.indexOfLast { it.time.time <= System.currentTimeMillis() }
    val canPlay = latestPast > 0
    val lastIndex = frames.lastIndex
    val frame get() = frames.getOrNull(index)

    var index by mutableIntStateOf(latestPast.coerceAtLeast(0))
        private set
    var playing by mutableStateOf(false)
        private set

    fun togglePlayback() {
        if (!canPlay) return
        if (!playing && index >= latestPast) index = 0
        playing = !playing
    }

    fun seek(position: Float) {
        playing = false
        index = position.roundToInt().coerceIn(frames.indices)
    }

    suspend fun advance() {
        delay(if (index == latestPast) 1200L else 650L)
        index = if (index >= latestPast) 0 else index + 1
    }
}

@Composable
internal fun rememberRadarTimeline(urls: List<RadarUrl>): RadarTimelineState {
    val timeline = remember(urls) { RadarTimelineState(urls) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(timeline, timeline.playing, lifecycle) {
        if (timeline.playing) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (timeline.playing) timeline.advance()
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
        IconButton(enabled = timeline.canPlay, onClick = timeline::togglePlayback) {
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
                Text(frame.label.orEmpty())
                Text(frame.time.getFormattedTime(location, context, context.is12Hour))
            }
        }
    }
}
