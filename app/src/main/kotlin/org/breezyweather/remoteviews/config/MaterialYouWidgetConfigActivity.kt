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
import org.breezyweather.background.receiver.widget.WidgetMaterialYouForecastProvider
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.presenters.MaterialYouCurrentWidgetIMP
import org.breezyweather.remoteviews.presenters.buildMaterialYouForecastRemoteViews

@AndroidEntryPoint
class MaterialYouWidgetConfigActivity : AbstractWidgetConfigActivity() {
    private val isForecast: Boolean
        get() = widgetProvider?.className == WidgetMaterialYouForecastProvider::class.java.name
    override val configStoreName: String? = null

    override fun initData() {
        super.initData()
        cardStyleValueNow = WidgetAppearance.MATERIAL_YOU
        cardStyles = cardStyles.take(2).toTypedArray()
        cardStyleValues = cardStyleValues.take(2).toTypedArray()
    }

    override fun initView() {
        super.initView()
        mCardStyleContainer?.visibility = View.VISIBLE
    }

    override val defaultPreviewSize: WidgetSize
        get() = if (isForecast) WidgetSize(290f, 240f) else WidgetSize(152f, 64f)

    internal override fun previewRenderer(size: WidgetSize, appearance: WidgetAppearance): () -> RemoteViews {
        val location = previewLocations.firstOrNull()
        return if (isForecast) {
            { buildMaterialYouForecastRemoteViews(this, location, size, appearance) }
        } else {
            { MaterialYouCurrentWidgetIMP.buildCompactRemoteViews(this, location, appearance, size) }
        }
    }
}
