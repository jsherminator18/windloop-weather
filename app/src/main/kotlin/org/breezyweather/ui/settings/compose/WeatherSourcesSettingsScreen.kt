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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import breezyweather.domain.location.model.Location
import breezyweather.domain.source.SourceContinent
import breezyweather.domain.source.SourceFeature
import kotlinx.collections.immutable.ImmutableList
import org.breezyweather.BreezyWeather
import org.breezyweather.BuildConfig
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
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
import org.breezyweather.domain.source.resourceName
import org.breezyweather.sources.SourceManager
import org.breezyweather.sources.openmeteo.OpenMeteoService
import org.breezyweather.sources.openmeteo.OpenMeteoWeatherModel
import org.breezyweather.ui.common.composables.AlertDialogLink
import org.breezyweather.ui.common.composables.AlertDialogNoPadding
import org.breezyweather.ui.common.widgets.Material3ExpressiveCardListItem
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.generateCollapsedScrollBehavior
import org.breezyweather.ui.common.widgets.insets.FitStatusBarTopAppBar
import org.breezyweather.ui.settings.preference.bottomInsetItem
import org.breezyweather.ui.settings.preference.clickablePreferenceItem
import org.breezyweather.ui.settings.preference.composables.EditTextPreferenceViewWithCard
import org.breezyweather.ui.settings.preference.composables.ListPreferenceView
import org.breezyweather.ui.settings.preference.composables.PreferenceScreen
import org.breezyweather.ui.settings.preference.composables.PreferenceView
import org.breezyweather.ui.settings.preference.composables.RadioButton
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
    val features = if (editOverrides && overrideLocation == null) emptyList() else weatherFeatures
    val selectedSources = remember(overrideLocationId, editOverrides) {
        mutableStateMapOf<SourceFeature, String>().apply {
            weatherFeatures.forEach { feature ->
                this[feature] = if (overrideLocationId == null) {
                    settings.getWeatherSource(feature)
                } else {
                    settings.getWeatherSourceOverride(overrideLocationId, feature) ?: USE_GLOBAL_SOURCE
                }
            }
        }
    }
    val globalForecast = if (editOverrides) {
        settings.getWeatherSource(SourceFeature.FORECAST)
    } else {
        selectedSources.getValue(SourceFeature.FORECAST)
    }
    val forecastOverride = selectedSources[SourceFeature.FORECAST]?.takeIf { editOverrides && it != USE_GLOBAL_SOURCE }
    val openMeteo = sourceManager.getWeatherSource(OpenMeteoService.ID) as? OpenMeteoService
    val usesOpenMeteo = overrideLocation?.let { location ->
        val forecast = sourceManager.resolvePreferredWeatherSource(
            location,
            SourceFeature.FORECAST,
            globalForecast,
            forecastOverride
        )
        forecast == OpenMeteoService.ID ||
            listOf(SourceFeature.CURRENT, SourceFeature.MINUTELY).any { feature ->
                sourceManager.resolvePreferredWeatherSource(
                    location,
                    feature,
                    settings.getWeatherSource(feature),
                    selectedSources[feature]?.takeUnless { it == USE_GLOBAL_SOURCE },
                    forecastSourceId = forecast.takeIf { feature == SourceFeature.CURRENT }
                ) == OpenMeteoService.ID
            }
    } ?: false

    Material3Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            FitStatusBarTopAppBar(
                title = when {
                    overrideLocation == null -> stringResource(R.string.settings_weather_sources)
                    overrideLocation.isCurrentPosition -> stringResource(
                        R.string.settings_weather_sources_for_current_location
                    )
                    else -> stringResource(
                        R.string.settings_weather_sources_for_location,
                        overrideLocation.getPlace(context)
                    )
                },
                onBackPressed = onNavigateBack,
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
                    val selectedSource = selectedSources.getValue(feature)
                    val choices = weatherSourceChoices(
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
                        WeatherSourcePreference(
                            title = stringResource(id),
                            selectedKey = selectedSource,
                            choices = choices
                        ) { sourceId ->
                            selectedSources[feature] = sourceId
                            if (overrideLocationId == null) {
                                settings.setWeatherSource(feature, sourceId)
                            } else {
                                val override = sourceId.takeUnless { it == USE_GLOBAL_SOURCE }
                                settings.setWeatherSourceOverride(overrideLocationId, feature, override)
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

            if (openMeteo != null && (!editOverrides || usesOpenMeteo)) {
                item(key = "open_meteo_model") {
                    Material3ExpressiveCardListItem(isFirst = true, isLast = true) {
                        OpenMeteoModelPreference(context, openMeteo, settings, overrideLocation)
                    }
                }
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

private data class WeatherSourceChoice(val id: String, val title: String, val detail: String? = null)

private data class WeatherSourceChoices(
    val modes: List<WeatherSourceChoice>,
    val providers: Map<String, List<WeatherSourceChoice>>,
    val unavailable: List<WeatherSourceChoice>,
)

@Composable
private fun OpenMeteoModelPreference(
    context: Context,
    openMeteo: OpenMeteoService,
    settings: SettingsManager,
    location: Location?,
) {
    var defaultModel by remember { mutableStateOf(openMeteo.defaultWeatherModel(settings)) }
    var overrides by remember(location) {
        mutableStateOf(location?.let { openMeteo.weatherModelOverride(settings, it) }.orEmpty())
    }
    val defaultLabel = stringResource(
        R.string.settings_weather_source_open_meteo_use_default_model,
        defaultModel.getName(context)
    )
    val modelChoices = buildList {
        if (location != null) add(WeatherSourceChoice(USE_GLOBAL_SOURCE, defaultLabel))
        OpenMeteoWeatherModel.entries.forEach { model ->
            add(WeatherSourceChoice(model.id, model.getName(context), model.getDescription(context)))
        }
    }
    WeatherSourcePreference(
        title = stringResource(R.string.settings_weather_source_open_meteo_model),
        selectedKey = if (location == null) {
            defaultModel.id
        } else if (overrides.isEmpty()) {
            USE_GLOBAL_SOURCE
        } else {
            overrides.singleOrNull()?.id.orEmpty()
        },
        choices = WeatherSourceChoices(modelChoices, emptyMap(), emptyList()),
        summary = if (location == null) {
            defaultModel.getName(context)
        } else if (overrides.isEmpty()) {
            defaultLabel
        } else {
            overrides.joinToString(stringResource(R.string.dot_separator)) { it.getName(context) }
        }
    ) { id ->
        val model = OpenMeteoWeatherModel.getInstance(id)
        if (location == null) {
            if (model != null) {
                settings.openMeteoDefaultModelId = model.id
                defaultModel = model
            }
        } else if (overrides != listOfNotNull(model)) {
            settings.setOpenMeteoModelOverride(location.formattedId, model?.id)
            overrides = listOfNotNull(model)
        }
    }
}

@Composable
private fun WeatherSourcePreference(
    title: String,
    selectedKey: String,
    choices: WeatherSourceChoices,
    summary: String? = null,
    onValueChanged: (String) -> Unit,
) {
    var dialogOpen by remember { mutableStateOf(false) }
    val selected = choices.modes.firstOrNull { it.id == selectedKey }
        ?: choices.providers.values.firstNotNullOfOrNull { group -> group.firstOrNull { it.id == selectedKey } }
        ?: choices.unavailable.firstOrNull { it.id == selectedKey }
    val separator = stringResource(R.string.dot_separator)
    PreferenceView(
        title = title,
        summary = summary ?: selected?.let { listOfNotNull(it.title, it.detail).joinToString(separator) },
        card = true,
        onClick = { dialogOpen = true }
    )

    if (dialogOpen) {
        var showUnavailable by remember(selectedKey) {
            mutableStateOf(choices.unavailable.any { it.id == selectedKey })
        }
        val select: (String) -> Unit = {
            dialogOpen = false
            onValueChanged(it)
        }
        AlertDialogNoPadding(
            onDismissRequest = { dialogOpen = false },
            title = { Text(title) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                    items(choices.modes, key = { it.id }) { choice ->
                        WeatherSourceChoiceRow(choice, selectedKey, select)
                    }
                    choices.providers.forEach { (groupTitle, providers) ->
                        item {
                            Text(
                                text = groupTitle,
                                modifier = Modifier
                                    .padding(
                                        start = dimensionResource(R.dimen.normal_margin),
                                        end = dimensionResource(R.dimen.normal_margin),
                                        top = dimensionResource(R.dimen.normal_margin),
                                        bottom = dimensionResource(R.dimen.small_margin)
                                    )
                                    .semantics { heading() },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        items(providers, key = { it.id }) { choice ->
                            WeatherSourceChoiceRow(choice, selectedKey, select)
                        }
                    }
                    if (choices.unavailable.isNotEmpty()) {
                        item {
                            TextButton(
                                modifier = Modifier.padding(
                                    horizontal = dimensionResource(R.dimen.small_margin)
                                ),
                                onClick = { showUnavailable = !showUnavailable }
                            ) {
                                Text(
                                    stringResource(
                                        if (showUnavailable) {
                                            R.string.settings_weather_sources_hide_unavailable
                                        } else {
                                            R.string.settings_weather_sources_show_unavailable
                                        }
                                    )
                                )
                            }
                        }
                        if (showUnavailable) {
                            items(choices.unavailable, key = { it.id }) { choice ->
                                WeatherSourceChoiceRow(choice, selectedKey, select, enabled = false)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialogOpen = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun WeatherSourceChoiceRow(
    choice: WeatherSourceChoice,
    selectedKey: String,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
) {
    RadioButton(
        selected = choice.id == selectedKey,
        onClick = { onSelect(choice.id) },
        text = choice.title,
        enabled = enabled,
        supportingText = choice.detail
    )
}

private fun weatherSourceChoices(
    context: Context,
    sourceManager: SourceManager,
    feature: SourceFeature,
    recommendationLocation: Location?,
    selectedSource: String,
    globalForecast: String,
    forecastOverride: String?,
    globalDefault: String?,
): WeatherSourceChoices {
    val collator = Collator.getInstance(context.currentLocale)
    val sources = sourceManager.getSupportedFeatureSources(feature)
        .sortedWith { first, second -> collator.compare(first.name, second.name) }
    val location = recommendationLocation?.takeIf { it.isUsable }
    val configured = sources.filter { sourceManager.isWeatherSourceConfigured(it) }
    val compatible = configured.filter { location == null || it.isFeatureSupportedForLocation(location, feature) }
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

    fun providerDetail(id: String?): String? = id?.let {
        compatible.firstOrNull { source -> source.id == it }?.getName(context)
            ?: context.getString(R.string.settings_weather_source_no_provider)
    }

    val modes = buildList {
        if (globalDefault != null) {
            val effective = location?.let { sourceManager.resolveWeatherSource(it, feature, globalDefault, forecast) }
            val detail = if (globalDefault.isEmpty()) {
                context.getString(R.string.settings_disabled)
            } else {
                providerDetail(effective)
            }
            add(
                WeatherSourceChoice(
                    USE_GLOBAL_SOURCE,
                    context.getString(R.string.settings_weather_source_use_global),
                    detail
                )
            )
        } else {
            add(WeatherSourceChoice("auto", context.getString(R.string.settings_automatic), providerDetail(automatic)))
        }
        add(WeatherSourceChoice("", context.getString(R.string.settings_weather_source_none)))
    }

    // App defaults can be selected for use in other regions. Location overrides are limited to local coverage.
    val selectable = if (globalDefault == null) configured else compatible
    fun providerChoice(source: FeatureSource) = WeatherSourceChoice(
        source.id,
        source.getName(context, feature, location.takeIf { globalDefault != null })
    )

    val otherProviders = selectable - recommended.toSet()
    val providers = buildMap {
        if (recommended.isNotEmpty()) {
            put(context.getString(R.string.weather_source_recommended), recommended.map(::providerChoice))
        }
        if (globalDefault != null) {
            if (otherProviders.isNotEmpty()) {
                put(
                    context.getString(R.string.settings_weather_sources_other_providers),
                    otherProviders.map(::providerChoice)
                )
            }
        } else {
            val byRegion = otherProviders.groupBy { (it as? HttpSource)?.continent ?: SourceContinent.WORLDWIDE }
            val regions = byRegion.keys.sortedWith(
                compareBy<SourceContinent> { it != SourceContinent.WORLDWIDE }
                    .thenComparator { first, second ->
                        collator.compare(context.getString(first.resourceName), context.getString(second.resourceName))
                    }
            )
            regions.forEach { region ->
                put(context.getString(region.resourceName), byRegion.getValue(region).map(::providerChoice))
            }
        }
    }
    val unavailable = buildList {
        addAll((sources - selectable.toSet()).map(::providerChoice))
        if (modes.none { it.id == selectedSource } && sources.none { it.id == selectedSource }) {
            add(
                WeatherSourceChoice(
                    selectedSource,
                    context.getString(R.string.settings_weather_source_no_longer_exists, selectedSource)
                )
            )
        }
    }
    return WeatherSourceChoices(modes, providers, unavailable)
}
