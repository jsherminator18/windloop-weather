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
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import org.breezyweather.ui.theme.weatherView.materialWeatherView.MaterialWeatherView.WeatherAnimationImplementor
import kotlin.math.sin

internal class MostlySunnyImplementor(
    private val animate: Boolean,
    darkMode: Boolean,
) : WeatherAnimationImplementor() {
    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (darkMode) 0xFFF1C49F.toInt() else 0xFFFFF1C9.toInt()
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val color = if (darkMode) 0xFFE9AA88.toInt() else 0xFFFFE7AC.toInt()
        shader = RadialGradient(0f, 0f, 0.34f, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
    }
    private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val top = if (darkMode) 0xFFE0D8E5.toInt() else 0xFFFFFCF5.toInt()
        val bottom = if (darkMode) 0xFF9399BE.toInt() else 0xFFCADAF0.toInt()
        shader = LinearGradient(0f, -0.19f, 0f, 0.02f, top, bottom, Shader.TileMode.CLAMP)
    }
    private val cloud = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-0.04f, -0.027f, 0.023f, -0.086f, 0.145f, -0.078f)
        cubicTo(0.20f, -0.155f, 0.34f, -0.20f, 0.45f, -0.126f)
        cubicTo(0.54f, -0.144f, 0.66f, -0.107f, 0.70f, -0.065f)
        cubicTo(0.83f, -0.075f, 0.94f, -0.035f, 0.89f, 0f)
        cubicTo(0.77f, 0.025f, 0.11f, 0.028f, 0f, 0f)
        close()
    }
    private var elapsed = 0L

    override val preferredFrameRate: Int = FRAME_RATE_LOW

    override fun updateData(canvasSizes: IntArray, interval: Long, rotation2D: Float, rotation3D: Float) {
        if (animate) elapsed = (elapsed + interval) % CLOUD_DRIFT_PERIOD_MS
    }

    override fun draw(canvasSizes: IntArray, canvas: Canvas, scrollRate: Float, rotation2D: Float, rotation3D: Float) {
        val opacity = (1f - scrollRate).coerceIn(0f, 1f)
        val width = canvasSizes[0].toFloat()
        if (opacity == 0f || width <= 0f) return
        val phase = 2 * Math.PI * elapsed / CLOUD_DRIFT_PERIOD_MS
        val drift = sin(phase).toFloat()
        val tiltX = 0.055f * sin(Math.toRadians(rotation2D.toDouble())).toFloat()
        val tiltY = -0.045f * sin(Math.toRadians(rotation3D.toDouble())).toFloat()

        canvas.withScale(width, width) {
            withTranslation(0.74f + tiltX, 0.36f + tiltY) {
                haloPaint.alpha = (156 * opacity).toInt()
                drawCircle(0f, 0f, 0.34f, haloPaint)
                sunPaint.alpha = (218 * opacity).toInt()
                drawCircle(0f, 0f, 0.135f, sunPaint)
            }
            cloudPaint.alpha = (102 * opacity).toInt()
            withTranslation(0.38f - 0.21f * drift + tiltX, 0.26f + tiltY) {
                withScale(0.68f, 0.63f) {
                    drawPath(cloud, cloudPaint)
                }
            }
            cloudPaint.alpha = (166 * opacity).toInt()
            withTranslation(-0.08f + 0.22f * drift + tiltX, 0.53f + tiltY) {
                drawPath(cloud, cloudPaint)
            }
        }
    }

    private companion object {
        const val CLOUD_DRIFT_PERIOD_MS = 14_000L
    }
}
