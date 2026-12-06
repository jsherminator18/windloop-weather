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
    DAY(180f, 72f),
    WEEK(250f, 72f),
    DAY_WEEK(250f, 135f),
    CLOCK_VERTICAL(180f, 145f),
    CLOCK_HORIZONTAL(250f, 72f),
    CLOCK_DETAILS(250f, 145f),
    CLOCK_WEEK(250f, 160f),
    TEXT(110f, 92f),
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
            DAY -> when {
                textHeight < 62f || textWidth < 76f -> "nano"
                textWidth < 138f -> "mini"
                textWidth < 180f -> "tile"
                else -> "rectangle"
            }
            WEEK -> if (textWidth < 245f) "3_days" else "5_days"
            DAY_WEEK -> if (textWidth < 230f) "tile" else "rectangle"
            CLOCK_VERTICAL -> when {
                textWidth < 155f || textHeight < 111f -> "mini"
                else -> "rectangle"
            }
            else -> null
        }

        // Fit around the existing layout baselines. Compact layouts have smaller baselines already.
        val widthRatio = when (this) {
            DAY, CLOCK_VERTICAL -> if (viewStyle == "mini" || viewStyle == "nano") 1f else textWidth / defaultWidth
            else -> textWidth / defaultWidth
        }
        val heightRatio = when (this) {
            TEXT, DAY_WEEK, CLOCK_DETAILS, CLOCK_WEEK, CLOCK_HORIZONTAL -> textHeight / defaultHeight
            else -> 1f
        }
        return Fit(
            viewStyle = viewStyle,
            textSize = (minOf(widthRatio, heightRatio) * 100f).roundToInt().coerceIn(75, 100),
            compactHeight = height < when (this) {
                TEXT -> 90f
                CLOCK_HORIZONTAL -> 60f
                else -> 100f
            } * scale,
            forecastColumns = if (textWidth < 245f) 3 else 5
        )
    }

    data class Fit(
        val viewStyle: String?,
        val textSize: Int,
        val compactHeight: Boolean,
        val forecastColumns: Int,
    )
}
