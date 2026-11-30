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

package org.breezyweather.ui.settings.compose

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import breezyweather.domain.location.model.Location
import breezyweather.domain.source.SourceContinent
import breezyweather.domain.source.SourceFeature
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.breezyweather.BreezyWeather
import org.breezyweather.BuildConfig
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.getCountryName
import org.breezyweather.common.extensions.plus
import org.breezyweather.common.preference.EditTextPreference
import org.breezyweather.common.preference.ListPreference
import org.breezyweather.common.source.ConfigurableSource
import org.breezyweather.common.source.FeatureSource
import org.breezyweather.common.source.FeatureSource.Companion.PRIORITY_NONE
import org.breezyweather.common.source.HttpSource
import org.breezyweather.common.source.LocationSource
import org.breezyweather.common.source.getName
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.source.SelectableSource
import org.breezyweather.domain.source.resourceName
import org.breezyweather.sources.SourceManager
import org.breezyweather.ui.common.composables.AlertDialogLink
import org.breezyweather.ui.common.widgets.Material3ExpressiveCardListItem
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.generateCollapsedScrollBehavior
import org.breezyweather.ui.common.widgets.insets.FitStatusBarTopAppBar
import org.breezyweather.ui.settings.preference.bottomInsetItem
import org.breezyweather.ui.settings.preference.clickablePreferenceItem
import org.breezyweather.ui.settings.preference.composables.EditTextPreferenceViewWithCard
import org.breezyweather.ui.settings.preference.composables.ListPreferenceView
import org.breezyweather.ui.settings.preference.composables.ListPreferenceWithGroupsView
import org.breezyweather.ui.settings.preference.composables.PreferenceScreen
import org.breezyweather.ui.settings.preference.composables.SectionFooter
import org.breezyweather.ui.settings.preference.composables.SectionHeader
import org.breezyweather.ui.settings.preference.editTextPreferenceItem
import org.breezyweather.ui.settings.preference.largeSeparatorItem
import org.breezyweather.ui.settings.preference.listPreferenceItem
import org.breezyweather.ui.settings.preference.smallSeparatorItem
import java.text.Collator

private const val USE_GLOBAL_SOURCE = ":global"

private val weatherFeatures = listOf(
    SourceFeature.FORECAST,
    SourceFeature.CURRENT,
    SourceFeature.AIR_QUALITY,
    SourceFeature.POLLEN,
    SourceFeature.MINUTELY,
    SourceFeature.ALERT,
    SourceFeature.NORMALS,
    SourceFeature.REVERSE_GEOCODING
)

