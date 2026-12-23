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

package org.breezyweather.ui.details.components

import android.os.Parcelable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.compose.LocalActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Current
import breezyweather.domain.weather.model.Daily
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.density
import org.breezyweather.common.extensions.getBlocksPerRow
import org.breezyweather.common.extensions.isDarkMode
import org.breezyweather.common.extensions.isMotionReduced
import org.breezyweather.common.options.appearance.BackgroundAnimationMode
import org.breezyweather.common.options.appearance.CardDisplay
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.common.source.PollenIndexSource
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getHourlyForecastForDay
import org.breezyweather.domain.weather.model.overviewCondition
import org.breezyweather.ui.main.adapters.main.MainAdapter
import org.breezyweather.ui.main.adapters.main.ViewType
import org.breezyweather.ui.main.adapters.main.holder.AbstractMainCardViewHolder
import org.breezyweather.ui.main.adapters.main.holder.AbstractMainViewHolder
import org.breezyweather.ui.main.adapters.main.holder.HourlyViewHolder
import org.breezyweather.ui.main.adapters.main.holder.PollenViewHolder
import org.breezyweather.ui.main.fragments.HomeFragment.Companion.GRID_SPAN_COUNT
import org.breezyweather.ui.main.layouts.MainLayoutManager
import org.breezyweather.ui.main.widgets.FitTabletRecyclerView
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.ui.theme.weatherView.WeatherView
import org.breezyweather.ui.theme.weatherView.WeatherViewController

@Composable
internal fun DayForecastBackground(day: Daily, scrollOffset: () -> Int) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val settings = SettingsManager.getInstance(context)
    val weatherView = remember(context) {
        ThemeManager.getInstance(context).weatherThemeDelegate.getWeatherView(context)
    }
    val weatherKind = if (settings.mainScreenBackgroundEnabled) {
        val condition = day.overviewCondition
        WeatherViewController.getBackgroundKind(
            context,
            condition?.weatherCode,
            condition?.weatherText,
            // The daily average can include clouds outside the period described by the headline.
            cloudCover = null,
            daytime = condition != null && condition === day.day
        )
    } else {
        WeatherView.WEATHER_KIND_NULL
    }

    DisposableEffect(lifecycle, weatherView) {
        val observer = LifecycleEventObserver { owner, _ ->
            weatherView.setDrawable(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            weatherView.setDrawable(false)
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            (weatherView as View).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        update = {
            weatherView.setDoAnimate(
                when (settings.backgroundAnimationMode) {
                    BackgroundAnimationMode.SYSTEM -> !context.isMotionReduced
                    BackgroundAnimationMode.ENABLED -> true
                    BackgroundAnimationMode.DISABLED -> false
                }
            )
            weatherView.setGravitySensorEnabled(settings.isGravitySensorEnabled)
            weatherView.setWeather(weatherKind, daytime = true, darkMode = context.isDarkMode)
        }
    )

    // Follow the scroll position without recomposing the screen on every scroll event.
    val currentScrollOffset = rememberUpdatedState(scrollOffset)
    LaunchedEffect(weatherView) {
        snapshotFlow { currentScrollOffset.value() }.collect { offset ->
            (weatherView as View).doOnLayout { weatherView.onScroll(offset) }
        }
    }
}

@Composable
internal fun DayForecastTiles(
    location: Location,
    daily: Daily,
    pollenIndexSource: PollenIndexSource?,
    bottomPadding: Dp,
    savedLayout: Parcelable?,
    onSaveLayout: (Parcelable?) -> Unit,
    onScroll: (Int) -> Unit,
    onOpenChart: (DetailScreen) -> Unit,
) {
    val activity = LocalActivity.current as? BreezyActivity ?: return
    val paddingBottom = with(LocalDensity.current) { bottomPadding.roundToPx() }
    val openChart = rememberUpdatedState(onOpenChart)
    val reportScroll = rememberUpdatedState(onScroll)
    val forecastAdapter = remember(activity, location, daily, pollenIndexSource) {
        DayForecastAdapter(activity, location, daily, pollenIndexSource) { openChart.value(it) }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val recycler = FitTabletRecyclerView(context)
            recycler.apply {
                clipChildren = false
                clipToPadding = false
                layoutManager = MainLayoutManager(context, GRID_SPAN_COUNT).apply {
                    spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(position: Int): Int {
                            val adapter = recycler.adapter
                            val viewType = if (adapter != null && position in 0 until adapter.itemCount) {
                                adapter.getItemViewType(position)
                            } else {
                                ViewType.HEADER
                            }
                            return if (ViewType.isHalfSizeableBlock(viewType and UNAVAILABLE_TILE_FLAG.inv()) == true) {
                                GRID_SPAN_COUNT / context.getBlocksPerRow(width.toFloat() / context.density)
                            } else {
                                GRID_SPAN_COUNT
                            }
                        }
                    }
                }
                addOnScrollListener(object : RecyclerView.OnScrollListener() {
                    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                        reportScroll.value(recyclerView.computeVerticalScrollOffset())
                    }
                })
            }
        },
        onRelease = { view ->
            view.clearOnScrollListeners()
            view.stopScroll()
            onSaveLayout(view.layoutManager?.onSaveInstanceState())
            view.adapter = null
        },
        update = { view ->
            if (view.adapter != forecastAdapter) {
                view.adapter = forecastAdapter
                savedLayout?.let { view.layoutManager?.onRestoreInstanceState(it) }
            }
            view.updatePadding(bottom = paddingBottom)
        }
    )
}

