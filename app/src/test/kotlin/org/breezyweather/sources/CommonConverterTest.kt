package org.breezyweather.sources

import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.HalfDay
import breezyweather.domain.weather.model.Hourly
import breezyweather.domain.weather.model.Temperature
import breezyweather.domain.weather.reference.WeatherCode
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.breezyweather.domain.weather.model.overviewCondition
import org.breezyweather.unit.temperature.Temperature.Companion.celsius
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Date

/**
 * TODO: To be completed
 */
class CommonConverterTest {

    @Test
    fun getWindDegreeTest() = runTest {
        getWindDegree(null) shouldBe null
        getWindDegree("E") shouldBe 90.0
        getWindDegree("SSO") shouldBe 202.5
        getWindDegree("VR") shouldBe -1.0
    }

    @Test
    fun `hourly conditions do not replace missing daily conditions`() {
        val daily = Daily(
            date = Date.from(Instant.parse("2026-12-03T00:00:00Z")),
            day = HalfDay(weatherText = "Sunny"),
            night = HalfDay(weatherText = "Cloudy", weatherCode = WeatherCode.CLOUDY)
        )
        val hourly = Hourly(
            date = Date.from(Instant.parse("2026-12-03T12:00:00Z")),
            weatherText = "Cloudy",
            weatherCode = WeatherCode.CLOUDY,
            temperature = Temperature(temperature = 10.0.celsius)
        )

        val completed = completeDailyListFromHourlyList(
            dailyList = listOf(daily),
            hourlyList = listOf(hourly),
            hourlyAirQuality = emptyMap(),
            hourlyPollen = emptyMap(),
            hourlySunshine = emptyMap(),
            currentPollen = null,
            location = Location()
        ).single()

        completed.day?.temperature?.temperature shouldBe 10.0.celsius
        completed.overviewCondition?.weatherText shouldBe "Sunny"
        completed.overviewCondition?.weatherCode shouldBe null
        completed.night?.weatherCode shouldBe WeatherCode.CLOUDY
    }
}
