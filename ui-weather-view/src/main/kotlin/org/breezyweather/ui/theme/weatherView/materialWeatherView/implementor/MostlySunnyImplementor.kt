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
        color = if (darkMode) 0xFFF2BA85.toInt() else 0xFFFFF3D5.toInt()
    }
    private val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (darkMode) 0xFFB4BEDD.toInt() else 0xFFF3F6FF.toInt()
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
            // Keep the angular light prominent as clouds begin to appear.
            withTranslation(0.88f + tiltX, 0.40f + tiltY) {
                sunlight.alpha = (33 * opacity).toInt()
                withRotation(16f + 8f * drift) {
                    drawRect(-0.43f, -0.43f, 0.43f, 0.43f, sunlight)
                }
                withRotation(38.5f + 8f * drift) {
                    drawRect(-0.43f, -0.43f, 0.43f, 0.43f, sunlight)
                }
                sunlight.alpha = (64 * opacity).toInt()
                withRotation(27f - 6f * drift) {
                    drawRect(-0.24f, -0.24f, 0.24f, 0.24f, sunlight)
                }
            }

            // A single cloud bank drifts along the upper edge, leaving the sunlight exposed.
            withTranslation(tiltX + 0.105f * drift, tiltY - 0.018f * drift) {
                cloud.alpha = (51 * opacity).toInt()
                drawCircle(0.02f, 0.04f, 0.29f, cloud)
                cloud.alpha = (38 * opacity).toInt()
                drawCircle(0.25f, -0.01f, 0.24f, cloud)
            }
        }
    }

    private companion object {
        const val DRIFT_PERIOD_MS = 18_000L
    }
}
