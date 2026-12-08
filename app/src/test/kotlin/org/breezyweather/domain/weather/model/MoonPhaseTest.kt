package org.breezyweather.domain.weather.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPhase.Phase
import java.time.LocalDate
import java.util.Date
import java.util.TimeZone
import kotlin.math.roundToInt

class MoonPhaseTest {
    private val centralTime = TimeZone.getTimeZone("America/Chicago")
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun `only the local date of the new moon receives the new moon label`() {
        (7..10).map { phaseOn(LocalDate.of(2026, 12, it), centralTime) } shouldBe listOf(
            Phase.WANING_CRESCENT,
            Phase.NEW_MOON,
            Phase.WAXING_CRESCENT,
            Phase.WAXING_CRESCENT
        )

        phaseOn(LocalDate.of(2026, 12, 8), utc) shouldBe Phase.WANING_CRESCENT
        phaseOn(LocalDate.of(2026, 12, 9), utc) shouldBe Phase.NEW_MOON
    }

    @Test
    fun `the full moon and quarters also use the local event date`() {
        val events = listOf(
            Triple(1, Phase.WANING_GIBBOUS, Phase.LAST_QUARTER),
            Triple(16, Phase.WAXING_CRESCENT, Phase.FIRST_QUARTER),
            Triple(23, Phase.WAXING_GIBBOUS, Phase.FULL_MOON)
        )
        for ((day, approaching, event) in events) {
            val date = LocalDate.of(2026, 12, day)
            phaseOn(date.minusDays(1), centralTime) shouldBe approaching
            phaseOn(date, centralTime) shouldBe event
        }
        phaseOn(LocalDate.of(2026, 12, 24), centralTime) shouldBe Phase.WANING_GIBBOUS
    }

    private fun phaseOn(date: LocalDate, timeZone: TimeZone): Phase {
        val zone = timeZone.toZoneId()
        val noon = Date.from(date.atTime(12, 0).atZone(zone).toInstant())
        val angle = (MoonIllumination.compute().on(noon).execute().phase + 180).roundToInt()
        return getMoonPhaseForDay(angle, Date.from(date.atStartOfDay(zone).toInstant()), timeZone)
    }
}
