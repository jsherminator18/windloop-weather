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
    fun `selecting a city already in another slot swaps the two positions`() {
        val slots = mutableListOf<String?>("home", "work", null)
        WidgetLocations.selectSlot(slots, 0, "work")
        slots shouldBe listOf("work", "home", null)
        WidgetLocations.selectSlot(slots, 2, "home")
        slots shouldBe listOf("work", null, "home")
        WidgetLocations.selectSlot(slots, 0, null)
        slots.filterNotNull() shouldBe listOf("home")
    }
}
