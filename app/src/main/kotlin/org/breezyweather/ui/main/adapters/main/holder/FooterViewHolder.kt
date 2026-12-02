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

import android.animation.Animator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.CallSuper
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import breezyweather.domain.location.model.Location
import breezyweather.domain.source.SourceFeature
import org.breezyweather.R
import org.breezyweather.common.extensions.splitKeeping
import org.breezyweather.common.options.appearance.CardDisplay
import org.breezyweather.common.source.HttpSource
import org.breezyweather.domain.source.resourceName
import org.breezyweather.ui.common.composables.AlertDialogLink
import org.breezyweather.ui.common.composables.AlertDialogNoPadding
import org.breezyweather.ui.main.MainActivity
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import org.breezyweather.ui.theme.resource.providers.ResourceProvider
import org.breezyweather.ui.theme.weatherView.WeatherViewController

class FooterViewHolder(
    private val composeView: ComposeView,
    private val getVisibleCards: () -> List<CardDisplay>,
) : AbstractMainViewHolder(composeView) {

    @SuppressLint("SetTextI18n")
    @CallSuper
    override fun onBindView(
        context: Context,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        super.onBindView(context, location, provider, listAnimationEnabled, itemAnimationEnabled)

        val visibleCards = getVisibleCards()
        composeView.setContent {
            BreezyWeatherTheme(!ThemeManager.isLightTheme(context, location)) {
                ComposeView(location, visibleCards)
            }
        }
    }

    @Composable
    fun ComposeView(
        location: Location,
        visibleCards: List<CardDisplay>,
        modifier: Modifier = Modifier,
    ) {
        val delegate = remember { ThemeManager.getInstance(context).weatherThemeDelegate }
        val dialogOpenState = remember { mutableStateOf(false) }
        val dialogLinkOpenState = remember { mutableStateOf(false) }
        val linkToOpen = rememberSaveable { mutableStateOf("") }
        val forecastSource = remember(location) {
            (context as MainActivity).sourceManager.getWeatherSource(location.forecastSource)
        }
        val footerColor = Color(
            delegate.getOnBackgroundColor(
                context,
                WeatherViewController.getWeatherKind(location),
                WeatherViewController.isDaylight(location)
            )
        ).copy(alpha = 0.8f)
        val footerLinkStyles = TextLinkStyles(
            style = SpanStyle(color = footerColor, textDecoration = TextDecoration.None)
        )
        val moreClickableLinkAnnotation = LinkAnnotation.Clickable(
            tag = stringResource(R.string.data_sources),
            styles = footerLinkStyles,
            linkInteractionListener = { dialogOpenState.value = true }
        )

        fun linkedAttribution(
            attribution: String,
            links: Map<String, String>,
            styles: TextLinkStyles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline)),
        ) = buildAnnotatedString {
            attribution.splitKeeping(*links.keys.toTypedArray()).forEach { part ->
                val url = links[part]
                if (url == null) {
                    append(part)
                } else {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = part,
                            styles = styles,
                            linkInteractionListener = {
                                linkToOpen.value = url
                                dialogLinkOpenState.value = true
                            }
                        )
                    ) { append(part) }
                }
            }
        }

        Row(
            modifier = modifier
                .padding(dimensionResource(R.dimen.normal_margin).div(2))
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = buildAnnotatedString {
                    forecastSource?.supportedFeatures?.getOrElse(SourceFeature.FORECAST) { null }?.let {
                        val attributionLinks = (forecastSource as? HttpSource)?.attributionLinks.orEmpty()
                        append(linkedAttribution(it, attributionLinks, footerLinkStyles))
                        append(stringResource(R.string.dot_separator))
                        withLink(moreClickableLinkAnnotation) { append(stringResource(R.string.action_more)) }
                    } ?: withLink(moreClickableLinkAnnotation) { append(stringResource(R.string.data_sources)) }
                },
                color = footerColor,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )
        }

        if (dialogOpenState.value) {
            val sources = mapOf(
                SourceFeature.CURRENT to location.currentSource,
                SourceFeature.FORECAST to location.forecastSource,
                SourceFeature.MINUTELY to location.minutelySource,
                SourceFeature.AIR_QUALITY to location.airQualitySource,
                SourceFeature.POLLEN to location.pollenSource,
                SourceFeature.ALERT to location.alertSource,
                SourceFeature.NORMALS to location.normalsSource,
                SourceFeature.REVERSE_GEOCODING to location.reverseGeocodingSource
            ).filter { !it.value.isNullOrEmpty() }.mapNotNull {
                (context as MainActivity).sourceManager.getFeatureSource(it.value!!)?.let { source ->
                    if (source.supportedFeatures.containsKey(it.key)) {
                        it.key to source
                    } else {
                        null
                    }
                }
            }.toMap()

            val currentSource = sources[SourceFeature.CURRENT]
            val forecastSource = sources[SourceFeature.FORECAST]
            val forecastIsFallback = currentSource != null && forecastSource != null &&
                currentSource.id != forecastSource.id
            val uvUnavailable = CardDisplay.CARD_UV in visibleCards && location.weather?.current?.uV?.index == null
            val uvTile = stringResource(R.string.uv_index)
                .takeIf { CardDisplay.CARD_UV in visibleCards && !uvUnavailable }
            val hourlyCurrentTiles = buildList {
                if (location.weather != null || currentSource != null) {
                    add(stringResource(R.string.current_weather))
                }
                visibleCards.forEach { card ->
                    when (card) {
                        CardDisplay.CARD_WIND, CardDisplay.CARD_HUMIDITY, CardDisplay.CARD_VISIBILITY,
                        CardDisplay.CARD_PRESSURE,
                        -> add(card.getName(context))
                        else -> Unit
                    }
                }
            }
            val currentTiles = hourlyCurrentTiles + listOfNotNull(uvTile)
            val forecastTiles = buildList {
                add(stringResource(R.string.data_sources_daily_and_hourly_forecast))
                if (currentSource == null) addAll(currentTiles)
                if (forecastIsFallback) {
                    if (hourlyCurrentTiles.isNotEmpty()) {
                        val separator = stringResource(org.breezyweather.unit.R.string.locale_separator)
                        add(
                            stringResource(
                                R.string.parenthesis,
                                stringResource(R.string.hourly_forecast),
                                hourlyCurrentTiles.joinToString(separator)
                            )
                        )
                    }
                    if (uvTile != null) {
                        add(stringResource(R.string.parenthesis, stringResource(R.string.daily_forecast), uvTile))
                    }
                }
                if (CardDisplay.CARD_AIR_QUALITY in visibleCards && SourceFeature.AIR_QUALITY !in sources) {
                    add(stringResource(R.string.air_quality))
                }
                if (CardDisplay.CARD_POLLEN in visibleCards && SourceFeature.POLLEN !in sources) {
                    add(stringResource(R.string.pollen))
                }
            }

            AlertDialogNoPadding(
                onDismissRequest = {
                    dialogOpenState.value = false
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dialogOpenState.value = false
                        }
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.data_sources),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                text = {
                    LazyColumn {
                        sources.entries.groupBy { it.value.id }.forEach { (id, entries) ->
                            item(key = "source:$id") {
                                val source = entries.first().value
                                val features = entries.map { it.key }
                                val uses = buildList {
                                    features.forEach { feature ->
                                        when (feature) {
                                            SourceFeature.CURRENT -> addAll(currentTiles)
                                            SourceFeature.FORECAST -> addAll(forecastTiles)
                                            SourceFeature.MINUTELY -> add(stringResource(R.string.precipitation))
                                            else -> add(stringResource(feature.resourceName))
                                        }
                                    }
                                }.distinct()
                                DataSourceSection(
                                    name = source.name,
                                    uses = uses,
                                    credits = features.map { source.supportedFeatures.getValue(it) }.distinct().map {
                                        linkedAttribution(it, (source as? HttpSource)?.attributionLinks.orEmpty())
                                    },
                                    icon = source.getAttributionIcon()
                                )
                            }
                        }
                        if (CardDisplay.CARD_RADAR in visibleCards) {
                            item(key = "radar") {
                                val credit = stringResource(R.string.radar_data_attribution)
                                DataSourceSection(
                                    name = "LibreWXR",
                                    uses = listOf(stringResource(R.string.map_radar)),
                                    credits = listOf(
                                        linkedAttribution(credit, mapOf(credit to "https://librewxr.net/#licensing"))
                                    )
                                )
                            }
                            item(key = "radar-basemap") {
                                val attributionLinks = mapOf(
                                    "OpenFreeMap" to "https://openfreemap.org/",
                                    "© OpenMapTiles" to "https://openmaptiles.org/",
                                    "© OpenStreetMap" to "https://www.openstreetmap.org/copyright"
                                )
                                DataSourceSection(
                                    name = "OpenFreeMap",
                                    uses = listOf(stringResource(R.string.data_sources_radar_basemap)),
                                    credits = listOf(
                                        linkedAttribution(
                                            attributionLinks.keys.joinToString(stringResource(R.string.dot_separator)),
                                            attributionLinks
                                        )
                                    )
                                )
                            }
                        }
                        val deviceTiles = visibleCards.filter {
                            it == CardDisplay.CARD_CLOCK || it == CardDisplay.CARD_SUN || it == CardDisplay.CARD_MOON
                        }
                        if (deviceTiles.isNotEmpty()) {
                            item(key = "device") {
                                DataSourceSection(
                                    name = stringResource(R.string.data_sources_on_device),
                                    uses = deviceTiles.map { it.getName(context) }
                                )
                            }
                        }
                        if (forecastSource == null ||
                            (SourceFeature.MINUTELY !in sources && CardDisplay.CARD_NOWCAST in visibleCards)
                        ) {
                            item(key = "no-provider") {
                                DataSourceSection(
                                    name = stringResource(R.string.settings_weather_source_no_provider),
                                    uses = buildList {
                                        if (forecastSource == null) addAll(forecastTiles)
                                        if (SourceFeature.MINUTELY !in sources && CardDisplay.CARD_NOWCAST in visibleCards) {
                                            add(stringResource(R.string.precipitation))
                                        }
                                    }
                                )
                            }
                        }
                        if (uvUnavailable) {
                            item(key = "unavailable") {
                                DataSourceSection(
                                    name = stringResource(R.string.uv_index_unavailable),
                                    uses = listOf(stringResource(R.string.uv_index))
                                )
                            }
                        }
                    }
                }
            )
        }

        if (dialogLinkOpenState.value) {
            AlertDialogLink(
                onClose = { dialogLinkOpenState.value = false },
                linkToOpen = linkToOpen.value
            )
        }
    }

    override fun getEnterAnimator(pendingAnimatorList: List<Animator>): Animator {
        return ObjectAnimator.ofFloat(itemView, "alpha", 0f, 1f).apply {
            duration = 450
            interpolator = FastOutSlowInInterpolator()
            startDelay = pendingAnimatorList.size * 150L
        }
    }
}

@Composable
private fun DataSourceSection(
    name: String,
    uses: List<String>,
    credits: List<AnnotatedString> = emptyList(),
    @DrawableRes icon: Int? = null,
) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = icon?.let {
            {
                Icon(
                    painterResource(it),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(dimensionResource(R.dimen.material_icon_size))
                )
            }
        },
        supportingContent = {
            Column(
                modifier = Modifier.padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                uses.forEach { DataSourceUse(it) }
                credits.forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
    }
}

@Composable
private fun DataSourceUse(label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))) {
        Text("•", modifier = Modifier.clearAndSetSemantics {})
        Text(label)
    }
}
