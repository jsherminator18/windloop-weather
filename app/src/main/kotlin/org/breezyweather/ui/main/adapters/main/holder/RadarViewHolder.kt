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
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.flow.first
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.getThemeColor
import org.breezyweather.common.extensions.isDarkMode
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

class RadarViewHolder(
    parent: ViewGroup,
    private val radarRefreshCount: IntState,
    private val listScrolling: State<Boolean>,
) : AbstractMainCardViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.container_main_radar_card, parent, false)
) {
    private var attached by mutableStateOf(false)
    private var attachment by mutableIntStateOf(0)
    private val content = itemView.findViewById<ComposeView>(R.id.radar_card_content).apply {
        // Keep the map and timeline when RecyclerView pools the card during a scroll.
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                attachment++
                attached = true
            }

            override fun onViewDetachedFromWindow(view: View) {
                attached = false
            }
        })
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
        val cardContext = itemView.context
        val cardContentColor = Color(cardContext.getThemeColor(com.google.android.material.R.attr.colorOnSurface))
        content.setContent {
            BreezyWeatherTheme(cardContext.isDarkMode) {
                CompositionLocalProvider(LocalContentColor provides cardContentColor) {
                    key(location.formattedId, location.latitude, location.longitude) {
                        RadarCard(
                            location,
                            source,
                            isLightTheme,
                            radarRefreshCount.intValue,
                            attached,
                            attachment,
                            listScrolling.value
                        ) {
                            IntentHelper.startRadarActivity(activity, location)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarCard(
    location: Location,
    source: RadarTileSource?,
    isLightTheme: Boolean,
    refreshCount: Int,
    attached: Boolean,
    attachment: Int,
    scrolling: Boolean,
    openRadar: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val openLabel = stringResource(R.string.action_open_radar)
    val canLoad by rememberUpdatedState(attached && !scrolling)
    var hasMap by remember { mutableStateOf(false) }
    var loading by remember(source) { mutableStateOf(true) }
    var radar by remember(source) { mutableStateOf<RadarInfo?>(null) }
    val timeline = rememberRadarTimeline(radar?.url.orEmpty(), location.formattedId, source?.id, refreshCount)

    LaunchedEffect(source, lifecycle, refreshCount) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { canLoad }.first { it }
            loading = true
            source?.getRadarInfo(context)?.info?.get("radar")?.takeIf { it.url.isNotEmpty() }?.let {
                radar = it
            }
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = dimensionResource(R.dimen.large_margin)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_map),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = stringResource(R.string.map_radar),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clickable(onClickLabel = openLabel, onClick = openRadar),
            contentAlignment = Alignment.Center
        ) {
            if (timeline.frame != null && (hasMap || !scrolling)) {
                SideEffect { hasMap = true }
                RadarMap(
                    location = location,
                    timeline = timeline,
                    palette = radar?.preferredRadarPalette(),
                    isLightTheme = isLightTheme,
                    modifier = Modifier.matchParentSize(),
                    interactive = false,
                    playbackActive = attached,
                    previewAttachment = attachment,
                    tileScrolling = scrolling
                )
            } else if (loading || timeline.frame != null) {
                if (!scrolling) CircularProgressIndicator()
            } else {
                Text(stringResource(R.string.message_radar_unavailable), modifier = Modifier.padding(16.dp))
            }
        }
        RadarTimeline(timeline, location, reserveSpace = true)
    }
}
