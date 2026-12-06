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
import android.graphics.Color
import android.graphics.Paint
import androidx.annotation.ColorInt
import androidx.annotation.Size
import androidx.core.graphics.withTranslation
import org.breezyweather.ui.theme.weatherView.materialWeatherView.MaterialWeatherView.WeatherAnimationImplementor
import kotlin.math.sin

/**
 * Clear day implementor.
 */
class SunImplementor(
    @Size(2) canvasSizes: IntArray,
    animate: Boolean,
    darkMode: Boolean,
    sparseClouds: Boolean = false,
) : WeatherAnimationImplementor() {
    private val mAnimate = animate
    private val mPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
        color = if (darkMode) Color.BLACK else Color.WHITE
    }
    private val mAngles = FloatArray(3)
    private val cloudPaint = if (sparseClouds) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkMode) Color.rgb(191, 179, 201) else Color.rgb(255, 241, 229)
        }
    } else {
        null
    }
    private var cloudElapsed = 0L
    private val mUnitSizes: FloatArray = floatArrayOf(
        (0.5 * 0.47 * canvasSizes[0]).toFloat(),
        (1.7794 * 0.5 * 0.47 * canvasSizes[0]).toFloat(),
        (3.0594 * 0.5 * 0.47 * canvasSizes[0]).toFloat()
    )

    override fun updateData(
        @Size(2) canvasSizes: IntArray,
        interval: Long,
        rotation2D: Float,
        rotation3D: Float,
    ) {
        if (mAnimate && cloudPaint != null) cloudElapsed = (cloudElapsed + interval) % CLOUD_DRIFT_PERIOD_MS
        for (i in mAngles.indices) {
            mAngles[i] = ((mAngles[i] + 90.0 / (3000 + 1000 * i) * interval) % 90).toFloat()
        }
    }

    override fun draw(
        @Size(2) canvasSizes: IntArray,
        canvas: Canvas,
        scrollRate: Float,
        rotation2D: Float,
        rotation3D: Float,
    ) {
        if (scrollRate < 1) {
            val deltaX = (sin(rotation2D * Math.PI / 180.0) * 0.3 * canvasSizes[0]).toFloat()
            val deltaY = (sin(rotation3D * Math.PI / 180.0) * -0.3 * canvasSizes[0]).toFloat()
            canvas.withTranslation(canvasSizes[0] + deltaX, (SUN_POSITION * canvasSizes[0] + deltaY).toFloat()) {
                SUN_ALPHAS.forEachIndexed { index, alpha ->
                    mPaint.alpha = ((1 - scrollRate) * 255 * alpha).toInt()
                    rotate(mAngles[index])
                    for (i in 0..3) {
                        drawRect(
                            -mUnitSizes[index],
                            -mUnitSizes[index],
                            mUnitSizes[index],
                            mUnitSizes[index],
                            mPaint
                        )
                        rotate(22.5f)
                    }
                    rotate(-90 - mAngles[index])
                }
            }
            cloudPaint?.let { paint ->
                val width = canvasSizes[0].toFloat()
                val drift = sin(2 * Math.PI * cloudElapsed / CLOUD_DRIFT_PERIOD_MS).toFloat()
                val x = (0.12f * drift) * width
                paint.alpha = (43 * (1 - scrollRate)).toInt()
                canvas.drawOval(-0.23f * width + x, 0.14f * width, 0.28f * width + x, 0.30f * width, paint)
                paint.alpha = (29 * (1 - scrollRate)).toInt()
                canvas.drawOval(-0.09f * width - x, 0.25f * width, 0.31f * width - x, 0.36f * width, paint)
            }
        }
    }

    companion object {
        const val SUN_POSITION = 0.5 // Old: 0.0333. Moved lower to avoid overlap with top icons
        const val SMALL_SUN_ALPHA = 0.16
        const val MEDIUM_SUN_ALPHA = 0.08
        const val LARGE_SUN_ALPHA = 0.04
        private val SUN_ALPHAS = doubleArrayOf(SMALL_SUN_ALPHA, MEDIUM_SUN_ALPHA, LARGE_SUN_ALPHA)
        private const val CLOUD_DRIFT_PERIOD_MS = 14_000L

        @get:ColorInt
        val themeColor: Int
            get() = Color.rgb(253, 188, 76)
    }
}