@Composable
fun WeatherSourcesSettingsScreen(
    context: Context,
    onNavigateBack: () -> Unit,
    sourceManager: SourceManager,
    configurableSources: ImmutableList<ConfigurableSource>,
    recommendationLocation: Location?,
    editOverrides: Boolean,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = generateCollapsedScrollBehavior()
    val settings = SettingsManager.getInstance(context)
    val overrideLocation = recommendationLocation.takeIf { editOverrides }
    val overrideLocationId = overrideLocation?.formattedId
    var globalForecast by remember { mutableStateOf(settings.getWeatherSource(SourceFeature.FORECAST)) }
    var forecastOverride by remember(overrideLocationId) {
        mutableStateOf(overrideLocationId?.let { settings.getWeatherSourceOverride(it, SourceFeature.FORECAST) })
    }
    val features = if (editOverrides && overrideLocation == null) emptyList() else weatherFeatures

    Material3Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            FitStatusBarTopAppBar(
                title = if (overrideLocation != null) {
                    stringResource(
                        R.string.settings_weather_sources_for_location,
                        overrideLocation.getPlace(context, true)
                    )
                } else {
                    stringResource(R.string.settings_weather_sources)
                },
                onBackPressed = onNavigateBack,
                actions = { AboutActivityIconButton(context) },
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddings ->
        PreferenceScreen(
            paddingValues = paddings.plus(PaddingValues(horizontal = dimensionResource(R.dimen.normal_margin)))
        ) {
            if (!editOverrides && BuildConfig.FLAVOR == "freenet") {
                clickablePreferenceItem(R.string.settings_weather_source_freenet_disclaimer) { id ->
                    val dialogLinkOpenState = remember { mutableStateOf(false) }

                    Material3ExpressiveCardListItem(
                        surface = MaterialTheme.colorScheme.secondaryContainer,
                        onSurface = MaterialTheme.colorScheme.onSecondaryContainer,
                        isFirst = true,
                        isLast = true,
                        modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.small_margin))
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                top = dimensionResource(R.dimen.normal_margin),
                                start = dimensionResource(R.dimen.normal_margin),
                                end = dimensionResource(R.dimen.normal_margin)
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.settings_weather_source_freenet_disclaimer),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (BuildConfig.INSTALL_INSTRUCTIONS_LINK.startsWith("https://") &&
                                (
                                    !BuildConfig.INSTALL_INSTRUCTIONS_LINK.contains("breezy", ignoreCase = true) ||
                                        BreezyWeather.instance.isSignedByBreezy ||
                                        BreezyWeather.instance.debugMode
                                    )
                            ) {
                                TextButton(
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                    onClick = {
                                        dialogLinkOpenState.value = true
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_learn_more)
                                    )
                                }
                            }
                        }
                    }
                    if (dialogLinkOpenState.value) {
                        AlertDialogLink(
                            onClose = { dialogLinkOpenState.value = false },
                            linkToOpen = BuildConfig.INSTALL_INSTRUCTIONS_LINK
                        )
                    }
                }
                largeSeparatorItem()
            }

            features.forEachIndexed { index, feature ->
                listPreferenceItem(feature.resourceName) { id ->
                    val globalSource = settings.getWeatherSource(feature)
                    var selectedSource by remember(overrideLocationId, feature) {
                        mutableStateOf(
                            if (overrideLocationId == null) {
                                globalSource
                            } else {
                                settings.getWeatherSourceOverride(overrideLocationId, feature) ?: USE_GLOBAL_SOURCE
                            }
                        )
                    }
                    val groups = weatherSourceGroups(
                        context,
                        sourceManager,
                        feature,
                        recommendationLocation,
                        selectedSource,
                        globalForecast,
                        forecastOverride,
                        globalSource.takeIf { editOverrides }
                    )
                    Material3ExpressiveCardListItem(
                        isFirst = index == 0,
                        isLast = index == features.lastIndex
                    ) {
                        ListPreferenceWithGroupsView(
                            title = stringResource(id),
                            selectedKey = selectedSource,
                            values = groups,
                            dividerBeforeKey = "",
                            summary = { _, key ->
                                groups.values.firstNotNullOfOrNull { group ->
                                    group.firstOrNull { it.id == key }?.displayName
                                }
                            },
                            card = true,
                            withState = false
                        ) { sourceId ->
                            selectedSource = sourceId
                            if (overrideLocationId == null) {
                                settings.setWeatherSource(feature, sourceId)
                                if (feature == SourceFeature.FORECAST) globalForecast = sourceId
                            } else {
                                val override = sourceId.takeUnless { it == USE_GLOBAL_SOURCE }
                                settings.setWeatherSourceOverride(overrideLocationId, feature, override)
                                if (feature == SourceFeature.FORECAST) forecastOverride = override
                            }
                        }
                    }
                }
            }
            item(key = "weather_source_preferences_explanation") {
                Text(
                    text = stringResource(
                        when {
                            !editOverrides -> R.string.settings_weather_sources_preferences_explanation
                            overrideLocation == null -> R.string.settings_weather_sources_location_unavailable
                            else -> R.string.settings_weather_sources_override_explanation
                        }
                    ),
                    modifier = Modifier.padding(dimensionResource(R.dimen.normal_margin)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            configurableSources
                .filter {
                    // Exclude location sources configured in their own screen
                    it !is LocationSource && it.getPreferences(context).isNotEmpty()
                }
                .sortedWith { ws1, ws2 ->
                    // Sort by name because there are now a lot of sources
                    Collator.getInstance(context.currentLocale).compare(ws1.name, ws2.name)
                }
                .forEach { preferenceSource ->
                    largeSeparatorItem()
                    item(key = "header_${preferenceSource.id}") {
                        SectionHeader(title = preferenceSource.getName(context))
                    }
                    preferenceSource.getPreferences(context).forEachIndexed { index, preference ->
                        when (preference) {
                            is ListPreference -> {
                                listPreferenceItem(preference.titleId) { id ->
                                    ListPreferenceView(
                                        titleId = id,
                                        selectedKey = preference.selectedKey,
                                        valueArrayId = preference.valueArrayId,
                                        nameArrayId = preference.nameArrayId,
                                        card = true,
                                        isFirst = index == 0,
                                        isLast = index == preferenceSource.getPreferences(context).lastIndex,
                                        onValueChanged = preference.onValueChanged
                                    )
                                }
                            }

                            is EditTextPreference -> {
                                editTextPreferenceItem(preference.titleId) { id ->
                                    EditTextPreferenceViewWithCard(
                                        titleId = id,
                                        summary = preference.summary,
                                        content = preference.content,
                                        placeholder = preference.placeholder,
                                        regex = preference.regex,
                                        regexError = preference.regexError,
                                        keyboardType = preference.keyboardType,
                                        isFirst = index == 0,
                                        isLast = index == preferenceSource.getPreferences(context).lastIndex,
                                        onValueChanged = preference.onValueChanged
                                    )
                                }
                            }
                        }
                        if (index != preferenceSource.getPreferences(context).lastIndex) {
                            smallSeparatorItem()
                        }
                    }
                    item(key = "footer_${preferenceSource.id}") {
                        SectionFooter()
                    }
                }

            bottomInsetItem()
        }
    }
}

