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
import androidx.compose.runtime.Composable
import breezyweather.domain.weather.reference.WeatherCode

@Suppress("UNUSED_PARAMETER")
internal fun backgroundPreviewCode(context: Context): WeatherCode? = null

internal fun LazyListScope.backgroundPreviewPreference() = Unit

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun BackgroundPreviewPreference(card: Boolean = false, onValueChanged: () -> Unit = {}) = Unit
