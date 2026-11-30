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

package org.breezyweather.ui.main.adapters.main.holder

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarInfo
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.getThemeColor
import org.breezyweather.common.source.RadarTileSource
import org.breezyweather.common.utils.helpers.IntentHelper
import org.breezyweather.ui.main.MainActivity
import org.breezyweather.ui.radar.components.RadarMap
import org.breezyweather.ui.radar.components.RadarTimeline
import org.breezyweather.ui.radar.components.preferredRadarPalette
import org.breezyweather.ui.radar.components.rememberRadarTimeline
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import org.breezyweather.ui.theme.resource.providers.ResourceProvider

class RadarViewHolder(parent: ViewGroup) : AbstractMainCardViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.container_main_radar_card, parent, false)
) {
    private val content = itemView.findViewById<ComposeView>(R.id.radar_card_content).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    override fun onBindView(
        activity: BreezyActivity,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        super.onBindView(activity, location, provider, listAnimationEnabled, itemAnimationEnabled)
        val source = (activity as MainActivity).sourceManager.getRadarSource("librewxr") as? RadarTileSource
        val isLightTheme = ThemeManager.isLightTheme(activity, location)
        content.setContent {
            BreezyWeatherTheme(!isLightTheme) {
                key(location.formattedId, location.latitude, location.longitude) {
                    RadarCard(location, source, isLightTheme) {
                        IntentHelper.startRadarActivity(activity, location)
                    }
                }
            }
        }
    }

    override fun onRecycleView() {
        super.onRecycleView()
        content.disposeComposition()
    }
}

@Composable
private fun RadarCard(
    location: Location,
    source: RadarTileSource?,
    isLightTheme: Boolean,
    openRadar: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val openLabel = stringResource(R.string.action_open_radar)
    var loading by remember(source) { mutableStateOf(true) }
    var radar by remember(source) { mutableStateOf<RadarInfo?>(null) }
    val history = remember(radar) {
        radar?.url.orEmpty().filter { it.time.time <= System.currentTimeMillis() }
    }
    val timeline = rememberRadarTimeline(history)

    LaunchedEffect(source, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            loading = true
            radar = source?.getRadarInfo(context)?.info?.get("radar")
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = dimensionResource(R.dimen.large_margin),
                end = dimensionResource(R.dimen.small_margin)
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titleColor = Color(context.getThemeColor(com.google.android.material.R.attr.colorSurfaceInverse))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_map),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = titleColor
                )
                Text(
                    text = stringResource(R.string.map_radar),
                    modifier = Modifier.semantics { heading() },
                    color = titleColor,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            TextButton(onClick = openRadar) { Text(openLabel) }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clickable(onClickLabel = openLabel, onClick = openRadar),
            contentAlignment = Alignment.Center
        ) {
            if (timeline.frame != null) {
                RadarMap(
                    location = location,
                    timeline = timeline,
                    palette = radar?.preferredRadarPalette(),
                    isLightTheme = isLightTheme,
                    modifier = Modifier.matchParentSize(),
                    interactive = false
                )
            } else if (loading) {
                CircularProgressIndicator()
            } else {
                Text(stringResource(R.string.message_radar_unavailable), modifier = Modifier.padding(16.dp))
            }
        }
        if (timeline.frame != null) {
            RadarTimeline(timeline, location)
        }
    }
}
