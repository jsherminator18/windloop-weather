/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.ui.details.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Moves the list as one graphics layer during overscroll so the charts do not need a stretch effect.
 */
internal class DetailsOverscrollEffect(
    private val scope: CoroutineScope,
    private val maxOffset: Float,
) : OverscrollEffect {
    override val node = object : Modifier.Node() {}
    var offset by mutableFloatStateOf(0f)
        private set

    override val isInProgress: Boolean get() = offset != 0f
    private var release: Job? = null

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source != NestedScrollSource.UserInput || delta.y == 0f) return performScroll(delta)
        release?.cancel()

        // Pull back to the edge before scrolling in the opposite direction.
        val unwind = if (delta.y * offset < 0f) {
            minOf(abs(delta.y), abs(offset) / PULL_FACTOR) * delta.y.sign
        } else {
            0f
        }
        val distance = (abs(offset) - abs(unwind) * PULL_FACTOR).coerceAtLeast(0f)
        offset = distance * offset.sign
        val scrollDelta = delta - Offset(0f, unwind)
        val consumed = performScroll(scrollDelta)
        val remainder = scrollDelta.y - consumed.y
        if (remainder != 0f) {
            val room = maxOffset - abs(offset)
            val pull = abs(remainder) * PULL_FACTOR
            // Increase resistance as the list moves away from its resting position.
            offset += remainder.sign * room * (pull / (maxOffset + pull))
        }
        return Offset(consumed.x, delta.y)
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        release?.cancel()
        val remainingY = velocity.y - performFling(velocity).y
        if (offset == 0f && remainingY == 0f) return
        // An existing pull settles directly. A fling into the edge gets a small nudge.
        val releaseVelocity = if (offset == 0f) {
            (remainingY * 0.15f).coerceIn(-maxOffset * 16f, maxOffset * 16f)
        } else {
            0f
        }
        release = scope.launch {
            animate(
                initialValue = offset,
                targetValue = 0f,
                initialVelocity = releaseVelocity,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { value, _ -> offset = value }
            offset = 0f
        }
    }

    private companion object {
        const val PULL_FACTOR = 0.4f
    }
}
