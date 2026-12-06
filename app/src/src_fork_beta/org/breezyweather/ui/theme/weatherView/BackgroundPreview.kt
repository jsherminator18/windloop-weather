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
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.domain.settings.ConfigStore
import org.breezyweather.ui.settings.preference.composables.ListPreferenceView
import org.breezyweather.ui.settings.preference.largeSeparatorItem
import org.breezyweather.ui.settings.preference.listPreferenceItem

private const val PREVIEW_KEY = "weather_background_preview"
private const val AUTOMATIC = "auto"

internal fun backgroundPreviewCode(context: Context): WeatherCode? =
    WeatherCode.getInstance(ConfigStore(context).getString(PREVIEW_KEY, null))

internal fun LazyListScope.backgroundPreviewPreference() {
    largeSeparatorItem()
    listPreferenceItem(R.string.beta_weather_background_preview) {
        BackgroundPreviewPreference(card = true)
    }
}

@Composable
internal fun BackgroundPreviewPreference(card: Boolean = false, onValueChanged: () -> Unit = {}) {
    val context = LocalContext.current
    ListPreferenceView(
        titleId = R.string.beta_weather_background_preview,
        valueArrayId = R.array.live_wallpaper_weather_kind_values,
        nameArrayId = R.array.live_wallpaper_weather_kinds,
        selectedKey = backgroundPreviewCode(context)?.name ?: AUTOMATIC,
        card = card,
        isFirst = true,
        isLast = true,
        colors = if (card) ListItemDefaults.colors() else ListItemDefaults.colors(containerColor = Color.Transparent),
        onValueChanged = { value ->
            ConfigStore(context).edit().putString(PREVIEW_KEY, value.takeUnless { it == AUTOMATIC }).apply()
            onValueChanged()
        }
    )
}
