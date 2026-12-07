package org.breezyweather.remoteviews.common

import breezyweather.domain.location.model.Location
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class WidgetLocationSelectionTest {
    private val locations = listOf("home", "work", "family", "travel").map { Location(storedFormattedId = it) }

    @Test
    fun `a new single location widget prefers the last viewed location`() {
        WidgetLocations.defaultSelection(locations, multiCity = false, lastViewed = "work") shouldBe listOf("work")
        WidgetLocations.defaultSelection(locations, multiCity = false, lastViewed = "deleted") shouldBe listOf("home")
    }

    @Test
    fun `migration and multi city keep the original location order`() {
        WidgetLocations.defaultSelection(locations, multiCity = false) shouldBe listOf("home")
        WidgetLocations.defaultSelection(locations, multiCity = true, lastViewed = "travel") shouldBe
            listOf("home", "work", "family")
        WidgetLocations.defaultSelection(emptyList(), multiCity = false) shouldBe emptyList()
    }

    @Test
    fun `multi city selection keeps order and rejects a fourth city`() {
        val cities = linkedSetOf("home", "work")
        WidgetLocations.setCitySelected(cities, "family", selected = true) shouldBe true
        WidgetLocations.setCitySelected(cities, "travel", selected = true) shouldBe false
        cities.toList() shouldBe listOf("home", "work", "family")

        WidgetLocations.setCitySelected(cities, "home", selected = false) shouldBe true
        WidgetLocations.setCitySelected(cities, "home", selected = true) shouldBe true
        cities.toList() shouldBe listOf("work", "family", "home")
    }
}