private class DayForecastAdapter(
    private val activity: BreezyActivity,
    private val location: Location,
    private val daily: Daily,
    private val pollenIndexSource: PollenIndexSource?,
    private val onOpenChart: (DetailScreen) -> Unit,
) : RecyclerView.Adapter<AbstractMainViewHolder>() {

    private val provider = ResourcesProviderFactory.newInstance
    private val dayAsCurrent = location.withDayAsCurrent(daily)
    private val charts = DetailScreen.toDetailScreenList(location)
    private val tiles = SettingsManager.getInstance(activity).cardDisplayList.distinct().mapNotNull { card ->
        val available = when (card) {
            CardDisplay.CARD_HOURLY_FORECAST ->
                location.weather?.getHourlyForecastForDay(daily.date, location.timeZone)?.isNotEmpty() == true
            CardDisplay.CARD_PRECIPITATION -> listOfNotNull(daily.day, daily.night).any {
                it.precipitation?.total != null || it.precipitationProbability?.total != null
            }
            CardDisplay.CARD_WIND -> daily.day?.wind?.speed != null || daily.night?.wind?.speed != null
            CardDisplay.CARD_AIR_QUALITY -> daily.airQuality?.isIndexValid == true
            // These tiles already render their own unavailable state.
            CardDisplay.CARD_POLLEN, CardDisplay.CARD_UV -> true
            CardDisplay.CARD_HUMIDITY -> daily.relativeHumidity?.let {
                it.average != null || it.min != null || it.max != null
            } == true || daily.dewPoint?.average != null
            CardDisplay.CARD_VISIBILITY -> daily.visibility?.let {
                it.average != null || it.min != null || it.max != null
            } == true
            CardDisplay.CARD_PRESSURE -> daily.pressure?.let {
                it.average != null || it.min != null || it.max != null
            } == true
            CardDisplay.CARD_SUN -> daily.sun?.let {
                it.isValid || (it.riseDate == null && it.setDate == null) // Polar night
            } == true
            CardDisplay.CARD_MOON -> daily.moon?.isValid == true || daily.moonPhase?.isValid == true
            CardDisplay.CARD_RADAR, CardDisplay.CARD_NOWCAST, CardDisplay.CARD_DAILY_FORECAST, CardDisplay.CARD_CLOCK ->
                return@mapNotNull null
        }
        val viewType = MainAdapter.getViewType(card)
        if (available) viewType else viewType or UNAVAILABLE_TILE_FLAG
    }
    private var selectedHourlyTab: String? = null

    override fun getItemCount(): Int = tiles.size + 1

    override fun getItemViewType(position: Int): Int =
        if (position == 0) ViewType.HEADER else tiles[position - 1]

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AbstractMainViewHolder {
        val weatherType = viewType and UNAVAILABLE_TILE_FLAG.inv()
        val holder = requireNotNull(MainAdapter.createWeatherHolder(parent, weatherType))
        return if (viewType == weatherType) holder else UnavailableForecastViewHolder(holder.itemView, weatherType)
    }

    override fun onBindViewHolder(holder: AbstractMainViewHolder, position: Int) {
        holder.forecastDay = daily
        when (holder) {
            is HourlyViewHolder -> holder.onBindView(activity, location, provider, false, false, selectedHourlyTab) {
                selectedHourlyTab = it
            }
            is AbstractMainCardViewHolder -> {
                if (holder is PollenViewHolder) holder.forecastPollenIndexSource = pollenIndexSource
                val source = when (getItemViewType(position)) {
                    ViewType.WIND, ViewType.AIR_QUALITY, ViewType.UV, ViewType.HUMIDITY, ViewType.VISIBILITY,
                    ViewType.PRESSURE,
                    -> dayAsCurrent
                    else -> location
                }
                holder.onBindView(activity, source, provider, false, false)
            }
            else -> holder.onBindView(activity, location, provider, false, false)
        }

        if (holder is UnavailableForecastViewHolder) return

        val chart = when (getItemViewType(position)) {
            ViewType.HEADER -> DetailScreen.TAG_CONDITIONS
            ViewType.PRECIPITATION -> DetailScreen.TAG_PRECIPITATION
            ViewType.WIND -> DetailScreen.TAG_WIND
            ViewType.AIR_QUALITY -> DetailScreen.TAG_AIR_QUALITY
            ViewType.POLLEN -> DetailScreen.TAG_POLLEN
            ViewType.UV -> DetailScreen.TAG_UV_INDEX
            ViewType.HUMIDITY -> DetailScreen.TAG_HUMIDITY
            ViewType.VISIBILITY -> DetailScreen.TAG_VISIBILITY
            ViewType.PRESSURE -> DetailScreen.TAG_PRESSURE
            ViewType.SUN, ViewType.MOON -> DetailScreen.TAG_SUN_MOON
            else -> null
        }
        val action = chart?.takeIf { it in charts }?.let { View.OnClickListener { _ -> onOpenChart(it) } }
        holder.itemView.setOnClickListener(action)
        holder.itemView.isClickable = action != null
    }

    override fun onViewAttachedToWindow(holder: AbstractMainViewHolder) {
        holder.onEnterScreen()
    }

    override fun onViewRecycled(holder: AbstractMainViewHolder) {
        holder.onRecycleView()
    }
}

