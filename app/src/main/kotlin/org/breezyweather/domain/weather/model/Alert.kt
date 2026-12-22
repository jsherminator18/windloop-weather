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

fun Alert.getFormattedDateTime(
    location: Location,
    context: Context,
    full: Boolean = false,
    labelSingleEndpoint: Boolean = false,
): String? {
    val today = Calendar.getInstance(location.timeZone)
    val start = startDate
    val end = endDate
    val date = start?.takeIf { it.time > today.timeInMillis } ?: end ?: start ?: return null
    val day = Calendar.getInstance(location.timeZone).apply { time = date }
    val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val dayLabel = when {
        day.isSameDay(today) -> context.getString(R.string.daily_today)
        day.isSameDay(tomorrow) -> context.getString(R.string.daily_tomorrow)
        full -> date.getFormattedFullDayAndMonth(location, context)
        else -> date.getFormattedMediumDayAndMonth(location, context)
    }
    val time = date.getFormattedTime(location, context, context.is12Hour)
    if (labelSingleEndpoint && (start == null || end == null)) {
        val label = if (start == null) R.string.alert_ends_at else R.string.alert_starts_at
        return context.getString(label, dayLabel, time)
    }
    return dayLabel + context.getString(org.breezyweather.unit.R.string.locale_separator) + time
}

private fun Calendar.isSameDay(other: Calendar): Boolean =
    get(Calendar.YEAR) == other[Calendar.YEAR] && get(Calendar.DAY_OF_YEAR) == other[Calendar.DAY_OF_YEAR]
