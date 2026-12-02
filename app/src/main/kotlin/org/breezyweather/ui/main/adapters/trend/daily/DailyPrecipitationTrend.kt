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

package org.breezyweather.ui.main.adapters.trend.daily

import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import org.breezyweather.ui.common.widgets.trend.chart.PrecipitationTrendPoint
import org.breezyweather.unit.ratio.Ratio
import java.util.Calendar
import java.util.TimeZone
import java.util.TreeMap
import kotlin.time.Duration.Companion.hours

internal fun buildDailyPrecipitationTrends(
    days: List<Daily>,
    hours: List<Hourly>,
    dailyChances: List<Ratio?>,
    timeZone: TimeZone,
): List<List<PrecipitationTrendPoint>?> {
    val hourlyChances = TreeMap<Long, Float>()
    hours.forEach { hour ->
        hour.precipitationProbability?.total?.trendPercent()?.let { hourlyChances[hour.date.time] = it }
    }
    val dailyPercents = dailyChances.map { it?.trendPercent() }

    return days.mapIndexed { index, day ->
        val midnight = day.date.toTimezoneSpecificHour(timeZone)
        val start = midnight.time
        val end = midnight.toCalendarWithTimeZone(timeZone).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }.time.toTimezoneSpecificHour(timeZone).time
        val samplesInDay = hourlyChances.subMap(start, true, end, true)
        val sampleTimes = buildSet {
            add(end)
            addAll(start until end step 1.hours.inWholeMilliseconds)
            addAll(samplesInDay.keys)
        }

        val current = dailyPercents.getOrNull(index)
        val points = sampleTimes.sorted().map { timestamp ->
            val fraction = (timestamp - start).toFloat() / (end - start)
            val chance = hourlyChances.chanceAt(timestamp) ?: current?.let {
                val other = dailyPercents.getOrNull(if (fraction < 0.5f) index - 1 else index + 1)
                if (other == null && (fraction == 0f || fraction == 1f)) {
                    null
                } else {
                    interpolate(it, other ?: it, kotlin.math.abs(fraction - 0.5f))
                }
            }
            PrecipitationTrendPoint(fraction, chance)
        }
        points.takeIf { it.any { point -> point.percent != null } }
    }
}

private fun TreeMap<Long, Float>.chanceAt(timestamp: Long): Float? {
    this[timestamp]?.let { return it }
    val before = lowerEntry(timestamp) ?: return null
    val after = higherEntry(timestamp) ?: return null
    val interval = after.key - before.key
    // Connect common multi-hour samples while leaving longer outages to the daily forecast.
    if (interval > 3.hours.inWholeMilliseconds) return null
    return interpolate(before.value, after.value, (timestamp - before.key).toFloat() / interval)
}

private fun Ratio.trendPercent(): Float = inPercent.toFloat().coerceIn(0f, 100f)

private fun interpolate(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction
