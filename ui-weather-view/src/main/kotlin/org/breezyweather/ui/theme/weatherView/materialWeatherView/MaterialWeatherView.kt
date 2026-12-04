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

package org.breezyweather.ui.theme.weatherView.materialWeatherView

import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.annotation.Size
import androidx.core.view.OneShotPreDrawListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import org.breezyweather.ui.theme.weatherView.WeatherView
import org.breezyweather.ui.theme.weatherView.WeatherView.WeatherKindRule
import kotlin.math.min

class MaterialWeatherView(
    context: Context,
) : ViewGroup(context), WeatherView {
    private var mCurrentView: MaterialPainterView? = null
    private var mPreviousView: MaterialPainterView? = null
    private var mSwitchPreDraw: OneShotPreDrawListener? = null

    @WeatherKindRule
    override var weatherKind = 0
        private set
    private var mDaytime = false
    private var mDarkMode = false
    private var mFirstCardMarginTop = 0
    private var mGravitySensorEnabled: Boolean = true
    private var mAnimate: Boolean = true
    private var listScrolling = false
    private var mDrawable: Boolean = false

    /**
     * This class is used to implement different kinds of weather animations.
     */
    abstract class WeatherAnimationImplementor {
        abstract fun updateData(
            @Size(2) canvasSizes: IntArray,
            interval: Long,
            rotation2D: Float,
            rotation3D: Float,
        )

        // return true if finish drawing.
        abstract fun draw(
            @Size(2) canvasSizes: IntArray,
            canvas: Canvas,
            scrollRate: Float,
            rotation2D: Float,
            rotation3D: Float,
        )

        /**
         * Lowest frame rate, in frames per second, at which the animation looks fluid in its current state.
         * Renderers that care about power consumption, such as the live wallpaper, use it to skip frames that
         * wouldn't make any visible difference (for example, clouds slowly growing and shrinking).
         * Read it after [updateData], as it depends on the current state of the animation.
         */
        open val preferredFrameRate: Int
            get() = FRAME_RATE_HIGH

        companion object {
            /** For fast moving elements, such as rain drops. */
            const val FRAME_RATE_HIGH = 60

            /** For elements moving by less than a pixel per frame at this rate, such as clouds or stars. */
            const val FRAME_RATE_LOW = 30
        }
    }

    abstract class RotateController {
        abstract fun updateRotation(rotation: Double, interval: Double)
        abstract val rotation: Double
    }

    init {
        setWeather(WeatherView.WEATHER_KIND_NULL, daytime = true, darkMode = false)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        // At what position will animations disappear
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.measure(
                MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY)
            )
        }
        val insets = ViewCompat.getRootWindowInsets(this)
        val i = insets?.getInsets(WindowInsetsCompat.Type.systemBars() + WindowInsetsCompat.Type.displayCutout())

        // TODO: Arbitrary value. If too high, will blink. See also #2241 for attempt at a more effective fix
        mFirstCardMarginTop = ((i?.top ?: 0) + 500) // 0.66
    }

    override fun onLayout(b: Boolean, i: Int, i1: Int, i2: Int, i3: Int) {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.layout(
                0,
                0,
                child.measuredWidth,
                child.measuredHeight
            )
        }
    }

    // interface.
    // weather view.
    override fun setWeather(
        @WeatherKindRule weatherKind: Int,
        daytime: Boolean,
        darkMode: Boolean,
    ) {
        // do nothing if weather not change.
        if (this.weatherKind == weatherKind && mDaytime == daytime && mDarkMode == darkMode) {
            return
        }

        // cache weather state.
        this.weatherKind = weatherKind
        mDaytime = daytime
        mDarkMode = darkMode

        finishWeatherSwitch()
        val outgoing = mCurrentView
        val scrollRate = outgoing?.scrollRate ?: 0f
        outgoing?.drawable = false

        // Reuse the hidden painter and put it above the fully opaque outgoing background.
        val incoming = mPreviousView?.apply {
            update(weatherKind, daytime, mGravitySensorEnabled, mAnimate)
            this.scrollRate = scrollRate
            drawable = mDrawable
        } ?: MaterialPainterView(
            context,
            weatherKind,
            daytime,
            mDrawable,
            scrollRate,
            mGravitySensorEnabled,
            mAnimate
        ).also(::addView)
        incoming.setListScrolling(listScrolling)
        mPreviousView = outgoing
        mCurrentView = incoming
        bringChildToFront(incoming)

        if (outgoing != null && isAttachedToWindow && isLaidOut) {
            incoming.alpha = 0f
            incoming.visibility = View.VISIBLE
            mSwitchPreDraw = incoming.doOnPreDraw {
                mSwitchPreDraw = null
                incoming.animate()
                    .alpha(1f)
                    .setDuration(SWITCH_ANIMATION_DURATION)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .withEndAction { outgoing.visibility = View.INVISIBLE }
                    .start()
            }
        } else {
            incoming.alpha = 1f
            incoming.visibility = View.VISIBLE
            outgoing?.visibility = View.INVISIBLE
        }
    }

    private fun finishWeatherSwitch() {
        mSwitchPreDraw?.removeListener()
        mSwitchPreDraw = null
        mCurrentView?.let {
            it.animate().cancel()
            it.alpha = 1f
        }
        mPreviousView?.visibility = View.INVISIBLE
    }

    override fun onDetachedFromWindow() {
        finishWeatherSwitch()
        super.onDetachedFromWindow()
    }

    override fun onScroll(scrollY: Int) {
        val scrollRate = min(1.0, 1.0 * scrollY / mFirstCardMarginTop).toFloat()
        mCurrentView?.let {
            it.scrollRate = scrollRate
        }
    }

    override fun setListScrolling(scrolling: Boolean) {
        if (listScrolling == scrolling) return
        listScrolling = scrolling
        mCurrentView?.setListScrolling(scrolling)
    }

    override fun setDrawable(drawable: Boolean) {
        if (mDrawable == drawable) {
            return
        }
        mDrawable = drawable
        mCurrentView?.let {
            it.drawable = drawable
        }
    }

    override fun setDoAnimate(animate: Boolean) {
        if (mAnimate == animate) return
        mAnimate = animate
        mCurrentView?.setAnimationEnabled(animate)
    }

    override fun setGravitySensorEnabled(enabled: Boolean) {
        if (mGravitySensorEnabled == enabled) return
        mGravitySensorEnabled = enabled
        mCurrentView?.setGravityEffectsEnabled(enabled)
    }

    companion object {
        private const val SWITCH_ANIMATION_DURATION: Long = 300
    }
}
