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

package org.breezyweather.ui.main.adapters.main.holder

import android.animation.Animator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import breezyweather.domain.location.model.Location
import org.breezyweather.BreezyWeather
import org.breezyweather.R
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getTemperatureRangeSummary
import org.breezyweather.domain.weather.model.overviewCondition
import org.breezyweather.ui.common.widgets.NumberAnimTextView
import org.breezyweather.ui.main.widgets.TextRelativeClock
import org.breezyweather.ui.theme.resource.providers.ResourceProvider
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.formatting.format
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

class HeaderViewHolder(parent: ViewGroup) : AbstractMainViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.container_main_header, parent, false)
) {
    private val timezoneText: TextView = itemView.findViewById(R.id.container_main_header_timezone)
    private val refreshStatusIcon: View = itemView.findViewById(R.id.refreshStatusIcon)
    private val refreshClockIcon: View = itemView.findViewById(R.id.refreshClockIcon)
    private val refreshWeatherProgress: View = itemView.findViewById(R.id.refreshWeatherProgress)
    private val refreshTimeText: TextRelativeClock = itemView.findViewById(R.id.refreshTimeText)
    private val mTemperatureContainer: RelativeLayout = itemView.findViewById(R.id.container_main_header_temperature)
    private val mTemperature: NumberAnimTextView = itemView.findViewById(R.id.container_main_header_temperature_value)
    private val mTemperatureUnitView: TextView = itemView.findViewById(R.id.container_main_header_temperature_unit)
    private val mWeatherText: TextView = itemView.findViewById(R.id.container_main_header_weather_condition_description)
    private val mFeelsLike: TextView = itemView.findViewById(R.id.container_main_header_feels_like)
    private val mTemperatureRange: TextView = itemView.findViewById(R.id.container_main_header_temperature_range)
    private var mTemperatureFrom = 0
    private var mTemperatureTo = 0

    @SuppressLint("SetTextI18n")
    override fun onBindView(
        context: Context,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        super.onBindView(context, location, provider, listAnimationEnabled, itemAnimationEnabled)

        if (forecastDay == null && BreezyWeather.instance.debugMode) {
            timezoneText.visibility = View.VISIBLE
            timezoneText.text = arrayOf(location.countryCode, location.timeZone.id).joinToString(
                context.getString(R.string.dot_separator)
            )
        }

        val weatherBase = location.weather?.base
        weatherBase?.refreshTime?.takeIf { forecastDay == null }?.let {
            refreshStatusIcon.visibility = View.VISIBLE
            refreshTimeText.visibility = View.VISIBLE
            refreshTimeText.maxLines = if (weatherBase.refreshIncomplete) 2 else 1
            refreshTimeText.setDate(it, weatherBase.refreshIncomplete)
        } ?: run {
            refreshStatusIcon.visibility = View.GONE
            refreshTimeText.visibility = View.GONE
        }

        setRefreshing(false)

        val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)
        val day = forecastDay
        val weatherText = if (day != null) {
            day.overviewCondition?.weatherText?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.chart_no_daily_data).takeIf { day.day == null && day.night == null }
        } else {
            location.weather?.current?.weatherText
        }
        val temperature = if (day != null) {
            day.day?.temperature?.takeIf { it.temperature != null } ?: day.night?.temperature
        } else {
            location.weather?.current?.temperature
        }
        if (!weatherText.isNullOrEmpty()) {
            mWeatherText.visibility = View.VISIBLE
            mWeatherText.text = weatherText
        } else {
            mWeatherText.visibility = View.GONE
        }
        temperature?.temperature?.let {
            mTemperatureContainer.visibility = View.VISIBLE
            mTemperatureContainer.contentDescription = it.formatMeasure(
                context,
                temperatureUnit,
                unitWidth = UnitWidth.LONG
            )
            mTemperatureFrom = mTemperatureTo
            mTemperatureTo = it.toDouble(temperatureUnit).roundToInt()
            mTemperature.isAnimEnabled = itemAnimationEnabled
            mTemperature.duration = (abs(mTemperatureTo - mTemperatureFrom) * 20.0)
                .coerceAtLeast(1000.0) // at least 1 second
                .coerceAtMost(2000.0) // no longer than 2 seconds
                .milliseconds
            mTemperatureUnitView.text = temperatureUnit.getNominativeUnit(context)
        } ?: run {
            mTemperatureContainer.visibility = View.GONE
        }
        val feelsLike = temperature?.feelsLikeTemperature
        val feelsLikeDiffers = feelsLike?.toDouble(temperatureUnit)?.roundToInt() !=
            temperature?.temperature?.toDouble(temperatureUnit)?.roundToInt()
        if (feelsLike != null && (day != null || feelsLikeDiffers)) {
            mFeelsLike.visibility = View.VISIBLE
            mFeelsLike.text = context.getString(
                R.string.temperature_feels_like_with_unit,
                feelsLike.formatMeasure(
                    context,
                    temperatureUnit,
                    valueWidth = UnitWidth.NARROW,
                    unitWidth = UnitWidth.NARROW
                )
            )
            mFeelsLike.contentDescription = context.getString(R.string.temperature_feels_like) +
                context.getString(R.string.colon_separator) +
                feelsLike.formatMeasure(
                    context,
                    temperatureUnit,
                    unitWidth = UnitWidth.LONG
                )
        } else if (day != null) {
            mFeelsLike.visibility = View.VISIBLE
            mFeelsLike.text = context.getString(R.string.temperature_feels_like_with_unit, "—")
            mFeelsLike.contentDescription = context.getString(R.string.temperature_feels_like_unavailable)
        } else {
            mFeelsLike.visibility = View.GONE
        }

        location.weather!!.getTemperatureRangeSummary(context, location, temperatureUnit, forecastDay)?.let {
            mTemperatureRange.visibility = View.VISIBLE
            mTemperatureRange.text = it.first
            mTemperatureRange.contentDescription = it.second
        } ?: run {
            mTemperatureRange.visibility = View.GONE
        }
    }

    internal fun setRefreshing(refreshing: Boolean) {
        refreshClockIcon.visibility = if (refreshing) View.INVISIBLE else View.VISIBLE
        refreshWeatherProgress.visibility = if (refreshing) View.VISIBLE else View.INVISIBLE
    }

    override fun getEnterAnimator(pendingAnimatorList: List<Animator>): Animator {
        val a: Animator = ObjectAnimator.ofFloat(itemView, "alpha", 0f, 1f)
        a.duration = 300
        a.startDelay = 100
        a.interpolator = FastOutSlowInInterpolator()
        return a
    }

    @SuppressLint("DefaultLocale")
    override fun onEnterScreen() {
        super.onEnterScreen()
        mTemperature.setNumberString(
            mTemperatureFrom.format(decimals = 0, locale = context.currentLocale),
            mTemperatureTo.format(decimals = 0, locale = context.currentLocale)
        )
    }
}
