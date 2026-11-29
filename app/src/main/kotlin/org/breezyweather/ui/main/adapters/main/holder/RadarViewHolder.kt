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

import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import breezyweather.domain.location.model.Location
import breezyweather.domain.radar.model.RadarInfo
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.source.RadarTileSource
import org.breezyweather.common.utils.helpers.IntentHelper
import org.breezyweather.ui.main.MainActivity
import org.breezyweather.ui.radar.components.RadarMap
import org.breezyweather.ui.radar.components.RadarTimeline
import org.breezyweather.ui.radar.components.preferredRadarPalette
import org.breezyweather.ui.radar.components.rememberRadarTimeline
import org.breezyweather.ui.radar.components.withRadarPalette
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import org.breezyweather.ui.theme.resource.providers.ResourceProvider

class RadarViewHolder(parent: ViewGroup) : AbstractMainCardViewHolder(
    ComposeView(parent.context).apply {
        layoutParams =
            RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }
) {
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
        (itemView as ComposeView).setContent {
            BreezyWeatherTheme(!isLightTheme) {
                key(location.formattedId, location.latitude, location.longitude) {
                    RadarCard(location, source, isLightTheme) {
                        IntentHelper.startRadarActivity(activity, location.formattedId)
                    }
                }
            }
        }
    }

    override fun onRecycleView() {
        super.onRecycleView()
        (itemView as ComposeView).disposeComposition()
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
    val uriHandler = LocalUriHandler.current
    val openLabel = stringResource(R.string.action_open_radar)
    var loading by remember(source) { mutableStateOf(true) }
    var radar by remember(source) { mutableStateOf<RadarInfo?>(null) }
    val history = remember(radar) {
        radar?.url.orEmpty().filter { it.time.time <= System.currentTimeMillis() }
    }
    val timeline = rememberRadarTimeline(history)
    val tileUrl = timeline.frame?.withRadarPalette(radar?.preferredRadarPalette())

    LaunchedEffect(source, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            loading = true
            radar = source?.getRadarInfo(context)?.info?.get("radar")
            loading = false
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.map_radar), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = openRadar) { Text(openLabel) }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clickable(onClickLabel = openLabel, onClick = openRadar),
                contentAlignment = Alignment.Center
            ) {
                if (tileUrl != null) {
                    RadarMap(
                        location = location,
                        tileUrl = tileUrl,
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
            if (tileUrl != null) {
                RadarTimeline(timeline, location)
                TextButton(onClick = { uriHandler.openUri("https://librewxr.net/#licensing") }) {
                    Text(stringResource(R.string.radar_data_attribution), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
