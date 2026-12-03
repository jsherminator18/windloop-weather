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

package org.breezyweather.ui.common.widgets.trend.item

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.ViewGroup
import androidx.annotation.ColorInt
import org.breezyweather.R
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.getTypefaceFromTextAppearance
import org.breezyweather.ui.common.widgets.trend.chart.AbsChartItemView

abstract class AbsTrendItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr, defStyleRes) {
    abstract var chartItemView: AbsChartItemView?
    abstract val chartTop: Int
    abstract val chartBottom: Int

    private val windLabelPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = resources.getDimension(R.dimen.subtitle_text_size)
            typeface = context.getTypefaceFromTextAppearance(R.style.subtitle_text)
        }
    }
    private val windArrowPaint by lazy {
        Paint(windLabelPaint).apply {
            textAlign = Paint.Align.LEFT
            textSize *= 0.82f
        }
    }
    private val windArrowBounds = Rect()
    private val windRingPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = context.dpToPx(1f)
        }
    }

    protected val windLabelHeight: Float
        get() = windLabelPaint.fontMetrics.run { bottom - top + context.dpToPx(2f) }

    protected fun drawWindLabel(canvas: Canvas, text: String?, top: Float, @ColorInt color: Int) {
        if (text.isNullOrEmpty()) return
        val availableWidth = width - context.dpToPx(4f)
        if (availableWidth <= 0f) return

        // Forecast wind labels start with a Unicode arrow when a direction is available.
        val hasArrow = text.first() in '\u2190'..'\u2199' || text.first() == '\u27F3'
        val speed = if (hasArrow) text.substringAfter(' ', "") else text
        val paint = windLabelPaint
        paint.color = color
        paint.textScaleX = 1f

        val diameter = if (hasArrow) minOf(paint.textSize * 1.18f, availableWidth) else 0f
        val gap = if (hasArrow && speed.isNotEmpty()) minOf(context.dpToPx(3f), availableWidth - diameter) else 0f
        val speedWidth = paint.measureText(speed)
        val fittedSpeedWidth = minOf(speedWidth, availableWidth - diameter - gap)
        val startToEnd = if (layoutDirection == LAYOUT_DIRECTION_RTL) -1f else 1f
        val center = width / 2f

        if (hasArrow) {
            val arrowX = center - startToEnd * (gap + fittedSpeedWidth) / 2f
            val metrics = paint.fontMetrics
            val arrowY = top - metrics.top + (metrics.ascent + metrics.descent) / 2f
            windRingPaint.color = color
            windRingPaint.alpha = Color.alpha(color) * 3 / 4
            val radius = (diameter - windRingPaint.strokeWidth) / 2f
            if (radius > 0f) canvas.drawCircle(arrowX, arrowY, radius, windRingPaint)

            windArrowPaint.color = color
            windArrowPaint.getTextBounds(text, 0, 1, windArrowBounds)
            canvas.drawText(
                text,
                0,
                1,
                arrowX - windArrowBounds.exactCenterX(),
                arrowY - windArrowBounds.exactCenterY(),
                windArrowPaint
            )
        }

        if (fittedSpeedWidth > 0f) {
            paint.textScaleX = fittedSpeedWidth / speedWidth
            val speedX = center + startToEnd * (diameter + gap) / 2f
            canvas.drawText(speed, speedX, top - paint.fontMetrics.top, paint)
        }
    }
}
