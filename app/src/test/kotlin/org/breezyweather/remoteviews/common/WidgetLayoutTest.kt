package org.breezyweather.remoteviews.common

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class WidgetLayoutTest {
    @Test
    fun `daily widgets choose a layout that fits the slot`() {
        WidgetLayout.DAY.fit(WidgetSize(70f, 48f), 1f).viewStyle shouldBe "nano"
        WidgetLayout.DAY.fit(WidgetSize(112f, 85f), 1f).viewStyle shouldBe "mini"
        WidgetLayout.DAY.fit(WidgetSize(210f, 96f), 1f).viewStyle shouldBe "rectangle"
    }

    @Test
    fun `weekly widgets show more days when the width can fit them`() {
        WidgetLayout.WEEK.fit(WidgetSize(180f, 90f), 1f).viewStyle shouldBe "3_days"
        WidgetLayout.WEEK.fit(WidgetSize(280f, 90f), 1f).viewStyle shouldBe "5_days"
        WidgetLayout.CLOCK_WEEK.fit(WidgetSize(280f, 140f), 1.5f).forecastColumns shouldBe 3
    }

    @Test
    fun `short clock widgets use compact layout and smaller text`() {
        WidgetLayout.CLOCK_DETAILS.fit(WidgetSize(250f, 54f), 1f).compactHeight shouldBe true
        WidgetLayout.CLOCK_HORIZONTAL.fit(WidgetSize(250f, 54f), 1f).textSize shouldBe 75
        WidgetLayout.CLOCK_DETAILS.fit(WidgetSize(250f, 145f), 1f).compactHeight shouldBe false
    }

    @Test
    fun `two row widgets reduce text size in short slots while keeping the forecast`() {
        val size = WidgetSize(250f, 110f)
        val dayWeek = WidgetLayout.DAY_WEEK.fit(size, 1f)
        val clockWeek = WidgetLayout.CLOCK_WEEK.fit(size, 1f)
        dayWeek.compactHeight shouldBe false
        clockWeek.compactHeight shouldBe false
        dayWeek.textSize shouldBe 81
        clockWeek.textSize shouldBe 75
    }

    @Test
    fun `text widgets use fewer rows in short slots or with larger system text`() {
        WidgetLayout.TEXT.fit(WidgetSize(110f, 86f), 1f).compactHeight shouldBe true
        WidgetLayout.TEXT.fit(WidgetSize(110f, 104f), 1f).compactHeight shouldBe false
        WidgetLayout.TEXT.fit(WidgetSize(110f, 104f), 1.5f).compactHeight shouldBe true
    }

    @Test
    fun `missing launcher dimensions use the widget default`() {
        WidgetLayout.WEEK.fit(WidgetSize(0f, 0f), 1f) shouldBe WidgetLayout.WEEK.fit(null, 1f)
        WidgetLayout.WEEK.fit(null, 1f).textSize shouldBe 100
    }
}
