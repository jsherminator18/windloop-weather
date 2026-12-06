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
import breezyweather.domain.weather.model.Daily
import org.breezyweather.R
import org.shredzone.commons.suncalc.MoonPhase
import org.shredzone.commons.suncalc.MoonPhase.Phase
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

fun Daily.getMoonPhaseDescription(context: Context, location: Location): String? {
    val angle = moonPhase?.angle ?: return null
    val label = when (getMoonPhaseForDay(angle, date, location.timeZone)) {
        Phase.NEW_MOON -> R.string.ephemeris_moon_phase_new_moon
        Phase.WAXING_CRESCENT -> R.string.ephemeris_moon_phase_waxing_crescent
        Phase.FIRST_QUARTER -> R.string.ephemeris_moon_phase_first_quarter
        Phase.WAXING_GIBBOUS -> R.string.ephemeris_moon_phase_waxing_gibbous
        Phase.FULL_MOON -> R.string.ephemeris_moon_phase_full_moon
        Phase.WANING_GIBBOUS -> R.string.ephemeris_moon_phase_waning_gibbous
        Phase.LAST_QUARTER -> R.string.ephemeris_moon_phase_last_quarter
        Phase.WANING_CRESCENT -> R.string.ephemeris_moon_phase_waning_crescent
    }
    return context.getString(label)
}

internal fun getMoonPhaseForDay(angle: Int, date: Date, timeZone: TimeZone): Phase {
    val phase = Phase.toPhase(angle.toDouble())
    val (before, after) = when (phase) {
        Phase.NEW_MOON -> Phase.WANING_CRESCENT to Phase.WAXING_CRESCENT
        Phase.FIRST_QUARTER -> Phase.WAXING_CRESCENT to Phase.WAXING_GIBBOUS
        Phase.FULL_MOON -> Phase.WAXING_GIBBOUS to Phase.WANING_GIBBOUS
        Phase.LAST_QUARTER -> Phase.WANING_GIBBOUS to Phase.WANING_CRESCENT
        else -> return phase
    }

    // The angle identifies the nearby phase. The event time decides which local day gets its name.
    val calendar = Calendar.getInstance(timeZone).apply { time = date }
    val dayStart = calendar.startOfDay()
    calendar.add(Calendar.DAY_OF_MONTH, 1)
    val nextDayStart = calendar.startOfDay()
    // Start a week earlier so the search also finds phase changes from the preceding few days.
    calendar.add(Calendar.DAY_OF_MONTH, -8)
    val event = MoonPhase.compute().phase(phase).on(calendar.time).execute().time

    return when {
        event < dayStart -> after
        event >= nextDayStart -> before
        else -> phase
    }
}

private fun Calendar.startOfDay(): Date = (clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.time