private fun weatherSourceGroups(
    context: Context,
    sourceManager: SourceManager,
    feature: SourceFeature,
    recommendationLocation: Location?,
    selectedSource: String,
    globalForecast: String,
    forecastOverride: String?,
    globalDefault: String?,
) = buildMap<String?, ImmutableList<SelectableSource>> {
    val collator = Collator.getInstance(context.currentLocale)
    val sources = sourceManager.getSupportedFeatureSources(feature)
        .sortedWith(
            compareBy<FeatureSource> { !sourceManager.isWeatherSourceConfigured(it) }
                .thenComparator { first, second -> collator.compare(first.name, second.name) }
        )
    val location = recommendationLocation?.takeIf { it.isUsable }
    val compatible = if (location != null) {
        sources.filter {
            sourceManager.isWeatherSourceConfigured(it) && it.isFeatureSupportedForLocation(location, feature)
        }
    } else {
        emptyList()
    }
    val forecast = if (location != null && feature == SourceFeature.CURRENT) {
        sourceManager.resolvePreferredWeatherSource(location, SourceFeature.FORECAST, globalForecast, forecastOverride)
    } else {
        null
    }
    val automatic = location?.let { sourceManager.resolveWeatherSource(it, feature, "auto", forecast) }
    val recommended = if (location != null) {
        compatible
            .filter { it.id == automatic || it.getFeaturePriorityForLocation(location, feature) > PRIORITY_NONE }
            .sortedWith(
                compareByDescending<FeatureSource> { it.id == automatic }
                    .thenByDescending { it.getFeaturePriorityForLocation(location, feature) }
            )
    } else {
        emptyList()
    }
    val country = location?.takeIf { it.hasValidCountryCode }?.countryCode?.let(context.currentLocale::getCountryName)
    val nationalAndRegional = if (country != null) {
        (compatible - recommended.toSet()).filter {
            it is HttpSource && it.continent != SourceContinent.WORLDWIDE
        }
    } else {
        emptyList()
    }

    fun selectable(source: FeatureSource) = SelectableSource(
        source.id,
        source.getName(context, feature, location.takeIf { globalDefault != null }),
        sourceManager.isWeatherSourceConfigured(source),
        null
    )

    val automaticLabel = context.getString(R.string.settings_automatic)
    val automaticDetail = if (automatic != null) {
        compatible.firstOrNull { it.id == automatic }?.getName(context)
            ?: context.getString(R.string.settings_weather_source_no_provider)
    } else {
        null
    }
    val automaticDisplayName = automaticDetail?.let {
        automaticLabel + context.getString(R.string.dot_separator) + it
    } ?: automaticLabel
    put(
        context.getString(R.string.weather_source_recommended),
        buildList {
            if (globalDefault != null) {
                val label = context.getString(R.string.settings_weather_source_use_global)
                val effective = location?.let {
                    sourceManager.resolveWeatherSource(it, feature, globalDefault, forecast)
                }
                val detail = if (globalDefault.isEmpty()) {
                    context.getString(R.string.settings_weather_source_none)
                } else if (effective == "") {
                    context.getString(R.string.settings_weather_source_no_provider)
                } else {
                    compatible.firstOrNull { it.id == effective }?.getName(context)
                }
                val displayName = detail?.let { label + context.getString(R.string.dot_separator) + it } ?: label
                add(SelectableSource(USE_GLOBAL_SOURCE, displayName, true, null))
            }
            add(SelectableSource("auto", automaticDisplayName, true, null))
            addAll(recommended.map(::selectable))
        }.toImmutableList()
    )
    put(
        null,
        buildList {
            add(SelectableSource("", context.getString(R.string.settings_weather_source_none), true, null))
            if (selectedSource.isNotEmpty() &&
                selectedSource != "auto" && selectedSource != USE_GLOBAL_SOURCE &&
                sources.none { it.id == selectedSource }
            ) {
                add(
                    SelectableSource(
                        selectedSource,
                        context.getString(R.string.settings_weather_source_unavailable, selectedSource),
                        false,
                        null
                    )
                )
            }
        }.toImmutableList()
    )
    if (country != null && nationalAndRegional.isNotEmpty()) {
        put(
            context.getString(R.string.settings_weather_sources_in_country, country),
            nationalAndRegional.map(::selectable).toImmutableList()
        )
    }

    val byRegion = (sources - recommended.toSet() - nationalAndRegional.toSet()).groupBy {
        (it as? HttpSource)?.continent ?: SourceContinent.WORLDWIDE
    }
    val regions = byRegion.keys.sortedWith(
        compareBy<SourceContinent> { it != SourceContinent.WORLDWIDE }
            .thenComparator { first, second ->
                collator.compare(context.getString(first.resourceName), context.getString(second.resourceName))
            }
    )
    regions.forEach { region ->
        put(context.getString(region.resourceName), byRegion.getValue(region).map(::selectable).toImmutableList())
    }
}.toImmutableMap()
