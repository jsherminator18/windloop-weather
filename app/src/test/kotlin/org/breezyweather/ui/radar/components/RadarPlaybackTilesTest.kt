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
        playbackOrder(frames, "d") shouldBe listOf("d", "a", "b", "c")
        playbackOrder(emptyList(), null) shouldBe emptyList<String>()
    }

    @Test
    fun `a small pan reuses overlapping tiles but needs the newly visible tile`() {
        val coverage = RadarTileCoverage()
        coverage.retain(setOf(frame))
        val left = RadarTileCoordinate(9, 10, 10)
        val center = left.copy(x = 11)
        val right = left.copy(x = 12)
        coverage.record(frame, left)
        coverage.record(frame, center)
        coverage.covers(frame, listOf(left, center)) shouldBe true
        coverage.covers(frame, listOf(center, right)) shouldBe false
        coverage.record(frame, right.copy(zoom = 8))
        coverage.covers(frame, listOf(center, right)) shouldBe false
        coverage.record(frame, right)
        coverage.covers(frame, listOf(center, right)) shouldBe true
        coverage.covers("other", listOf(center, right)) shouldBe false
        coverage.retain(emptySet())
        coverage.record(frame, center)
        coverage.retain(setOf(frame))
        coverage.covers(frame, listOf(center)) shouldBe false
    }

    @Test
    fun `a viewport with only failed tiles is unavailable and a success restores coverage`() {
        val coverage = RadarTileCoverage()
        coverage.retain(setOf(frame))
        val tile = RadarTileCoordinate(8, 75, 96)
        val other = tile.copy(y = 97)
        coverage.record(frame, tile)
        coverage.recordFailure(frame, tile)
        coverage.hasFailed(frame, listOf(tile)) shouldBe true
        coverage.hasFailed(frame, listOf(other)) shouldBe false
        coverage.covers(frame, listOf(tile)) shouldBe false
        coverage.record(frame, tile)
        coverage.hasFailed(frame, listOf(tile)) shouldBe false
        coverage.covers(frame, listOf(tile)) shouldBe true
    }

    @Test
    fun `a partly failed frame is shown once its remaining tiles settle`() {
        val coverage = RadarTileCoverage()
        coverage.retain(setOf(frame))
        val tiles = List(3) { RadarTileCoordinate(8, 75 + it, 96) }
        coverage.recordFailure(frame, tiles[0])
        coverage.record(frame, tiles[1])
        coverage.covers(frame, tiles) shouldBe false
        coverage.hasFailed(frame, tiles) shouldBe false
        coverage.record(frame, tiles[2])
        coverage.covers(frame, tiles) shouldBe true
        coverage.hasFailed(frame, tiles) shouldBe false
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
    fun `three consecutive observations start playback but a pending next frame holds playback`() {
        val frames = (1L..5L).map { RadarUrl(Date(it), it.toString()) }
        val timeline = RadarTimelineState(frames, 6L)
        timeline.togglePlayback()
        val ready = mutableSetOf("5", "1", "3")
        val failures = mutableSetOf<String>()
        val isReady: (RadarUrl) -> Boolean = { it.url in ready }
        val hasFailed: (RadarUrl) -> Boolean = { it.url in failures }

        timeline.hasPlaybackBuffer(isReady, hasFailed) shouldBe false
        ready += "2"
        timeline.hasPlaybackBuffer(isReady, hasFailed) shouldBe true
        timeline.advanceBuffered(0)
        timeline.nextBufferedIndex(isReady, hasFailed) shouldBe 1
        ready -= "2"
        timeline.nextBufferedIndex(isReady, hasFailed) shouldBe null
        failures += "2"
        timeline.nextBufferedIndex(isReady, hasFailed) shouldBe 2
        failures.clear()
        ready += "2"
        timeline.nextBufferedIndex(isReady, hasFailed) shouldBe 1
    }

    @Test
    fun `two observation loops can buffer and wrap`() {
        val frames = (1L..2L).map { RadarUrl(Date(it), it.toString()) }
        val timeline = RadarTimelineState(frames, 3L)
        timeline.togglePlayback()
        timeline.hasPlaybackBuffer({ true }, { false }) shouldBe true
        timeline.nextBufferedIndex({ true }, { false }) shouldBe 0
        timeline.hasPlaybackBuffer({ it.url == "2" }, { it.url == "1" }) shouldBe false
    }

    @Test
    fun `a full buffer always has a next frame to play`() {
        val frames = (1L..4L).map { RadarUrl(Date(it), it.toString()) }
        // Try every combination of ready, failed and pending frames at every position.
        for (index in frames.indices) {
            for (states in 0 until 81) {
                val state = frames.withIndex().associate { (i, frame) ->
                    frame to states / listOf(1, 3, 9, 27)[i] % 3
                }
                val timeline = RadarTimelineState(frames, 5L)
                timeline.togglePlayback()
                timeline.advanceBuffered(index)
                if (timeline.hasPlaybackBuffer({ state[it] == 1 }, { state[it] == 2 })) {
                    (timeline.nextBufferedIndex({ state[it] == 1 }, { state[it] == 2 }) != null) shouldBe true
                }
            }
        }
    }

    @Test
    fun `zooming in past the tile limit reuses the closest supported tiles`() {
        val bounds = mockk<VisibleBounds>()
        every { bounds.west } returns -90.01
        every { bounds.east } returns -89.99
        every { bounds.south } returns 39.99
        every { bounds.north } returns 40.01
        val center = Position(longitude = -90.0, latitude = 40.0)
        val tiles = visibleRadarTiles(bounds, center, 9.0)
        tiles.all { it.zoom == MAX_RADAR_TILE_ZOOM } shouldBe true
        visibleRadarTiles(bounds, center, 14.0) shouldBe tiles
        nearbyRadarTiles(bounds, center, 14.0).all { it.zoom == MAX_RADAR_TILE_ZOOM } shouldBe true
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
