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
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.SparseArray
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.appcompat.content.res.AppCompatResources
import org.breezyweather.R
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.getTypefaceFromTextAppearance
import org.breezyweather.domain.weather.model.WindTrendLabel
import org.breezyweather.ui.common.widgets.trend.chart.AbsChartItemView
import kotlin.math.roundToInt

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
    private val windArrows = SparseArray<Drawable>()

    protected val windLabelHeight: Float
        get() = windLabelPaint.fontMetrics.run { bottom - top + context.dpToPx(2f) }

    internal fun drawWindLabel(canvas: Canvas, label: WindTrendLabel?, top: Float, @ColorInt color: Int) {
        if (label == null || label == WindTrendLabel.Empty) return
        val availableWidth = width - context.dpToPx(4f)
        if (availableWidth <= 0f) return

        val arrow = label.arrowRes?.let { id ->
            windArrows[id] ?: AppCompatResources.getDrawable(context, id)?.mutate()?.also { windArrows.put(id, it) }
        }
        val speed = label.speed.orEmpty()
        val paint = windLabelPaint
        paint.color = color
        paint.textScaleX = 1f

        val iconSize = if (arrow != null) minOf(paint.textSize * 1.28f, availableWidth) else 0f
        val gap = if (arrow != null && speed.isNotEmpty()) minOf(context.dpToPx(2f), availableWidth - iconSize) else 0f
        val speedWidth = paint.measureText(speed)
        val fittedSpeedWidth = minOf(speedWidth, availableWidth - iconSize - gap)
        val startToEnd = if (layoutDirection == LAYOUT_DIRECTION_RTL) -1f else 1f
        val center = width / 2f
        val metrics = paint.fontMetrics
        val baseline = top - metrics.top

        if (arrow != null) {
            val iconX = center - startToEnd * (gap + fittedSpeedWidth) / 2f
            val iconY = baseline + (metrics.ascent + metrics.descent) / 2f
            val left = (iconX - iconSize / 2f).roundToInt()
            val iconTop = (iconY - iconSize / 2f).roundToInt()
            val size = iconSize.roundToInt()
            arrow.setTint(color)
            arrow.setBounds(left, iconTop, left + size, iconTop + size)
            arrow.draw(canvas)
        }

        if (fittedSpeedWidth > 0f) {
            paint.textScaleX = fittedSpeedWidth / speedWidth
            val speedX = center + startToEnd * (iconSize + gap) / 2f
            canvas.drawText(speed, speedX, baseline, paint)
        }
    }
}
