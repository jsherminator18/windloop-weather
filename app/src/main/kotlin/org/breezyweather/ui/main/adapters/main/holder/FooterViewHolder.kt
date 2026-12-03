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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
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

            val currentFeatures = listOf(SourceFeature.CURRENT, SourceFeature.FORECAST)
            val minutelyFeatures = listOf(SourceFeature.MINUTELY)
            val airQualityFeatures = listOf(
                if (SourceFeature.AIR_QUALITY in sources) SourceFeature.AIR_QUALITY else SourceFeature.FORECAST
            )
            val pollenFeatures = listOf(
                if (SourceFeature.POLLEN in sources) SourceFeature.POLLEN else SourceFeature.FORECAST
            )

            @Composable
            fun AttributionRow(
                title: String,
                features: List<SourceFeature>,
                unavailableText: Int = R.string.settings_weather_source_no_provider,
                forecastPeriodLabel: Int? = null,
            ) {
                val providers = features.mapNotNull { feature ->
                    sources[feature]?.let { feature to it }
                }.distinctBy { (_, source) -> source.id }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(title) },
                    supportingContent = {
                        if (providers.isEmpty()) {
                            Text(stringResource(unavailableText))
                        } else {
                            Column {
                                providers.forEach { (feature, source) ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(
                                            dimensionResource(R.dimen.small_margin)
                                        )
                                    ) {
                                        source.getAttributionIcon()?.let { icon ->
                                            Icon(
                                                painterResource(icon),
                                                contentDescription = null,
                                                tint = Color.Unspecified,
                                                modifier = Modifier.size(
                                                    dimensionResource(R.dimen.material_icon_size)
                                                )
                                            )
                                        }
                                        val attribution = linkedAttribution(
                                            source.supportedFeatures.getValue(feature),
                                            (source as? HttpSource)?.attributionLinks.orEmpty()
                                        )
                                        val role = when {
                                            feature == SourceFeature.FORECAST && forecastPeriodLabel != null ->
                                                stringResource(
                                                    R.string.parenthesis,
                                                    stringResource(forecastPeriodLabel),
                                                    title
                                                )
                                            feature == SourceFeature.CURRENT && providers.size > 1 ->
                                                stringResource(R.string.current_weather)
                                            else -> null
                                        }
                                        val separator = stringResource(R.string.colon_separator)
                                        Text(
                                            text = buildAnnotatedString {
                                                if (role != null) {
                                                    append(role)
                                                    append(separator)
                                                }
                                                append(attribution)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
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
                        if (location.weather != null || SourceFeature.CURRENT in sources) {
                            item(key = "current") {
                                AttributionRow(
                                    stringResource(R.string.current_weather),
                                    currentFeatures,
                                    forecastPeriodLabel = R.string.hourly_forecast
                                )
                            }
                        }
                        item(key = "forecast") {
                            AttributionRow(
                                stringResource(R.string.data_sources_daily_and_hourly_forecast),
                                listOf(SourceFeature.FORECAST)
                            )
                        }
                        if (SourceFeature.MINUTELY in sources || CardDisplay.CARD_NOWCAST in visibleCards) {
                            item(key = "minutely") {
                                AttributionRow(stringResource(R.string.precipitation), minutelyFeatures)
                            }
                        }
                        visibleCards.forEach { card ->
                            val features = when (card) {
                                CardDisplay.CARD_WIND,
                                CardDisplay.CARD_HUMIDITY,
                                CardDisplay.CARD_UV,
                                CardDisplay.CARD_VISIBILITY,
                                CardDisplay.CARD_PRESSURE,
                                -> currentFeatures
                                CardDisplay.CARD_AIR_QUALITY -> airQualityFeatures
                                CardDisplay.CARD_POLLEN -> pollenFeatures
                                CardDisplay.CARD_DAILY_FORECAST,
                                CardDisplay.CARD_HOURLY_FORECAST,
                                CardDisplay.CARD_PRECIPITATION,
                                CardDisplay.CARD_NOWCAST,
                                CardDisplay.CARD_RADAR,
                                CardDisplay.CARD_CLOCK,
                                CardDisplay.CARD_SUN,
                                CardDisplay.CARD_MOON,
                                -> null
                            }
                            if (features != null) {
                                item(key = card.id) {
                                    if (card == CardDisplay.CARD_UV && location.weather?.current?.uV?.index == null) {
                                        AttributionRow(
                                            card.getName(context),
                                            emptyList(),
                                            R.string.uv_index_unavailable
                                        )
                                    } else {
                                        val forecastPeriodLabel = when {
                                            card == CardDisplay.CARD_UV -> R.string.daily_forecast
                                            features == currentFeatures -> R.string.hourly_forecast
                                            else -> null
                                        }
                                        AttributionRow(
                                            card.getName(context),
                                            features,
                                            forecastPeriodLabel = forecastPeriodLabel
                                        )
                                    }
                                }
                            }
                        }
                        sources.keys.filter { feature ->
                            when (feature) {
                                SourceFeature.AIR_QUALITY -> CardDisplay.CARD_AIR_QUALITY !in visibleCards
                                SourceFeature.POLLEN -> CardDisplay.CARD_POLLEN !in visibleCards
                                SourceFeature.ALERT, SourceFeature.NORMALS, SourceFeature.REVERSE_GEOCODING -> true
                                SourceFeature.CURRENT, SourceFeature.FORECAST, SourceFeature.MINUTELY -> false
                            }
                        }.forEach { feature ->
                            item(key = feature.name) {
                                AttributionRow(stringResource(feature.resourceName), listOf(feature))
                            }
                        }
                        if (CardDisplay.CARD_RADAR in visibleCards) {
                            item(key = "radar") {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            stringResource(R.string.map_radar),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    supportingContent = {
                                        val radarCredit = stringResource(R.string.radar_data_attribution)
                                        val attributionLinks = mapOf(
                                            radarCredit to "https://librewxr.net/#licensing",
                                            "OpenFreeMap" to "https://openfreemap.org/",
                                            "© OpenMapTiles" to "https://openmaptiles.org/",
                                            "© OpenStreetMap" to "https://www.openstreetmap.org/copyright"
                                        )
                                        Text(
                                            text = linkedAttribution(
                                                attributionLinks.keys.joinToString(
                                                    stringResource(R.string.dot_separator)
                                                ),
                                                attributionLinks
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        visibleCards.filter {
                            it == CardDisplay.CARD_CLOCK || it == CardDisplay.CARD_SUN || it == CardDisplay.CARD_MOON
                        }.forEach { card ->
                            item(key = card.id) {
                                AttributionRow(card.getName(context), emptyList(), R.string.data_sources_on_device)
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
