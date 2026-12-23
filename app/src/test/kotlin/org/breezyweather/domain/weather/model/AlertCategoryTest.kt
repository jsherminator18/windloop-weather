package org.breezyweather.domain.weather.model

import breezyweather.data.weather.WeatherMapper
import breezyweather.domain.weather.reference.AlertCategory
import breezyweather.domain.weather.reference.AlertSeverity
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AlertCategoryTest {
    @Test
    fun `official category parsing requires an exact type`() {
        AlertCategory.fromOfficialType("Warning") shouldBe AlertCategory.WARNING
        AlertCategory.fromOfficialType("watch") shouldBe AlertCategory.WATCH
        AlertCategory.fromOfficialType("advisory") shouldBe AlertCategory.ADVISORY
        AlertCategory.fromOfficialType("Flood Warning") shouldBe null
        AlertCategory.fromOfficialType("statement") shouldBe null
        AlertCategory.fromOfficialType("severe") shouldBe null
        AlertCategory.fromOfficialType(null) shouldBe null
    }

    @Test
    fun `cached severity and headline never supply a missing category`() {
        fun cachedAlert(category: String?) = WeatherMapper.mapAlert(
            alertId = "alert",
            startDate = null,
            endDate = null,
            headline = "Tornado Warning",
            description = null,
            instruction = null,
            source = null,
            severity = AlertSeverity.EXTREME,
            color = 0,
            category = category
        )
        cachedAlert(null).category shouldBe null
        cachedAlert(AlertCategory.WARNING.name).category shouldBe AlertCategory.WARNING
    }
}
