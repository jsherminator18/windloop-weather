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
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.Size
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import org.breezyweather.ui.theme.weatherView.materialWeatherView.MaterialWeatherView.WeatherAnimationImplementor
import kotlin.math.sin

internal class SkyLayersImplementor(
    kind: Kind,
    private val animate: Boolean,
    lightSky: Boolean,
) : WeatherAnimationImplementor() {
    enum class Kind { FOG, HAZE, OVERCAST }

    private data class Layer(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val opacity: Int,
        val drift: Float,
    )

    private val layers = when (kind) {
        Kind.FOG -> listOf(
            Layer(-0.43f, 0.22f, 1.22f, 0.45f, 70, 0.07f),
            Layer(-0.18f, 0.32f, 1.53f, 0.56f, 90, -0.09f),
            Layer(-0.55f, 0.43f, 1.17f, 0.71f, 106, 0.11f),
            Layer(-0.23f, 0.56f, 1.61f, 0.88f, 83, -0.08f)
        )
        Kind.HAZE -> listOf(
            Layer(-0.52f, 0.09f, 1.30f, 0.49f, 63, 0.024f),
            Layer(-0.24f, 0.24f, 1.62f, 0.80f, 68, -0.018f)
        )
        Kind.OVERCAST -> listOf(
            Layer(-0.61f, -0.14f, 0.97f, 0.32f, 59, 0.045f),
            Layer(0.24f, -0.16f, 1.58f, 0.30f, 55, -0.032f),
            Layer(-0.30f, -0.14f, 1.58f, 0.22f, 70, 0.031f),
            Layer(-0.56f, 0.09f, 0.74f, 0.30f, 49, -0.052f),
            Layer(0.28f, 0.12f, 1.52f, 0.33f, 45, 0.049f)
        )
    }
    private val layerColor = when (kind) {
        Kind.FOG -> if (lightSky) 0xFFDCE9FF.toInt() else 0xFFACC9DE.toInt()
        Kind.HAZE -> if (lightSky) 0xFFE6B478.toInt() else 0xFFD2A46F.toInt()
        Kind.OVERCAST -> if (lightSky) 0xFF8499AC.toInt() else 0xFF95A9BD.toInt()
    }
    private val layerPaints = layers.map { layer ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layerColor
            if (kind != Kind.OVERCAST) {
                // Feather the horizontal bands with a gradient. This needs no blur or offscreen layer.
                val transparent = layerColor and 0x00FFFFFF
                shader = LinearGradient(
                    0f, layer.top, 0f, layer.bottom,
                    intArrayOf(transparent, layerColor, transparent),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
    }
    private val glowPaint = if (kind == Kind.HAZE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val glowColor = if (lightSky) 0xFFFFEDD1.toInt() else 0xFFDBA56D.toInt()
            shader = RadialGradient(0.73f, 0.14f, 0.58f, glowColor, glowColor and 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
    } else {
        null
    }
    private var elapsed = 0L

    override val preferredFrameRate: Int = FRAME_RATE_LOW

    override fun updateData(canvasSizes: IntArray, interval: Long, rotation2D: Float, rotation3D: Float) {
        if (animate) elapsed = (elapsed + interval) % DRIFT_PERIOD_MS
    }

    override fun draw(
        @Size(2) canvasSizes: IntArray,
        canvas: Canvas,
        scrollRate: Float,
        rotation2D: Float,
        rotation3D: Float,
    ) {
        val opacity = (1f - scrollRate).coerceIn(0f, 1f)
        if (opacity == 0f || canvasSizes[0] <= 0 || canvasSizes[1] <= 0) return
        val drift = sin(2 * Math.PI * elapsed / DRIFT_PERIOD_MS).toFloat()
        val tiltX = 0.035f * sin(Math.toRadians(rotation2D.toDouble())).toFloat()
        val tiltY = -0.023f * sin(Math.toRadians(rotation3D.toDouble())).toFloat()

        canvas.withScale(canvasSizes[0].toFloat(), canvasSizes[1].toFloat()) {
            glowPaint?.let { paint ->
                paint.alpha = (96 * opacity).toInt()
                drawRect(0f, 0f, 1f, 1f, paint)
            }
            for (index in layers.indices) {
                val layer = layers[index]
                val paint = layerPaints[index]
                paint.alpha = (layer.opacity * opacity).toInt()
                withTranslation(tiltX + layer.drift * drift, tiltY) {
                    drawOval(layer.left, layer.top, layer.right, layer.bottom, paint)
                }
            }
        }
    }

    private companion object {
        const val DRIFT_PERIOD_MS = 48_000L
    }
}
