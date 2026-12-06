package org.breezyweather.sources.librewxr

import breezyweather.domain.radar.model.RadarColorScheme
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.security.MessageDigest

class LibreWxrColorTableTest {
    private val table = buildString {
        appendLine("dBZ / RGBA,Grayscale,Example palette")
        for (dbz in -32..95) {
            val color = when (dbz) {
                10 -> "#10203080"
                11 -> "#405060ff"
                else -> "#00000000"
            }
            appendLine("$dbz,#010101ff,$color")
        }
        // The snow block uses entirely different colors.
        for (dbz in -32..95) {
            appendLine("$dbz,#8090a0ff,#b0c0d0ff")
        }
    }.encodeToByteArray()
    private val version = MessageDigest.getInstance("SHA-256").digest(table).toHexString().take(12)

    @Test
    fun `legend uses the advertised rain palette and exact reflectivity bins`() {
        val legend = LibreWxrColorTable.verified(table, version)!!.legend(RadarColorScheme("Example palette", "1"))
        legend shouldBe LibreWxrLegend(10, listOf(0x80102030.toInt(), 0xFF405060.toInt()))
    }

    @Test
    fun `unverified versions and mismatched palette IDs do not produce a scale`() {
        LibreWxrColorTable.verified(table, "000000000000") shouldBe null
        val verifiedTable = LibreWxrColorTable.verified(table, version)!!
        verifiedTable.legend(RadarColorScheme("Example palette", "0")) shouldBe null
        verifiedTable.legend(RadarColorScheme("Future palette", "15")) shouldBe null
    }
}
