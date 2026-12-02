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

package org.breezyweather.ui.common.charts.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.patrykandpatrick.vico.compose.cartesian.Scroll
import com.patrykandpatrick.vico.compose.cartesian.VicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.VicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import java.util.Date
import java.util.TimeZone
import kotlin.time.Duration.Companion.hours

@Composable
internal fun rememberForecastChartScroll(dayStart: Date, timeZone: TimeZone): VicoScrollState {
    val initialScroll = remember(dayStart, timeZone) {
        val now = Date()
        if (now.toTimezoneSpecificHour(timeZone) == dayStart) {
            Scroll.Absolute.x(now.time.toDouble(), bias = 0.5f)
        } else {
            Scroll.Absolute.Start
        }
    }
    return rememberVicoScrollState(scrollEnabled = true, initialScroll = initialScroll)
}

@Composable
internal fun rememberForecastChartZoom(): VicoZoomState {
    val viewport = remember { Zoom.x(8.hours.inWholeMilliseconds.toDouble()) }
    return rememberVicoZoomState(
        zoomEnabled = false,
        initialZoom = viewport,
        minZoom = viewport,
        maxZoom = viewport
    )
}
