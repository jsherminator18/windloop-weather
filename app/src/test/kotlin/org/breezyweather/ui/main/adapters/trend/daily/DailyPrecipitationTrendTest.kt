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
import breezyweather.domain.weather.model.PrecipitationProbability
import io.kotest.matchers.shouldBe
import org.breezyweather.unit.ratio.Ratio.Companion.percent
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Date
import java.util.TimeZone

class DailyPrecipitationTrendTest {

    @Test
    fun `uses hourly readings across the local daylight saving boundary`() {
        val days = listOf(
            Daily(date("2025-03-09T06:00:00Z")),
            Daily(date("2025-03-10T05:00:00Z"))
        )
        val hours = listOf(
            hour("2025-03-09T07:00:00Z", 10),
            hour("2025-03-09T08:00:00Z", 80),
            hour("2025-03-10T05:00:00Z", 30)
        )

        val trends = buildDailyPrecipitationTrends(
            days,
            hours,
            listOf(40.percent, 60.percent),
            TimeZone.getTimeZone("America/Chicago")
        )

        val firstDay = trends[0]!!
        firstDay.size shouldBe 24
        firstDay[1].percent shouldBe 10f
        firstDay[2].fraction shouldBe (2f / 23f)
        firstDay[2].percent shouldBe 80f
        firstDay.last().percent shouldBe 30f
        trends[1]!!.first().percent shouldBe firstDay.last().percent
    }

    @Test
    fun `interpolates coarse hourly readings and uses daily values in long gaps`() {
        val trends = buildDailyPrecipitationTrends(
            days = listOf(Daily(date("2025-07-01T00:00:00Z"))),
            hours = listOf(
                hour("2025-07-01T00:00:00Z", 0),
                hour("2025-07-01T03:00:00Z", 90),
                hour("2025-07-01T20:00:00Z", 0)
            ),
            dailyChances = listOf(60.percent),
            timeZone = TimeZone.getTimeZone("UTC")
        )

        val trend = trends.single()!!
        trend[1].percent shouldBe 30f
        trend[3].percent shouldBe 90f
        trend[12].percent shouldBe 60f
        trend[20].percent shouldBe 0f
    }

    @Test
    fun `keeps gaps with no readings or daily forecast`() {
        val day = Daily(date("2025-07-01T00:00:00Z"))
        val zone = TimeZone.getTimeZone("UTC")
        val hours = listOf(hour("2025-07-01T17:00:00Z", 80))

        val trend = buildDailyPrecipitationTrends(listOf(day), hours, listOf(null), zone).single()!!
        trend[12].percent shouldBe null
        trend[17].percent shouldBe 80f
        buildDailyPrecipitationTrends(listOf(day), emptyList(), listOf(null), zone).single() shouldBe null
    }

    private fun hour(timestamp: String, chance: Int) = Hourly(
        date(timestamp),
        precipitationProbability = PrecipitationProbability(total = chance.percent)
    )

    private fun date(timestamp: String) = Date.from(Instant.parse(timestamp))
}
