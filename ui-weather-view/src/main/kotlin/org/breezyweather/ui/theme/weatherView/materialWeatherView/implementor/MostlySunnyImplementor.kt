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

package org.breezyweather.ui.theme.weatherView.materialWeatherView.implementor

import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.withRotation
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import org.breezyweather.ui.theme.weatherView.materialWeatherView.MaterialWeatherView.WeatherAnimationImplementor
import kotlin.math.sin

internal class MostlySunnyImplementor(
    private val animate: Boolean,
    darkMode: Boolean,
) : WeatherAnimationImplementor() {
    private val sunlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (darkMode) 0xFFE9AB82.toInt() else 0xFFFFE2AB.toInt()
    }
    private val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (darkMode) 0xFFB9C5E3.toInt() else 0xFFE8F2FF.toInt()
    }
    private var elapsed = 0L

    override val preferredFrameRate: Int = FRAME_RATE_LOW

    override fun updateData(canvasSizes: IntArray, interval: Long, rotation2D: Float, rotation3D: Float) {
        if (animate) elapsed = (elapsed + interval) % DRIFT_PERIOD_MS
    }

    override fun draw(canvasSizes: IntArray, canvas: Canvas, scrollRate: Float, rotation2D: Float, rotation3D: Float) {
        val opacity = (1f - scrollRate).coerceIn(0f, 1f)
        val width = canvasSizes[0].toFloat()
        if (opacity == 0f || width <= 0f) return

        val phase = 2 * Math.PI * elapsed / DRIFT_PERIOD_MS
        val drift = sin(phase).toFloat()
        val tiltX = 0.055f * sin(Math.toRadians(rotation2D.toDouble())).toFloat()
        val tiltY = -0.045f * sin(Math.toRadians(rotation3D.toDouble())).toFloat()

        canvas.withScale(width, width) {
            // Use the same translucent facets as the clear-day artwork.
            withTranslation(0.91f + tiltX, 0.24f + tiltY) {
                sunlight.alpha = (24 * opacity).toInt()
                withRotation(14f + 7f * drift) {
                    drawRect(-0.37f, -0.37f, 0.37f, 0.37f, sunlight)
                }
                withRotation(36.5f + 7f * drift) {
                    drawRect(-0.37f, -0.37f, 0.37f, 0.37f, sunlight)
                }
                sunlight.alpha = (43 * opacity).toInt()
                withRotation(26f - 5f * drift) {
                    drawRect(-0.21f, -0.21f, 0.21f, 0.21f, sunlight)
                }
            }

            // The offset ovals echo the overcast layers while leaving more open sky.
            withTranslation(tiltX - 0.10f * drift, tiltY) {
                cloud.alpha = (36 * opacity).toInt()
                drawOval(0.27f, -0.06f, 0.94f, 0.20f, cloud)
            }
            withTranslation(tiltX + 0.14f * drift, tiltY + 0.025f * drift) {
                cloud.alpha = (64 * opacity).toInt()
                drawOval(-0.38f, 0.17f, 0.56f, 0.46f, cloud)
                cloud.alpha = (44 * opacity).toInt()
                drawOval(-0.13f, 0.27f, 0.73f, 0.49f, cloud)
            }
        }
    }

    private companion object {
        const val DRIFT_PERIOD_MS = 18_000L
    }
}
