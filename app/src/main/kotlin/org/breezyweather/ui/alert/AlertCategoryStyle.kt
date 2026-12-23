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

package org.breezyweather.ui.alert

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import breezyweather.domain.weather.reference.AlertCategory
import org.breezyweather.R

@Composable
internal fun AlertCategory?.alertBackgroundColor(
    surface: Color = MaterialTheme.colorScheme.surfaceContainerLow,
): Color {
    val tint = when (this) {
        AlertCategory.WARNING -> Color(0xFFBA4845)
        AlertCategory.WATCH -> Color(0xFFBF790E)
        AlertCategory.ADVISORY -> Color(0xFF397ABA)
        null -> return surface
    }
    val alpha = if (surface.luminance() < 0.5f) 0.24f else 0.16f
    return tint.copy(alpha = alpha).compositeOver(surface)
}

@Composable
internal fun AlertCategoryLabel(category: AlertCategory) {
    val label = when (category) {
        AlertCategory.WARNING -> R.string.alert_category_warning
        AlertCategory.WATCH -> R.string.alert_category_watch
        AlertCategory.ADVISORY -> R.string.alert_category_advisory
    }
    Text(
        text = stringResource(label),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium
    )
}
