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

package org.breezyweather.remoteviews.config

import android.view.View
import android.widget.RemoteViews
import dagger.hilt.android.AndroidEntryPoint
import org.breezyweather.R
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetLayout
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.presenters.ClockDayVerticalWidgetIMP
import org.breezyweather.sources.SourceManager
import javax.inject.Inject

/**
 * Clock day vertical widget config activity.
 */
@AndroidEntryPoint
class ClockDayVerticalWidgetConfigActivity : AbstractWidgetConfigActivity() {
    @Inject
    lateinit var sourceManager: SourceManager

    override fun initView() {
        super.initView()
        mCardStyleContainer?.visibility = View.VISIBLE
        mCardAlphaContainer?.visibility = View.VISIBLE
        mHideSubtitleContainer?.visibility = View.VISIBLE
        mSubtitleDataContainer?.visibility = View.VISIBLE
        mTextColorContainer?.visibility = View.VISIBLE
        mClockFontContainer?.visibility = View.VISIBLE
    }

    override val defaultPreviewSize get() = WidgetLayout.CLOCK_VERTICAL.defaultSize

    internal override fun previewRenderer(size: WidgetSize, appearance: WidgetAppearance): () -> RemoteViews {
        val location = previewLocations.firstOrNull()
        val hideSubtitle = hideSubtitle
        val subtitle = subtitleDataValueNow
        val clockFont = clockFontValueNow
        return {
            ClockDayVerticalWidgetIMP.getRemoteViews(
                this,
                location,
                appearance.background,
                appearance.opacity,
                appearance.textColor,
                size,
                hideSubtitle,
                subtitle,
                clockFont,
                location?.let {
                    sourceManager.getPollenIndexSource((it.pollenSource ?: "").ifEmpty { it.forecastSource })
                }
            )
        }
    }

    override val configStoreName: String
        get() {
            return getString(R.string.sp_widget_clock_day_vertical_setting)
        }
}
