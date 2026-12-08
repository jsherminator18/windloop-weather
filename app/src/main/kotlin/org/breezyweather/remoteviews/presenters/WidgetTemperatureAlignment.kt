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

package org.breezyweather.remoteviews.presenters

import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.widget.RemoteViews

internal fun RemoteViews.setCenteredWidgetTemperature(id: Int, value: String?) {
    val suffix = value?.substring(value.indexOfLast(Char::isDigit) + 1)
        ?.takeIf { value.any(Char::isDigit) && it.isNotBlank() }
    val centered = if (suffix != null) {
        // Balance the visible unit by reserving its width on the other side of the digits.
        SpannableString("\u2066$suffix$value\u2069").apply {
            setSpan(ForegroundColorSpan(Color.TRANSPARENT), 1, 1 + suffix.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    } else {
        value
    }
    setTextViewText(id, centered)
    setContentDescription(id, value)
}
