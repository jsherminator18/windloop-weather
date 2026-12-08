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
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.presenters.HourlyTrendWidgetIMP

/**
 * Hourly trend widget config activity.
 */
@AndroidEntryPoint
class HourlyTrendWidgetConfigActivity : AbstractWidgetConfigActivity() {
    override fun initData() {
        super.initData()
        cardStyleValueNow = "auto"
    }

    override fun initView() {
        super.initView()
        mCardStyleContainer?.visibility = View.VISIBLE
        mCardAlphaContainer?.visibility = View.VISIBLE
        mTextColorContainer?.visibility = View.VISIBLE
        val labels = listOf(
            getString(R.string.settings_main_hourly_trends_title),
            getString(R.string.settings_main_daily_trends_title)
        )
        val row = findViewById<View>(R.id.widget_config_trend_mode)
        row.visibility = View.VISIBLE
        bindDropdown(row, getString(R.string.widget_trends), labels, if (dailyTrend) 1 else 0) { selection ->
            val daily = selection == 1
            if (dailyTrend != daily) {
                dailyTrend = daily
                updateHostView()
            }
        }
    }

    override val defaultPreviewSize get() = WidgetSize(250f, 72f)

    internal override fun previewRenderer(size: WidgetSize, appearance: WidgetAppearance): () -> RemoteViews {
        val location = previewLocations.firstOrNull()
        return {
            HourlyTrendWidgetIMP.getRemoteViews(
                this,
                location,
                size.widthPx,
                appearance.background,
                appearance.opacity,
                appearance.textColor,
                height = size.heightPx,
                daily = appearance.dailyTrend
            )
        }
    }

    override val configStoreName: String
        get() {
            return getString(R.string.sp_widget_hourly_trend_setting)
        }
}
