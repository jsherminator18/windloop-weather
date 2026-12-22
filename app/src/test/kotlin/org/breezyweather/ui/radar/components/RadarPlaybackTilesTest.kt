package org.breezyweather.ui.radar.components

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.maplibre.compose.util.VisibleBounds
import org.maplibre.spatialk.geojson.Position

class RadarPlaybackTilesTest {
    private val frame = "https://api.librewxr.net/v2/radar/123/256/{z}/{x}/{y}/6/1_0.png"

    @Test
    fun `tile delivery preserves timestamp and palette`() {
        val tile = RadarTileCoordinate(9, 123, 250)
        parseRadarTile(tile.resolve(frame)) shouldBe (frame to tile)
        parseRadarTile("https://example.org/9/123/250.png") shouldBe null
    }

    @Test
    fun `priorities wrap from the newest observation to the oldest`() {
        val frames = listOf("a", "b", "c", "d")
        playbackOrder(frames, "d").take(PRIORITY_FRAME_COUNT) shouldBe listOf("d", "a", "b")
        playbackOrder(emptyList(), null) shouldBe emptyList<String>()
    }

    @Test
    fun `zoom uses a parent but a pan requires coverage of the new area`() {
        val coverage = RadarTileCoverage()
        val children = listOf(RadarTileCoordinate(9, 10, 10), RadarTileCoordinate(9, 11, 11))
        val edge = RadarTileCoordinate(9, 12, 11)
        coverage.record(frame, RadarTileCoordinate(8, 5, 5))
        coverage.covers(frame, children) shouldBe true
        coverage.covers(frame, children + edge) shouldBe false
        coverage.covers("other", children) shouldBe false
        coverage.record(frame, edge)
        coverage.covers(frame, children + edge) shouldBe true
        coverage.retain(emptySet())
        coverage.covers(frame, children) shouldBe false
    }

    @Test
    fun `a viewport across the date line wraps to the first column`() {
        val bounds = mockk<VisibleBounds>()
        every { bounds.west } returns 179.0
        every { bounds.east } returns 181.0
        every { bounds.south } returns 1.0
        every { bounds.north } returns 2.0
        val center = Position(longitude = 179.9, latitude = 1.5)
        visibleRadarTiles(bounds, center, 3.0).map { it.x } shouldBe listOf(15, 0)
        nearbyRadarTiles(bounds, center, 3.0).take(4).all { it.zoom == 5 } shouldBe true
    }
}
