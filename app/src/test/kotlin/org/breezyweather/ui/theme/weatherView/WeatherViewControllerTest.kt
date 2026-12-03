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

package org.breezyweather.ui.theme.weatherView

import breezyweather.domain.weather.reference.WeatherCode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class WeatherViewControllerTest {

    @Test
    fun `explicit clear descriptions correct missing or cloudy codes`() {
        WeatherViewController.getWeatherKind(null, "Sunny", "Clear sky") shouldBe WeatherView.WEATHER_KIND_CLEAR
        WeatherViewController.getWeatherKind(WeatherCode.CLOUDY, "Sunny", "Clear sky") shouldBe
            WeatherView.WEATHER_KIND_CLEAR
        WeatherViewController.getWeatherKind(WeatherCode.PARTLY_CLOUDY, "Ciel dégagé", "Ciel dégagé") shouldBe
            WeatherView.WEATHER_KIND_CLEAR
    }

    @Test
    fun `mixed forecasts and precipitation keep their weather kind`() {
        WeatherViewController.getWeatherKind(WeatherCode.PARTLY_CLOUDY, "Mostly Sunny", "Clear sky") shouldBe
            WeatherView.WEATHER_KIND_CLOUD
        WeatherViewController.getWeatherKind(WeatherCode.RAIN, "Sunny", "Clear sky") shouldBe
            WeatherView.WEATHER_KIND_RAINY
    }
}
