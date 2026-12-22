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
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Alert
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.getFormattedFullDayAndMonth
import org.breezyweather.common.extensions.getFormattedMediumDayAndMonth
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import java.text.FieldPosition
import java.util.Calendar
import java.util.Date

fun Alert.getFormattedDates(
    location: Location,
    context: Context,
    full: Boolean = false,
    labelSingleEndpoint: Boolean = false,
): String {
    val start = startDate
    val end = endDate
    val first = start ?: end?.takeIf { labelSingleEndpoint } ?: return ""
    val today = Calendar.getInstance(location.timeZone)
    val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }

    fun localDay(date: Date): Calendar = Calendar.getInstance(location.timeZone).apply { time = date }

    fun dayLabel(date: Date, day: Calendar): String = when {
        day.isSameDay(today) -> context.getString(R.string.daily_today)
        day.isSameDay(tomorrow) -> context.getString(R.string.daily_tomorrow)
        full -> date.getFormattedFullDayAndMonth(location, context)
        else -> date.getFormattedMediumDayAndMonth(location, context)
    }

    val firstDay = localDay(first)
    val firstLabel = dayLabel(first, firstDay)
    val endDay = end?.let { localDay(it) }
    val twelveHour = context.is12Hour
    if (!full && end != null && endDay != null && firstDay.isSameDay(endDay)) {
        val skeleton = when {
            !twelveHour -> "Hm"
            firstDay[Calendar.MINUTE] == 0 && endDay[Calendar.MINUTE] == 0 -> "h"
            else -> "hm"
        }
        val formatter = DateIntervalFormat.getInstance(skeleton, context.currentLocale).apply {
            timeZone = TimeZone.getTimeZone(location.timeZone.id)
        }
        val range = formatter.format(DateInterval(first.time, end.time), StringBuffer(), FieldPosition(0))
        return "$firstLabel $range"
    }

    val firstTime = first.getFormattedTime(location, context, twelveHour)
    if (labelSingleEndpoint && (start == null || end == null)) {
        val label = if (start == null) R.string.alert_ends_at else R.string.alert_starts_at
        return context.getString(label, firstLabel, firstTime)
    }

    val separator = context.getString(org.breezyweather.unit.R.string.locale_separator)
    return buildString {
        append(firstLabel).append(separator).append(firstTime)
        if (end != null && endDay != null) {
            append(" — ")
            if (!firstDay.isSameDay(endDay)) {
                append(dayLabel(end, endDay)).append(separator)
            }
            append(end.getFormattedTime(location, context, twelveHour))
        }
    }
}

private fun Calendar.isSameDay(other: Calendar): Boolean =
    get(Calendar.YEAR) == other[Calendar.YEAR] && get(Calendar.DAY_OF_YEAR) == other[Calendar.DAY_OF_YEAR]
