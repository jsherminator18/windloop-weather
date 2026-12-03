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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import org.breezyweather.common.options.appearance.DailyTrendDisplay
import org.breezyweather.common.options.appearance.HourlyTrendDisplay
import org.breezyweather.common.source.HttpSource
import org.breezyweather.domain.settings.SettingsManager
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

            val forecast = sources[SourceFeature.FORECAST]
            val current = sources[SourceFeature.CURRENT]
            val airQuality = sources[SourceFeature.AIR_QUALITY]
            val pollen = sources[SourceFeature.POLLEN]
            val hasRadar = CardDisplay.CARD_RADAR in visibleCards
            val settings = SettingsManager.getInstance(context)
            val dailyAirQuality = airQuality != null && CardDisplay.CARD_DAILY_FORECAST in visibleCards &&
                DailyTrendDisplay.TAG_AIR_QUALITY in settings.dailyTrendDisplayList
            val hourlyAirQuality = airQuality != null && CardDisplay.CARD_HOURLY_FORECAST in visibleCards &&
                HourlyTrendDisplay.TAG_AIR_QUALITY in settings.hourlyTrendDisplayList
            val forecastProviders = listOfNotNull(forecast, airQuality.takeIf { dailyAirQuality || hourlyAirQuality })
                .distinctBy { it.id }
            val forecastFeedsCurrent = forecast != null && forecast.id != current?.id
            val creditsByProvider = sources.entries.groupBy { it.value.id }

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
                        if (location.weather != null || current != null) {
                            item(key = "current") {
                                DataSourceSummaryRow(
                                    stringResource(R.string.current_weather),
                                    (current ?: forecast)?.name
                                )
                            }
                        }
                        item(key = "forecast") {
                            val details = buildList {
                                if (forecastProviders.size > 1 && forecast != null) {
                                    add(
                                        stringResource(R.string.data_sources_daily_and_hourly_forecast) to forecast.name
                                    )
                                }
                                if (dailyAirQuality && airQuality != null) {
                                    add(
                                        forecastSourceLabel(
                                            R.string.daily_forecast,
                                            stringResource(R.string.air_quality)
                                        )
                                            to airQuality.name
                                    )
                                }
                                if (hourlyAirQuality && airQuality != null) {
                                    add(
                                        forecastSourceLabel(
                                            R.string.hourly_forecast,
                                            stringResource(R.string.air_quality)
                                        )
                                            to airQuality.name
                                    )
                                }
                                if (forecastFeedsCurrent && forecast != null) {
                                    visibleCards.distinct().forEach { card ->
                                        when (card) {
                                            CardDisplay.CARD_WIND, CardDisplay.CARD_HUMIDITY,
                                            CardDisplay.CARD_VISIBILITY, CardDisplay.CARD_PRESSURE,
                                            -> add(
                                                forecastSourceLabel(R.string.hourly_forecast, card.getName(context))
                                                    to forecast.name
                                            )
                                            CardDisplay.CARD_UV ->
                                                add(
                                                    forecastSourceLabel(
                                                        R.string.daily_forecast,
                                                        card.getName(context)
                                                    ) to
                                                        if (location.weather?.current?.uV?.index == null) {
                                                            stringResource(R.string.uv_index_unavailable)
                                                        } else {
                                                            forecast.name
                                                        }
                                                )
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                            DataSourceSummaryRow(
                                stringResource(R.string.data_sources_daily_and_hourly_forecast),
                                forecastProviders.joinToString(
                                    stringResource(org.breezyweather.unit.R.string.locale_separator)
                                ) { it.name }.ifEmpty { null },
                                details,
                                note = if (forecastFeedsCurrent && current != null) {
                                    stringResource(R.string.data_sources_forecast_current_note)
                                } else {
                                    null
                                }
                            )
                        }
                        if (hasRadar) {
                            item(key = "radar") {
                                DataSourceSummaryRow(stringResource(R.string.map_radar), "LibreWXR")
                            }
                        }
                        if (SourceFeature.MINUTELY in sources || CardDisplay.CARD_NOWCAST in visibleCards) {
                            item(key = "minutely") {
                                DataSourceSummaryRow(
                                    stringResource(R.string.precipitation),
                                    sources[SourceFeature.MINUTELY]?.name
                                )
                            }
                        }
                        if (airQuality != null || CardDisplay.CARD_AIR_QUALITY in visibleCards) {
                            item(key = "air-quality") {
                                DataSourceSummaryRow(
                                    stringResource(R.string.air_quality),
                                    (airQuality ?: forecast)?.name
                                )
                            }
                        }
                        if (pollen != null || CardDisplay.CARD_POLLEN in visibleCards) {
                            item(key = "pollen") {
                                DataSourceSummaryRow(stringResource(R.string.pollen), (pollen ?: forecast)?.name)
                            }
                        }
                        listOf(SourceFeature.ALERT, SourceFeature.NORMALS, SourceFeature.REVERSE_GEOCODING)
                            .forEach { feature ->
                                val source = sources[feature] ?: return@forEach
                                item(key = feature.id) {
                                    DataSourceSummaryRow(stringResource(feature.resourceName), source.name)
                                }
                            }
                        val deviceCards = visibleCards.filter {
                            it == CardDisplay.CARD_CLOCK || it == CardDisplay.CARD_SUN || it == CardDisplay.CARD_MOON
                        }
                        if (deviceCards.isNotEmpty()) {
                            item(key = "device") {
                                DataSourceSummaryRow(
                                    deviceCards.joinToString(stringResource(R.string.dot_separator)) {
                                        it.getName(context)
                                    },
                                    stringResource(R.string.data_sources_on_device)
                                )
                            }
                        }
                        if (creditsByProvider.isNotEmpty() || hasRadar) {
                            item(key = "credits") {
                                HorizontalDivider(Modifier.padding(vertical = dimensionResource(R.dimen.small_margin)))
                                Text(
                                    text = stringResource(R.string.data_sources_credits),
                                    modifier = Modifier
                                        .padding(horizontal = dimensionResource(R.dimen.normal_margin))
                                        .semantics { heading() },
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                        creditsByProvider.forEach { (providerId, features) ->
                            item(key = "credits:$providerId") {
                                val provider = features.first().value
                                val links = (provider as? HttpSource)?.attributionLinks.orEmpty()
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    leadingContent = provider.getAttributionIcon()?.let { icon ->
                                        {
                                            Icon(
                                                painterResource(icon),
                                                contentDescription = null,
                                                tint = Color.Unspecified,
                                                modifier = Modifier.size(dimensionResource(R.dimen.material_icon_size))
                                            )
                                        }
                                    },
                                    headlineContent = {
                                        Column {
                                            features.map { provider.supportedFeatures.getValue(it.key) }.distinct()
                                                .forEach { Text(linkedAttribution(it, links)) }
                                        }
                                    }
                                )
                            }
                        }
                        if (hasRadar) {
                            item(key = "credits:radar") {
                                val radarCredit = stringResource(R.string.radar_data_attribution)
                                val links = mapOf(
                                    radarCredit to "https://librewxr.net/#licensing",
                                    "OpenFreeMap" to "https://openfreemap.org/",
                                    "© OpenMapTiles" to "https://openmaptiles.org/",
                                    "© OpenStreetMap" to "https://www.openstreetmap.org/copyright"
                                )
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    headlineContent = {
                                        Text(
                                            linkedAttribution(
                                                links.keys.joinToString(stringResource(R.string.dot_separator)),
                                                links
                                            )
                                        )
                                    }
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
private fun forecastSourceLabel(period: Int, detail: String): String =
    stringResource(R.string.parenthesis, stringResource(period), detail)

@Composable
private fun DataSourceSummaryRow(
    title: String,
    provider: String?,
    details: List<Pair<String, String>> = emptyList(),
    note: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val toggleModifier = if (details.isEmpty()) {
        Modifier
    } else {
        val state = stringResource(if (expanded) R.string.label_expanded else R.string.label_collapsed)
        Modifier
            .clickable(role = Role.Button) { expanded = !expanded }
            .semantics { stateDescription = state }
    }
    ListItem(
        modifier = toggleModifier,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(title) },
        supportingContent = { Text(provider ?: stringResource(R.string.settings_weather_source_no_provider)) },
        trailingContent = if (details.isNotEmpty()) {
            {
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null
                )
            }
        } else {
            null
        }
    )
    if (expanded && details.isNotEmpty()) {
        Column(
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.normal_margin),
                end = dimensionResource(R.dimen.normal_margin),
                bottom = dimensionResource(R.dimen.normal_margin)
            ),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))
        ) {
            val separator = stringResource(R.string.dot_separator)
            details.forEach { (label, detailProvider) ->
                Text(
                    text = label + separator + detailProvider,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
