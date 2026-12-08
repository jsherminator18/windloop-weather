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

package org.breezyweather.remoteviews.trend

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import org.breezyweather.R
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.getTypefaceFromTextAppearance
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.temperature.Temperature.Companion.deciCelsius
import org.breezyweather.unit.temperature.TemperatureUnit

/**
 * Trend linear layout.
 */
class TrendLinearLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : LinearLayout(context, attrs, defStyle) {
    private val mPaint = Paint().apply {
        isAntiAlias = true
        strokeCap = Paint.Cap.ROUND
    }
    private var mHistoryTemps: Array<Float> = emptyArray()
    private var mHistoryTempYs: Array<Float> = emptyArray()
    private var mHighestTemp: Float? = null
    private var mLowestTemp: Float? = null
    private var temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS

    private var mKeyLineVisibility: Boolean = false

    @ColorInt
    private var mLineColor = 0

    @ColorInt
    private var mTextColor = 0
    private var chartLineSize = 1f
    private var textSize = 12f
    private var marginText = 2f

    init {
        setWillNotDraw(false)
        mPaint.setTypeface(getContext().getTypefaceFromTextAppearance(R.style.subtitle_text))
        mPaint.textSize = textSize
        setColor(true)
        textSize = getContext().dpToPx(textSize.toInt().toFloat())
        chartLineSize = getContext().dpToPx(chartLineSize.toInt().toFloat())
        marginText = getContext().dpToPx(marginText.toInt().toFloat())
    }

    public override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mHistoryTemps.isEmpty()) return
        computeCoordinates()
        if (mHistoryTempYs.isEmpty()) return
        if (!mKeyLineVisibility) return

        mPaint.style = Paint.Style.STROKE
        mPaint.strokeWidth = chartLineSize
        mPaint.color = mLineColor
        canvas.drawLine(
            paddingLeft.toFloat(),
            mHistoryTempYs[0],
            (measuredWidth - paddingRight).toFloat(),
            mHistoryTempYs[0],
            mPaint
        )
        canvas.drawLine(
            paddingLeft.toFloat(),
            mHistoryTempYs[1],
            (measuredWidth - paddingRight).toFloat(),
            mHistoryTempYs[1],
            mPaint
        )

        mPaint.style = Paint.Style.FILL
        mPaint.textSize = textSize
        mPaint.textAlign = Paint.Align.LEFT
        mPaint.color = mTextColor
        canvas.drawText(
            mHistoryTemps[0].toDouble().deciCelsius.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            ),
            paddingLeft + 2 * marginText,
            mHistoryTempYs[0] - mPaint.fontMetrics.bottom - marginText,
            mPaint
        )
        canvas.drawText(
            mHistoryTemps[1].toDouble().deciCelsius.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            ),
            paddingLeft + 2 * marginText,
            mHistoryTempYs[1] - mPaint.fontMetrics.top + marginText,
            mPaint
        )
        mPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            context.getString(R.string.temperature_normal_short),
            measuredWidth - paddingRight - 2 * marginText,
            mHistoryTempYs[0] - mPaint.fontMetrics.bottom - marginText,
            mPaint
        )
        canvas.drawText(
            context.getString(R.string.temperature_normal_short),
            measuredWidth - paddingRight - 2 * marginText,
            mHistoryTempYs[1] - mPaint.fontMetrics.top + marginText,
            mPaint
        )
    }

    fun setColor(lightTheme: Boolean) {
        if (lightTheme) {
            mLineColor = ColorUtils.setAlphaComponent(Color.BLACK, (255 * 0.075).toInt())
            mTextColor = ColorUtils.setAlphaComponent(
                ContextCompat.getColor(context, R.color.colorTextDark2nd),
                (255 * 0.65).toInt()
            )
        } else {
            mLineColor = ColorUtils.setAlphaComponent(Color.WHITE, (255 * 0.15).toInt())
            mTextColor = ColorUtils.setAlphaComponent(
                ContextCompat.getColor(context, R.color.colorTextLight2nd),
                (255 * 0.65).toInt()
            )
        }
    }

    fun setData(
        historyTemps: Array<Float>,
        highestTemp: Float,
        lowestTemp: Float,
        unit: TemperatureUnit,
    ) {
        mHistoryTemps = historyTemps
        mHighestTemp = highestTemp
        mLowestTemp = lowestTemp
        temperatureUnit = unit
        invalidate()
    }

    private fun computeCoordinates() {
        val trend = (getChildAt(0) as? WidgetItemView)?.trendItemView
        val highest = mHighestTemp
        val lowest = mLowestTemp
        mHistoryTempYs = if (trend != null && highest != null && lowest != null && highest > lowest) {
            val top = trend.top + trend.marginTop
            val bottom = trend.bottom - trend.marginBottom
            mHistoryTemps.map { bottom - (bottom - top) * (it - lowest) / (highest - lowest) }.toTypedArray()
        } else {
            emptyArray()
        }
    }

    fun setKeyLineVisibility(visibility: Boolean) {
        mKeyLineVisibility = visibility
        invalidate()
    }
}
