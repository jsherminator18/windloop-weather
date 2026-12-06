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

package org.breezyweather.ui.theme.weatherView

import android.content.Context
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.domain.settings.ConfigStore
import org.breezyweather.ui.settings.preference.composables.ListPreferenceView
import org.breezyweather.ui.settings.preference.composables.SwitchPreferenceView
import org.breezyweather.ui.settings.preference.largeSeparatorItem
import org.breezyweather.ui.settings.preference.switchPreferenceItem

private const val PREVIEW_KEY = "weather_background_preview"
private const val PREVIEW_ENABLED_KEY = "weather_background_preview_enabled"
private const val AUTOMATIC = "auto"
private const val MOSTLY_SUNNY = "mostly_sunny"

@WeatherView.WeatherKindRule
internal fun backgroundPreviewKind(context: Context): Int? {
    val config = ConfigStore(context)
    if (!config.getBoolean(PREVIEW_ENABLED_KEY, false)) return null
    val value = config.getString(PREVIEW_KEY, null)
    return if (value == MOSTLY_SUNNY) {
        WeatherView.WEATHER_KIND_MOSTLY_SUNNY
    } else {
        WeatherCode.getInstance(value)?.let(WeatherViewController::getWeatherKind)
    }
}

internal fun LazyListScope.backgroundPreviewPreference() {
    largeSeparatorItem()
    switchPreferenceItem(R.string.beta_weather_background_preview) { id ->
        val config = ConfigStore(LocalContext.current)
        SwitchPreferenceView(
            titleId = id,
            summaryOnId = R.string.beta_weather_background_preview_summary,
            summaryOffId = R.string.beta_weather_background_preview_summary,
            checked = config.getBoolean(PREVIEW_ENABLED_KEY, false),
            isFirst = true,
            isLast = true,
            onValueChanged = { enabled ->
                config.edit().putBoolean(PREVIEW_ENABLED_KEY, enabled).remove(PREVIEW_KEY).apply()
            }
        )
    }
}

@Composable
internal fun BackgroundPreviewPreference(onValueChanged: () -> Unit) {
    val config = ConfigStore(LocalContext.current)
    if (!config.getBoolean(PREVIEW_ENABLED_KEY, false)) return
    val defaultValues = stringArrayResource(R.array.live_wallpaper_weather_kind_values)
    val defaultLabels = stringArrayResource(R.array.live_wallpaper_weather_kinds)
    val values = defaultValues.take(2) + MOSTLY_SUNNY + defaultValues.drop(2)
    val labels = defaultLabels.take(2) + stringResource(R.string.beta_weather_background_mostly_sunny) +
        defaultLabels.drop(2)
    val stored = config.getString(PREVIEW_KEY, null)
    val selected = if (stored == MOSTLY_SUNNY) stored else WeatherCode.getInstance(stored)?.name ?: AUTOMATIC
    ListPreferenceView(
        title = stringResource(R.string.beta_weather_background_preview),
        summary = { _, value -> labels.getOrNull(values.indexOf(value)) },
        valueArray = values.toTypedArray(),
        nameArray = labels.toTypedArray(),
        selectedKey = selected,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        onValueChanged = { value ->
            config.edit().putString(PREVIEW_KEY, value.takeUnless { it == AUTOMATIC }).apply()
            onValueChanged()
        }
    )
}
