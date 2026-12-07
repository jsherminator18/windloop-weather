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

package org.breezyweather.remoteviews.common

import kotlin.math.roundToInt

internal enum class WidgetLayout(private val defaultWidth: Float, private val defaultHeight: Float) {
    CLOCK_VERTICAL(180f, 145f),
    CLOCK_COMPACT(250f, 72f),
    MULTI_CITY(250f, 80f),
    ;

    val defaultSize: WidgetSize get() = WidgetSize(defaultWidth, defaultHeight)

    fun fit(size: WidgetSize?, fontScale: Float): Fit {
        val width = size?.widthDp?.takeIf { it > 0 } ?: defaultWidth
        val height = size?.heightDp?.takeIf { it > 0 } ?: defaultHeight
        val scale = fontScale.coerceAtLeast(1f)
        val textWidth = width / scale
        val textHeight = height / scale
        val viewStyle = when (this) {
            CLOCK_VERTICAL -> if (textWidth < 155f || textHeight < 140f) "mini" else "rectangle"
            else -> null
        }

        // Fit around the existing layout baselines. Compact layouts have smaller baselines already.
        val widthRatio = if (viewStyle == "mini") 1f else textWidth / defaultWidth
        val heightRatio = if (this == CLOCK_COMPACT) textHeight / defaultHeight else 1f
        return Fit(
            viewStyle = viewStyle,
            textSize = (minOf(widthRatio, heightRatio) * 100f).roundToInt().coerceIn(75, 100),
            compactHeight = this == CLOCK_VERTICAL && textHeight < 100f
        )
    }

    data class Fit(
        val viewStyle: String?,
        val textSize: Int,
        val compactHeight: Boolean,
    )
}
