package org.breezyweather.sources

import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.AirQuality
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.HalfDay
import breezyweather.domain.weather.model.Hourly
import breezyweather.domain.weather.model.Precipitation
import breezyweather.domain.weather.model.Temperature
import breezyweather.domain.weather.reference.WeatherCode
import breezyweather.domain.weather.wrappers.AirQualityWrapper
import breezyweather.domain.weather.wrappers.WeatherWrapper
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockkObject
import kotlinx.coroutines.test.runTest
import org.breezyweather.domain.weather.model.overviewCondition
import org.breezyweather.ui.theme.weatherView.WeatherViewController
import org.breezyweather.unit.precipitation.Precipitation.Companion.millimeters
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
    fun `hourly conditions do not replace a daily headline`() = mockkObject(WeatherViewController) {
        every { WeatherViewController.getWeatherText(WeatherCode.CLOUDY) } returns "Cloudy"
        val completed = completeForecast(day = HalfDay(weatherText = "Sunny"))

        completed.day?.temperature?.temperature shouldBe 10.0.celsius
        completed.overviewCondition?.weatherText shouldBe "Sunny"
        completed.overviewCondition?.weatherCode shouldBe null
        completed.night?.weatherCode shouldBe WeatherCode.CLOUDY
    }

    @Test
    fun `daily code supplies the headline even without hourly data`() = mockkObject(WeatherViewController) {
        every { WeatherViewController.getWeatherText(WeatherCode.CLEAR) } returns "Clear sky"
        every { WeatherViewController.getWeatherText(WeatherCode.CLOUDY) } returns "Cloudy"
        val completed = completeForecast(
            day = HalfDay(
                weatherCode = WeatherCode.CLEAR,
                weatherText = "Cloudy",
                weatherSummary = "Dry with light winds"
            ),
            includeHourlyForecast = false
        )

        completed.overviewCondition?.weatherCode shouldBe WeatherCode.CLEAR
        completed.overviewCondition?.weatherText shouldBe "Clear sky"
        completed.day?.weatherSummary shouldBe "Dry with light winds"
    }

    @Test
    fun `hourly fallback supplies both the code and headline when daily conditions are missing`() =
        mockkObject(WeatherViewController) {
            every { WeatherViewController.getWeatherText(WeatherCode.CLOUDY) } returns "Cloudy"
            val completed = completeForecast(day = null)

            completed.overviewCondition?.weatherCode shouldBe WeatherCode.CLOUDY
            completed.overviewCondition?.weatherText shouldBe "Cloudy"
        }

    @Test
    fun `daily air quality survives a missing weather forecast`() {
        val date = Date.from(Instant.parse("2026-12-03T00:00:00Z"))
        val airQuality = AirQuality()
        val weather = WeatherWrapper(airQuality = AirQualityWrapper(dailyForecast = mapOf(date to airQuality)))

        val result = convertDailyWrapperToDailyList(weather).single()
        result.date shouldBe date
        result.airQuality shouldBe airQuality
        result.day shouldBe null
    }

    @Test
    fun `NWS daily headline retains precipitation qualifiers`() {
        val completed = completeForecast(
            day = HalfDay(weatherText = "Chance Snow", weatherCode = WeatherCode.SNOW),
            includeHourlyForecast = false,
            location = Location(forecastSource = "nws")
        )
        completed.overviewCondition?.weatherCode shouldBe WeatherCode.SNOW
        completed.overviewCondition?.weatherText shouldBe "Chance Snow"
    }

    @Test
    fun `current hour follows the step of the forecast`() {
        fun at(time: String) = Date.from(Instant.parse("2026-12-03T$time:00Z"))
        fun forecast(vararg times: String) = times.map { Hourly(date = at(it)) }
        fun current(now: String, vararg times: String) = getCurrentHourly(forecast(*times), at(now))?.date

        current("13:30", "12:00", "13:00", "14:00") shouldBe at("13:00")
        current("13:30", "12:00", "15:00", "18:00") shouldBe at("12:00")
        current("13:30", "15:00", "18:00") shouldBe at("15:00")
        current("13:30", "02:00", "14:00", "15:00") shouldBe at("14:00")
        current("13:30", "02:00", "16:00", "17:00") shouldBe null
        current("13:30", "12:00") shouldBe null
        current("13:30") shouldBe null
    }

    private fun completeForecast(
        day: HalfDay?,
        includeHourlyForecast: Boolean = true,
        location: Location = Location(),
    ): Daily {
        val daily = Daily(
            date = Date.from(Instant.parse("2026-12-03T00:00:00Z")),
            day = day,
            night = HalfDay(weatherText = "Cloudy", weatherCode = WeatherCode.CLOUDY)
        )
        val hourly = Hourly(
            date = Date.from(Instant.parse("2026-12-03T12:00:00Z")),
            weatherText = "Cloudy",
            weatherCode = WeatherCode.CLOUDY,
            temperature = Temperature(temperature = 10.0.celsius),
            precipitation = Precipitation(total = 0.0.millimeters)
        )

        return completeDailyListFromHourlyList(
            dailyList = listOf(daily),
            hourlyList = if (includeHourlyForecast) listOf(hourly) else emptyList(),
            hourlyAirQuality = emptyMap(),
            hourlyPollen = emptyMap(),
            hourlySunshine = emptyMap(),
            currentPollen = null,
            location = location
        ).single()
    }
}
