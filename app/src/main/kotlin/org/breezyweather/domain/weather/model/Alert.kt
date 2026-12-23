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

package org.breezyweather.domain.weather.model

import android.content.Context
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Alert
import org.breezyweather.R
import org.breezyweather.common.extensions.getFormattedFullDayAndMonth
import org.breezyweather.common.extensions.getFormattedMediumDayAndMonth
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import java.util.Calendar
import java.util.Date

fun Alert.getFormattedDates(
    location: Location,
    context: Context,
    full: Boolean = false,
    labelSingleEndpoint: Boolean = false,
): String? {
    val start = startDate
    val end = endDate
    val first = start ?: end ?: return null
    val today = Calendar.getInstance(location.timeZone)
    val firstDateTime = first.getFormattedAlertDateTime(location, context, full, today)
    if (start == null || end == null) {
        if (!labelSingleEndpoint) return firstDateTime
        val label = if (start == null) R.string.alert_ends_at else R.string.alert_starts_at
        return context.getString(label, firstDateTime)
    }

    val endDateTime = if (start.localDay(location).isSameDay(end.localDay(location))) {
        end.getFormattedTime(location, context, context.is12Hour)
    } else {
        end.getFormattedAlertDateTime(location, context, full, today)
    }
    return "$firstDateTime — $endDateTime"
}

fun Date.getFormattedAlertDateTime(location: Location, context: Context): String =
    getFormattedAlertDateTime(location, context, full = false, today = Calendar.getInstance(location.timeZone))

private fun Date.getFormattedAlertDateTime(
    location: Location,
    context: Context,
    full: Boolean,
    today: Calendar,
): String {
    val day = localDay(location)
    val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val dayLabel = when {
        day.isSameDay(today) -> context.getString(R.string.daily_today)
        day.isSameDay(tomorrow) -> context.getString(R.string.daily_tomorrow)
        full -> getFormattedFullDayAndMonth(location, context)
        else -> getFormattedMediumDayAndMonth(location, context)
    }
    val time = getFormattedTime(location, context, context.is12Hour)
    return dayLabel + context.getString(org.breezyweather.unit.R.string.locale_separator) + time
}

private fun Date.localDay(location: Location): Calendar =
    Calendar.getInstance(location.timeZone).apply { time = this@localDay }

private fun Calendar.isSameDay(other: Calendar): Boolean =
    get(Calendar.YEAR) == other[Calendar.YEAR] && get(Calendar.DAY_OF_YEAR) == other[Calendar.DAY_OF_YEAR]
