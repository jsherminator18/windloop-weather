package org.breezyweather.remoteviews.common

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class WidgetLayoutTest {
    @Test
    fun `the vertical clock adapts to its widget slot`() {
        WidgetLayout.CLOCK_VERTICAL.fit(WidgetSize(180f, 145f), 1f).viewStyle shouldBe "rectangle"
        WidgetLayout.CLOCK_VERTICAL.fit(WidgetSize(135f, 145f), 1f).viewStyle shouldBe "mini"
        WidgetLayout.CLOCK_VERTICAL.fit(WidgetSize(180f, 145f), 1.5f).compactHeight shouldBe true
        WidgetLayout.CLOCK_VERTICAL.fit(WidgetSize(180f, 54f), 1f).compactHeight shouldBe true
        WidgetLayout.CLOCK_COMPACT.fit(WidgetSize(250f, 54f), 1f).textSize shouldBe 75
    }

    @Test
    fun `missing launcher dimensions use the widget default`() {
        WidgetLayout.MULTI_CITY.fit(WidgetSize(0f, 0f), 1f) shouldBe WidgetLayout.MULTI_CITY.fit(null, 1f)
        WidgetLayout.MULTI_CITY.fit(null, 1f).textSize shouldBe 100
    }
}
