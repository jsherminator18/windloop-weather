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

    protected val windLabelHeight: Float
        get() = windLabelPaint.fontMetrics.run { bottom - top + context.dpToPx(2f) }

    protected fun drawWindLabel(canvas: Canvas, text: String?, top: Float, @ColorInt color: Int) {
        if (text.isNullOrEmpty()) return
        val paint = windLabelPaint
        paint.color = color
        paint.textScaleX = 1f
        val availableWidth = width - context.dpToPx(4f)
        val textWidth = paint.measureText(text)
        if (availableWidth > 0 && textWidth > availableWidth) {
            paint.textScaleX = availableWidth / textWidth
        }
        canvas.drawText(text, width / 2f, top - paint.fontMetrics.top, paint)
    }
}