/**
 * Presents the readings of [day] as current conditions, so that the tiles showing a single current reading can be used
 * for any day without knowing about it.
 */
internal fun Location.withDayAsCurrent(day: Daily): Location = copy(
    weather = weather?.copy(
        current = Current(
            wind = listOfNotNull(day.day?.wind, day.night?.wind)
                .filter { it.speed != null }
                .maxByOrNull { it.speed!!.inCentimetersPerSecond },
            uV = day.uV,
            airQuality = day.airQuality,
            relativeHumidity = day.relativeHumidity?.let { it.average ?: it.min ?: it.max },
            dewPoint = day.dewPoint?.average,
            pressure = day.pressure?.let { it.average ?: it.min ?: it.max },
            visibility = day.visibility?.let { it.average ?: it.min ?: it.max }
        )
    )
)

private const val UNAVAILABLE_TILE_FLAG = 1 shl 8

// Keep the original card's shape, title, and sizing constraints while replacing its readings.
private class UnavailableForecastViewHolder(view: View, viewType: Int) : AbstractMainCardViewHolder(view) {
    init {
        val hourly = viewType == ViewType.HOURLY
        val title = itemView.findViewById<TextView>(if (hourly) R.id.hourly_block_title else R.id.title)
        val iconId = if (hourly) R.id.hourly_block_title_icon else R.id.title_icon
        val content = title.parent as ConstraintLayout
        val context = itemView.context
        if (viewType == ViewType.SUN || viewType == ViewType.MOON) {
            val isSun = viewType == ViewType.SUN
            title.setText(if (isSun) R.string.ephemeris_sun else R.string.ephemeris_moon)
            itemView.findViewById<ImageView>(iconId).setImageDrawable(
                AppCompatResources.getDrawable(
                    context,
                    if (isSun) R.drawable.weather_clear_day_mini_xml else R.drawable.weather_clear_night_mini_xml
                )
            )
        }

        content.children.forEach { child ->
            when (child.id) {
                title.id, iconId -> Unit
                R.id.hourly_block_subtitle, R.id.hourly_block_button_group -> child.visibility = View.GONE
                else -> child.visibility = View.INVISIBLE
            }
        }

        val unavailable = TextView(context).apply {
            setTextAppearance(R.style.content_text)
            setText(R.string.uv_index_unavailable)
            gravity = Gravity.CENTER
            val padding = resources.getDimensionPixelSize(R.dimen.small_margin)
            setPadding(padding, 0, padding, 0)
        }
        content.addView(
            unavailable,
            ConstraintLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                if (hourly) {
                    topToTop = R.id.hourly_block_trendRecyclerView
                    bottomToBottom = R.id.hourly_block_trendRecyclerView
                } else {
                    topToBottom = title.id
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                }
            }
        )
        itemView.contentDescription = title.text.toString() +
            context.getString(R.string.colon_separator) + unavailable.text
        itemView.isClickable = false
        itemView.isFocusable = true
        content.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
}
