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
import android.graphics.Matrix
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
    enum class Kind(val driftPeriodMillis: Long) {
        FOG(17_000L),
        HAZE(12_000L),
        OVERCAST(19_000L),
    }

    private data class Layer(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val opacity: Int,
        val driftX: Float,
        val driftY: Float,
    )

    private val layers = when (kind) {
        Kind.FOG -> listOf(
            Layer(-0.43f, 0.18f, 1.22f, 0.40f, 78, 0.16f, 0.018f),
            Layer(-0.18f, 0.29f, 1.53f, 0.52f, 98, -0.21f, -0.025f),
            Layer(-0.55f, 0.41f, 1.17f, 0.68f, 106, 0.19f, 0.028f),
            Layer(-0.23f, 0.56f, 1.61f, 0.88f, 83, -0.14f, -0.019f)
        )
        Kind.HAZE -> listOf(
            Layer(-0.28f, 0.095f, 0.71f, 0.25f, 129, 0.24f, 0.018f),
            Layer(0.30f, 0.19f, 1.25f, 0.34f, 146, -0.29f, -0.025f),
            Layer(-0.09f, 0.27f, 0.88f, 0.43f, 110, 0.21f, 0.016f)
        )
        Kind.OVERCAST -> listOf(
            Layer(-0.61f, -0.14f, 0.97f, 0.32f, 59, 0.14f, 0.020f),
            Layer(0.24f, -0.16f, 1.58f, 0.30f, 55, -0.11f, -0.024f),
            Layer(-0.30f, -0.14f, 1.58f, 0.22f, 70, 0.10f, 0.019f),
            Layer(-0.56f, 0.09f, 0.74f, 0.30f, 49, -0.16f, -0.028f),
            Layer(0.28f, 0.12f, 1.52f, 0.33f, 45, 0.14f, 0.024f)
        )
    }
    private val layerColor = when (kind) {
        Kind.FOG -> if (lightSky) 0xFFDCE9FF.toInt() else 0xFFACC9DE.toInt()
        Kind.HAZE -> if (lightSky) 0xFFFFF0D8.toInt() else 0xFFCBB1AF.toInt()
        Kind.OVERCAST -> if (lightSky) 0xFF8499AC.toInt() else 0xFF95A9BD.toInt()
    }
    private val layerPaints = layers.map { layer ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layerColor
            val transparent = layerColor and 0x00FFFFFF
            shader = when (kind) {
                Kind.FOG -> LinearGradient(
                    0f,
                    layer.top,
                    0f,
                    layer.bottom,
                    intArrayOf(transparent, layerColor, transparent),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                Kind.HAZE -> RadialGradient(
                    0f,
                    0f,
                    1f,
                    intArrayOf(layerColor, layerColor, transparent),
                    floatArrayOf(0f, 0.28f, 1f),
                    Shader.TileMode.CLAMP
                ).apply {
                    // Soften the ends as well as the edges of each wisp.
                    setLocalMatrix(
                        Matrix().apply {
                            setScale((layer.right - layer.left) / 2f, (layer.bottom - layer.top) / 2f)
                            postTranslate((layer.left + layer.right) / 2f, (layer.top + layer.bottom) / 2f)
                        }
                    )
                }
                Kind.OVERCAST -> null
            }
        }
    }
    private val glowPaint = if (kind == Kind.HAZE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val glowColor = if (lightSky) 0xFFFFF2D6.toInt() else 0xFFEDC9BE.toInt()
            shader = RadialGradient(0.71f, 0.13f, 0.36f, glowColor, glowColor and 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
    } else {
        null
    }
    private val driftPeriodMillis = kind.driftPeriodMillis
    private var elapsed = 0L

    override val preferredFrameRate: Int = FRAME_RATE_LOW

    override fun updateData(canvasSizes: IntArray, interval: Long, rotation2D: Float, rotation3D: Float) {
        if (animate) elapsed = (elapsed + interval) % driftPeriodMillis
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
        val phase = 2 * Math.PI * elapsed / driftPeriodMillis
        val horizontalDrift = sin(phase).toFloat()
        val verticalDrift = sin(phase + VERTICAL_PHASE_OFFSET).toFloat() - sin(VERTICAL_PHASE_OFFSET).toFloat()
        val tiltX = 0.22f * sin(Math.toRadians(rotation2D.toDouble())).toFloat()
        val tiltY = -0.22f * canvasSizes[0] / canvasSizes[1] * sin(Math.toRadians(rotation3D.toDouble())).toFloat()

        canvas.withScale(canvasSizes[0].toFloat(), canvasSizes[1].toFloat()) {
            glowPaint?.let { paint ->
                paint.alpha = (154 * opacity).toInt()
                withTranslation(0.5f * tiltX + 0.10f * verticalDrift, 0.5f * tiltY + 0.025f * horizontalDrift) {
                    drawRect(-0.2f, -0.2f, 1.2f, 1.2f, paint)
                }
            }
            for (index in layers.indices) {
                val layer = layers[index]
                val paint = layerPaints[index]
                val depth = 0.7f + 0.1f * index
                paint.alpha = (layer.opacity * opacity).toInt()
                withTranslation(
                    depth * tiltX + layer.driftX * horizontalDrift,
                    depth * tiltY + layer.driftY * verticalDrift
                ) {
                    drawOval(layer.left, layer.top, layer.right, layer.bottom, paint)
                }
            }
        }
    }

    private companion object {
        const val VERTICAL_PHASE_OFFSET = 0.55
    }
}
