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

package org.breezyweather.ui.details.components

import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Current
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.DailyDewPoint
import breezyweather.domain.weather.model.DailyPressure
import breezyweather.domain.weather.model.DailyRelativeHumidity
import breezyweather.domain.weather.model.HalfDay
import breezyweather.domain.weather.model.UV
import breezyweather.domain.weather.model.Weather
import breezyweather.domain.weather.model.Wind
import io.kotest.matchers.shouldBe
import org.breezyweather.unit.pressure.Pressure.Companion.hectopascals
import org.breezyweather.unit.ratio.Ratio.Companion.percent
import org.breezyweather.unit.speed.Speed.Companion.metersPerSecond
import org.breezyweather.unit.temperature.Temperature.Companion.celsius
import org.junit.jupiter.api.Test
import java.util.Date

class DayForecastTilesTest {

    private val location = Location(
        weather = Weather(current = Current(relativeHumidity = 10.percent, pressure = 990.hectopascals))
    )

    @Test
    fun `day readings replace the current ones`() {
        val current = location.withDayAsCurrent(
            Daily(
                date = Date(0),
                uV = UV(index = 5.0),
                relativeHumidity = DailyRelativeHumidity(average = 60.percent, max = 90.percent, min = 40.percent),
                dewPoint = DailyDewPoint(average = 12.celsius)
            )
        ).weather!!.current!!

        current.uV?.index shouldBe 5.0
        current.relativeHumidity shouldBe 60.percent
        current.dewPoint shouldBe 12.celsius
        // A reading missing from the day must not fall back to the live one.
        current.pressure shouldBe null
    }

    @Test
    fun `uses the minimum then the maximum when the day has no average`() {
        val both = Daily(Date(0), pressure = DailyPressure(max = 1020.hectopascals, min = 1000.hectopascals))
        val maxOnly = Daily(Date(0), pressure = DailyPressure(max = 1020.hectopascals))

        location.withDayAsCurrent(both).weather!!.current!!.pressure shouldBe 1000.hectopascals
        location.withDayAsCurrent(maxOnly).weather!!.current!!.pressure shouldBe 1020.hectopascals
    }

    @Test
    fun `uses the strongest wind of the day and night`() {
        val night = Wind(degree = 90.0, speed = 9.metersPerSecond)
        val daily = Daily(
            Date(0),
            day = HalfDay(wind = Wind(degree = 180.0, speed = 4.metersPerSecond)),
            night = HalfDay(wind = night)
        )
        val withoutSpeed = Daily(Date(0), day = HalfDay(wind = Wind(degree = 180.0)))

        location.withDayAsCurrent(daily).weather!!.current!!.wind shouldBe night
        location.withDayAsCurrent(withoutSpeed).weather!!.current!!.wind shouldBe null
    }
}
