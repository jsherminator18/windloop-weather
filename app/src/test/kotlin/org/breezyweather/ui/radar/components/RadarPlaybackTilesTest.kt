package org.breezyweather.ui.radar.components

import breezyweather.domain.radar.model.RadarUrl
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.maplibre.compose.util.VisibleBounds
import org.maplibre.spatialk.geojson.Position
import java.util.Date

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
    fun `only exact tiles delivered for this viewport and frame count`() {
        val coverage = RadarTileCoverage()
        coverage.retain(setOf(frame))
        val generation = coverage.generation
        val children = listOf(RadarTileCoordinate(9, 10, 10), RadarTileCoordinate(9, 11, 11))
        coverage.record(frame, RadarTileCoordinate(8, 5, 5), generation)
        coverage.covers(frame, children) shouldBe false
        coverage.record(frame, children.first(), generation)
        coverage.covers(frame, children) shouldBe false
        coverage.record(frame, children.last(), generation)
        coverage.covers(frame, children) shouldBe true
        coverage.covers(frame, emptyList()) shouldBe false
        coverage.covers("other", children) shouldBe false
        val beforeRemoval = coverage.generation
        coverage.retain(emptySet())
        coverage.retain(setOf(frame))
        children.forEach { coverage.record(frame, it, beforeRemoval) }
        coverage.covers(frame, children) shouldBe false
    }

    @Test
    fun `a failed visible tile overrides renderer completion until a successful retry`() {
        val coverage = RadarTileCoverage()
        coverage.retain(setOf(frame))
        val tile = RadarTileCoordinate(8, 75, 96)
        val other = tile.copy(y = 97)
        val generation = coverage.generation
        coverage.record(frame, tile, generation)
        coverage.recordFailure(frame, tile, generation)
        coverage.covers(frame, listOf(tile), rendered = true) shouldBe false
        coverage.covers(frame, listOf(tile)) shouldBe false
        coverage.covers(frame, listOf(other), rendered = true) shouldBe true
        coverage.record(frame, tile, generation)
        coverage.covers(frame, listOf(tile)) shouldBe true
        coverage.hasFailures shouldBe false
        coverage.retain(emptySet())
        coverage.recordFailure(frame, tile, generation)
        coverage.hasFailures shouldBe false
    }

    @Test
    fun `the sharp loop requires exact tiles for every frame in the current viewport`() {
        val coverage = RadarTileCoverage()
        val next = frame.replace("/123/", "/456/")
        val frames = listOf(frame, next)
        val visible = listOf(RadarTileCoordinate(9, 10, 10), RadarTileCoordinate(9, 11, 10))
        coverage.retain(frames.toSet())
        val generation = coverage.generation
        frames.forEach { coverage.record(it, RadarTileCoordinate(8, 5, 5), generation) }
        coverage.coversLoop(frames, visible) shouldBe false
        visible.forEach { coverage.record(frame, it, generation) }
        coverage.record(next, visible.first(), generation)
        coverage.coversLoop(frames, visible) shouldBe false
        coverage.record(next, visible.last(), generation)
        coverage.coversLoop(frames, visible) shouldBe true
        coverage.coversLoop(frames, listOf(RadarTileCoordinate(9, 12, 10))) shouldBe false
        coverage.recordFailure(next, visible.last(), generation)
        coverage.coversLoop(frames, visible) shouldBe false
    }

    @Test
    fun `playback excludes forecasts and future observations and preserves paused time`() {
        val frames = listOf(
            RadarUrl(Date(4), "forecast", isNowcast = true),
            RadarUrl(Date(5), "future"),
            RadarUrl(Date(3), "latest"),
            RadarUrl(Date(1), "oldest"),
            RadarUrl(Date(3), "duplicate")
        )
        val timeline = RadarTimelineState(frames, 4L)
        timeline.playbackFrames.map { it.url } shouldBe listOf("oldest", "latest")
        timeline.seek(0f)
        timeline.togglePlayback()
        timeline.advance { true }
        timeline.frame?.url shouldBe "latest"
        timeline.togglePlayback()
        timeline.frame?.url shouldBe "oldest"
    }

    @Test
    fun `a response with the wrong tile dimensions or a missing PNG end is rejected`() {
        val image = java.nio.ByteBuffer.allocate(80)
        image.putLong(0x89504E470D0A1A0AuL.toLong()).putInt(13).putInt(0x49484452)
        image.putInt(256).putInt(256)
        image.putLong(72, 0x49454E44AE426082L)
        isRadarPng(image.array().copyOf(77)) shouldBe false
        image.putInt(16, 512)
        isRadarPng(image.array()) shouldBe false
        isRadarPng("Server unavailable".toByteArray()) shouldBe false
    }

    @Test
    fun `startup requires adjacent observations and recovery skips at most one`() {
        val frames = (1L..5L).map { RadarUrl(Date(it), it.toString()) }
        val timeline = RadarTimelineState(frames, 6L)
        timeline.togglePlayback()
        timeline.hasReadyPair { it.url in listOf("5", "2") } shouldBe false
        timeline.hasReadyPair { it.url in listOf("5", "1") } shouldBe true
        timeline.recoverPair { it.url in listOf("5", "3", "4") }
        timeline.index shouldBe 4
        timeline.recoverPair { it.url in listOf("5", "2", "3") }
        timeline.index shouldBe 1
        timeline.recoverPair { it.url in listOf("3", "4") }
        timeline.index shouldBe 2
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
        visibleRadarTiles(bounds, center, 3.0, tileSize = 512).let { coarse ->
            coarse.map { it.x } shouldBe listOf(7, 0)
            coarse.map { it.zoom }.distinct() shouldBe listOf(3)
        }
        nearbyRadarTiles(bounds, center, 3.0).take(4).all { it.zoom == 5 } shouldBe true
    }
}
