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

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import breezyweather.domain.location.model.Location
import dagger.hilt.android.AndroidEntryPoint
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetMaterialYouCompactCurrentProvider
import org.breezyweather.background.receiver.widget.WidgetMaterialYouForecastProvider
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.presenters.MaterialYouCurrentWidgetIMP
import org.breezyweather.remoteviews.presenters.MaterialYouForecastWidgetIMP
import org.breezyweather.remoteviews.presenters.buildMaterialYouForecastRemoteViews
import javax.inject.Inject

@AndroidEntryPoint
class MaterialYouWidgetConfigActivity : AbstractWidgetConfigActivity() {
    @Inject
    lateinit var locationRepository: LocationRepository

    @Inject
    lateinit var weatherRepository: WeatherRepository

    private var location: Location? = null
    private var isCompact = false
    private var isForecast = false
    override val configStoreName: String? = null

    override suspend fun initLocations() {
        val provider = widgetProvider?.className
        isCompact = provider == WidgetMaterialYouCompactCurrentProvider::class.java.name
        isForecast = provider == WidgetMaterialYouForecastProvider::class.java.name
        val firstLocation = locationRepository.getFirstLocation(withParameters = false)
        location = firstLocation?.copy(
            weather = weatherRepository.getWeatherByLocationId(
                firstLocation.formattedId,
                withDaily = true,
                withHourly = isForecast,
                withMinutely = false,
                withAlerts = false,
                withNormals = false
            )
        )
    }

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

    override val previewLayoutParams: FrameLayout.LayoutParams
        get() {
            val (width, height) = when {
                isCompact -> WidgetSize(152f, 64f)
                isForecast -> WidgetSize(256f, 280f)
                else -> WidgetSize(182f, 182f)
            }.let { it.widthPx to it.heightPx }
            return FrameLayout.LayoutParams(width, height, Gravity.CENTER)
        }

    override val remoteViews: RemoteViews
        get() {
            val appearance = WidgetAppearance(
                cardStyleValueNow ?: WidgetAppearance.MATERIAL_YOU,
                cardAlpha,
                textColorValueNow ?: "light"
            )
            return when {
                isCompact -> MaterialYouCurrentWidgetIMP.buildCompactRemoteViews(this, location, appearance)
                isForecast -> buildMaterialYouForecastRemoteViews(
                    this,
                    location,
                    R.layout.widget_material_you_forecast_4x3,
                    appearance
                )
                else -> MaterialYouCurrentWidgetIMP.buildSquareRemoteViews(
                    this,
                    location,
                    appearance,
                    WidgetSize(182f, 182f)
                )
            }
        }

    override fun updateWidgetView() {
        if (isForecast) {
            MaterialYouForecastWidgetIMP.updateWidgetView(this, location)
        } else {
            MaterialYouCurrentWidgetIMP.updateWidgetView(this, location)
        }
    }
}
