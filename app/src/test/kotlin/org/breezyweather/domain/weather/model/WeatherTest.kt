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

import breezyweather.domain.weather.model.Hourly
import breezyweather.domain.weather.model.Weather
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Date
import java.util.TimeZone

class WeatherTest {

    @Test
    fun `hourly forecast stops at midnight after a day that skipped its own`() {
        // Clocks in Santiago went from 23:59 on September 6 to 01:00 on September 7.
        val hours = hoursForDay("America/Santiago", "2025-09-07T04:00:00Z")

        hours.size shouldBe 23
        hours.first() shouldBe Instant.parse("2025-09-07T04:00:00Z")
        hours.last() shouldBe Instant.parse("2025-09-08T02:00:00Z")
    }

    @Test
    fun `hourly forecast covers a whole ordinary day`() {
        val hours = hoursForDay("America/Santiago", "2025-09-08T03:00:00Z")

        hours.size shouldBe 24
        hours.first() shouldBe Instant.parse("2025-09-08T03:00:00Z")
        hours.last() shouldBe Instant.parse("2025-09-09T02:00:00Z")
    }

    private fun hoursForDay(timeZone: String, day: String): List<Instant> {
        val start = Instant.parse("2025-09-06T00:00:00Z")
        val weather = Weather(
            hourlyForecast = List(96) { Hourly(date = Date.from(start.plusSeconds(it * 3600L))) }
        )
        return weather.getHourlyForecastForDay(Date.from(Instant.parse(day)), TimeZone.getTimeZone(timeZone))
            .map { it.date.toInstant() }
    }
}
