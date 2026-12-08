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

package org.breezyweather.ui.main.adapters.main

import android.animation.Animator
import android.annotation.SuppressLint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.common.options.appearance.CardDisplay
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.hasMinutelyPrecipitation
import org.breezyweather.domain.weather.model.validAirQuality
import org.breezyweather.ui.main.MainActivity
import org.breezyweather.ui.main.adapters.main.holder.AbstractMainCardViewHolder
import org.breezyweather.ui.main.adapters.main.holder.AbstractMainViewHolder
import org.breezyweather.ui.main.adapters.main.holder.AirQualityViewHolder
import org.breezyweather.ui.main.adapters.main.holder.AlertViewHolder
import org.breezyweather.ui.main.adapters.main.holder.ClockViewHolder
import org.breezyweather.ui.main.adapters.main.holder.DailyViewHolder
import org.breezyweather.ui.main.adapters.main.holder.FooterViewHolder
import org.breezyweather.ui.main.adapters.main.holder.HeaderViewHolder
import org.breezyweather.ui.main.adapters.main.holder.HourlyViewHolder
import org.breezyweather.ui.main.adapters.main.holder.HumidityViewHolder
import org.breezyweather.ui.main.adapters.main.holder.MoonViewHolder
import org.breezyweather.ui.main.adapters.main.holder.PollenViewHolder
import org.breezyweather.ui.main.adapters.main.holder.PrecipitationNowcastViewHolder
import org.breezyweather.ui.main.adapters.main.holder.PrecipitationViewHolder
import org.breezyweather.ui.main.adapters.main.holder.PressureViewHolder
import org.breezyweather.ui.main.adapters.main.holder.RadarViewHolder
import org.breezyweather.ui.main.adapters.main.holder.SunViewHolder
import org.breezyweather.ui.main.adapters.main.holder.UvViewHolder
import org.breezyweather.ui.main.adapters.main.holder.VisibilityViewHolder
import org.breezyweather.ui.main.adapters.main.holder.WindViewHolder
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.resource.providers.ResourceProvider
import org.breezyweather.ui.theme.weatherView.WeatherView
import java.util.Calendar
import java.util.Date

class MainAdapter(
    activity: MainActivity,
    host: RecyclerView,
    weatherView: WeatherView,
    location: Location?,
    provider: ResourceProvider,
    listAnimationEnabled: Boolean,
    itemAnimationEnabled: Boolean,
) : RecyclerView.Adapter<AbstractMainViewHolder?>() {
    private lateinit var mActivity: MainActivity
    private var mHost: RecyclerView? = null
    private var mWeatherView: WeatherView? = null
    private var mLocation: Location? = null
    private var mProvider: ResourceProvider? = null
    private val mViewTypeList: MutableList<Int> = mutableListOf()
    private val enteredViewTypes = mutableSetOf<Int>()
    private var mPendingAnimatorList = mutableListOf<Animator>()
    private var mHeaderCurrentTemperatureTextHeight = 0
    private var mListAnimationEnabled = false
    private var mItemAnimationEnabled = false
    private var forecastContentVersion = Any()
    private var selectedDailyTab: String? = null
    private var selectedHourlyTab: String? = null
    private var refreshingOnAppOpen = false
    private val radarRefreshCount = mutableIntStateOf(0)
    private val listScrolling = mutableStateOf(false)

    fun setListScrolling(scrolling: Boolean) {
        listScrolling.value = scrolling
    }

    init {
        update(activity, host, weatherView, location, provider, listAnimationEnabled, itemAnimationEnabled)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun update(
        activity: MainActivity,
        host: RecyclerView,
        weatherView: WeatherView,
        location: Location?,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ): Boolean {
        val updatingInPlace = location != null && mLocation?.formattedId == location.formattedId &&
            mViewTypeList.isNotEmpty()
        val previousViewTypes = if (updatingInPlace) mViewTypeList.toList() else emptyList()
        val previousLocation = mLocation
        val presentationChanged = mProvider !== provider ||
            mListAnimationEnabled != listAnimationEnabled || mItemAnimationEnabled != itemAnimationEnabled
        mActivity = activity
        mHost = host
        mWeatherView = weatherView
        mLocation = location
        forecastContentVersion = Any()
        mProvider = provider
        mViewTypeList.clear()
        if (!updatingInPlace) {
            enteredViewTypes.clear()
            mPendingAnimatorList = mutableListOf()
        }
        mHeaderCurrentTemperatureTextHeight = -1
        mListAnimationEnabled = listAnimationEnabled
        mItemAnimationEnabled = itemAnimationEnabled
        val cardDisplayList = SettingsManager.getInstance(activity).cardDisplayList
        if (location != null && location.weather == null && CardDisplay.CARD_RADAR in cardDisplayList) {
            mViewTypeList.add(ViewType.RADAR)
            mViewTypeList.add(ViewType.FOOTER)
        }
        location?.weather?.let { weather ->
            mViewTypeList.add(ViewType.HEADER)
            if (location.weather?.alertList?.any { it.endDate == null || it.endDate!!.time > Date().time } == true) {
                mViewTypeList.add(ViewType.ALERT)
            }
            for (c in cardDisplayList) {
                if (c === CardDisplay.CARD_NOWCAST &&
                    (!weather.hasMinutelyPrecipitation || weather.minutelyForecast.size < 3)
                ) {
                    continue
                }
                if (c === CardDisplay.CARD_DAILY_FORECAST && weather.dailyForecast.isEmpty()) {
                    continue
                }
                if (c === CardDisplay.CARD_HOURLY_FORECAST && weather.nextHourlyForecast.isEmpty()) {
                    continue
                }
                if (c === CardDisplay.CARD_PRECIPITATION) {
                    val cal = Date().toCalendarWithTimeZone(location.timeZone)
                    val currentHour = cal[Calendar.HOUR_OF_DAY]
                    val precipitation = if (currentHour < 5) {
                        weather.todayIndex?.let { todayIndex ->
                            weather.dailyForecast.getOrElse(todayIndex.minus(1)) { null }?.night?.precipitation
                        }
                    } else if (currentHour < 17) {
                        weather.today?.day?.precipitation
                    } else {
                        weather.today?.night?.precipitation
                    }
                    if (precipitation?.total == null) {
                        continue
                    }
                }
                if (c === CardDisplay.CARD_WIND && weather.current?.wind?.isValid != true) {
                    continue
                }
                if (c === CardDisplay.CARD_AIR_QUALITY && weather.validAirQuality == null) {
                    continue
                }
                if (c === CardDisplay.CARD_HUMIDITY && weather.current?.relativeHumidity == null) {
                    continue
                }
                if (c === CardDisplay.CARD_VISIBILITY && weather.current?.visibility == null) {
                    continue
                }
                if (c === CardDisplay.CARD_PRESSURE && weather.current?.pressure == null) {
                    continue
                }
                if (c === CardDisplay.CARD_SUN &&
                    (weather.dailyForecast.isEmpty() || weather.today?.sun == null)
                ) {
                    continue
                }
                if (c === CardDisplay.CARD_MOON &&
                    (weather.dailyForecast.isEmpty() || weather.today?.moon?.isValid != true)
                ) {
                    continue
                }
                mViewTypeList.add(getViewType(c))
            }
            mViewTypeList.add(ViewType.FOOTER)
        }
        if (updatingInPlace) {
            enteredViewTypes.retainAll(mViewTypeList.toSet())
            val oldWeather = previousLocation?.weather
            val newWeather = location?.weather
            if (oldWeather != null && oldWeather.base.refreshTime != newWeather?.base?.refreshTime) {
                enteredViewTypes.addAll(mViewTypeList - previousViewTypes.toSet())
            }
            val samePlace = previousLocation?.latitude == location?.latitude &&
                previousLocation?.longitude == location?.longitude && previousLocation?.timeZone == location?.timeZone
            val sameTheme = ThemeManager.isLightTheme(activity, previousLocation) ==
                ThemeManager.isLightTheme(activity, location)
            val sameChartContext = samePlace && sameTheme && oldWeather?.normals == newWeather?.normals
            DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize(): Int = previousViewTypes.size

                override fun getNewListSize(): Int = mViewTypeList.size

                override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                    previousViewTypes[oldItemPosition] == mViewTypeList[newItemPosition]

                override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                    if (presentationChanged || previousLocation === location) return false
                    return when (mViewTypeList[newItemPosition]) {
                        ViewType.RADAR -> samePlace && sameTheme
                        ViewType.DAILY ->
                            sameChartContext &&
                                oldWeather?.dailyForecast == newWeather?.dailyForecast &&
                                oldWeather?.todayIndex == newWeather?.todayIndex &&
                                oldWeather?.hourlyForecast == newWeather?.hourlyForecast &&
                                oldWeather?.current?.dailyForecast == newWeather?.current?.dailyForecast
                        ViewType.HOURLY ->
                            sameChartContext &&
                                oldWeather?.nextHourlyForecast == newWeather?.nextHourlyForecast &&
                                oldWeather?.current?.hourlyForecast == newWeather?.current?.hourlyForecast
                        else -> false
                    }
                }

                // Rebind the existing holder without RecyclerView's change crossfade.
                override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any = WeatherChanged
            }).dispatchUpdatesTo(this)
        } else {
            notifyDataSetChanged()
        }
        return updatingInPlace
    }

    fun setRefreshingOnAppOpen(refreshing: Boolean) {
        if (refreshingOnAppOpen == refreshing) return
        refreshingOnAppOpen = refreshing
        val headerPosition = mViewTypeList.indexOf(ViewType.HEADER)
        if (headerPosition >= 0) notifyItemChanged(headerPosition, RefreshStatusChanged)
    }

    fun refreshRadar() {
        radarRefreshCount.intValue++
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AbstractMainViewHolder =
        if (viewType == ViewType.RADAR) {
            RadarViewHolder(parent, radarRefreshCount, listScrolling)
        } else {
            createWeatherHolder(parent, viewType)
                ?: FooterViewHolder(ComposeView(parent.context)) { mViewTypeList.mapNotNull(::getCardDisplay) }
        }

    override fun onBindViewHolder(holder: AbstractMainViewHolder, position: Int) {
        mLocation?.let {
            val shouldAnimate = getItemViewType(position) !in enteredViewTypes
            if (holder is AbstractMainCardViewHolder) {
                if (holder is DailyViewHolder || holder is HourlyViewHolder) {
                    holder.onBindView(
                        mActivity,
                        mLocation!!,
                        mProvider!!,
                        mListAnimationEnabled && shouldAnimate,
                        mItemAnimationEnabled && shouldAnimate,
                        if (holder is HourlyViewHolder) selectedHourlyTab else selectedDailyTab,
                        forecastContentVersion,
                        if (holder is HourlyViewHolder) {
                            { tab -> selectedHourlyTab = tab }
                        } else {
                            { tab -> selectedDailyTab = tab }
                        }
                    )
                } else {
                    holder.onBindView(
                        mActivity,
                        mLocation!!,
                        mProvider!!,
                        mListAnimationEnabled && shouldAnimate,
                        mItemAnimationEnabled && shouldAnimate
                    )
                }
            } else {
                holder.onBindView(
                    mActivity,
                    mLocation!!,
                    mProvider!!,
                    mListAnimationEnabled && shouldAnimate,
                    mItemAnimationEnabled && shouldAnimate
                )
            }
            if (holder is HeaderViewHolder) holder.setRefreshing(refreshingOnAppOpen)
            postEnterScreenCheck(holder)
        }
    }

    private fun postEnterScreenCheck(holder: AbstractMainViewHolder) {
        val host = mHost ?: return
        host.post {
            if (holder.itemView.isAttachedToWindow && holder.itemView.parent === host) {
                checkEnterScreen(host, holder)
            }
        }
    }

    private object WeatherChanged

    private object RefreshStatusChanged

    private object ChartThresholdsChanged

    fun refreshChartThresholds() {
        mViewTypeList.forEachIndexed { position, viewType ->
            when (viewType) {
                ViewType.DAILY, ViewType.HOURLY, ViewType.PRECIPITATION_NOWCAST ->
                    notifyItemChanged(position, ChartThresholdsChanged)
            }
        }
    }

    override fun onBindViewHolder(holder: AbstractMainViewHolder, position: Int, payloads: MutableList<Any>) {
        if (holder is HeaderViewHolder && payloads.isNotEmpty() && payloads.all { it === RefreshStatusChanged }) {
            holder.setRefreshing(refreshingOnAppOpen)
            return
        }
        if (payloads.isNotEmpty() && payloads.all { it === ChartThresholdsChanged }) {
            when (holder) {
                is DailyViewHolder -> {
                    holder.refreshChartThresholds()
                    return
                }
                is HourlyViewHolder -> {
                    holder.refreshChartThresholds()
                    return
                }
            }
        }
        if (payloads.any { it === WeatherChanged }) {
            holder.bindRefreshedContent { onBindViewHolder(holder, position) }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    override fun onViewRecycled(holder: AbstractMainViewHolder) {
        holder.onRecycleView()
    }

    override fun onViewAttachedToWindow(holder: AbstractMainViewHolder) {
        postEnterScreenCheck(holder)
    }

    override fun onViewDetachedFromWindow(holder: AbstractMainViewHolder) {
        holder.leaveViewport()
    }

    override fun getItemCount() = mViewTypeList.size

    override fun getItemViewType(position: Int) = mViewTypeList[position]

    fun onScroll(scrolledVertically: Boolean = false) {
        val host = mHost ?: return
        for (index in 0 until host.childCount) {
            val holder = host.getChildViewHolder(host.getChildAt(index)) as? AbstractMainViewHolder ?: continue
            checkEnterScreen(host, holder, scrolledVertically)
        }
    }

    private fun checkEnterScreen(
        host: RecyclerView,
        holder: AbstractMainViewHolder,
        scrolledVertically: Boolean = false,
    ) {
        val position = holder.bindingAdapterPosition
        if (holder.bindingAdapter !== this || position !in mViewTypeList.indices) return
        val viewType = getItemViewType(position)
        val flinging = host.scrollState == RecyclerView.SCROLL_STATE_SETTLING
        val hasEntered = viewType in enteredViewTypes
        if (holder.checkEnterScreen(
                host,
                mPendingAnimatorList,
                listAnimationEnabled = mListAnimationEnabled && !hasEntered,
                flinging = flinging,
                fadeOnReturn = mListAnimationEnabled && hasEntered && scrolledVertically &&
                    host.scrollState != RecyclerView.SCROLL_STATE_IDLE &&
                    getCardDisplay(viewType) != null
            )
        ) {
            enteredViewTypes.add(viewType)
        }
    }

    private fun isDraggable(position: Int): Boolean {
        return when (mViewTypeList.getOrNull(position)) {
            null, ViewType.HEADER, ViewType.ALERT, ViewType.FOOTER, ViewType.PRECIPITATION_NOWCAST -> false
            else -> true
        }
    }

    fun onItemMove(fromPosition: Int, toPosition: Int): Boolean {
        val fromCard = getCardDisplay(getItemViewType(fromPosition))
        val toCard = getCardDisplay(getItemViewType(toPosition))

        if (fromCard == null || toCard == null) {
            // LogHelper.log(msg = "[Main screen Drag & Drop] No matching cards")
            return false
        }

        val cardDisplayList = SettingsManager.getInstance(mActivity).cardDisplayList.toMutableList()
        val fromCardPosition = cardDisplayList.indexOf(fromCard)
        val toCardPosition = cardDisplayList.indexOf(toCard)

        if (fromCardPosition == -1 || toCardPosition == -1) {
            // LogHelper.log(msg = "[Main screen Drag & Drop] Can’t find one of the two cards positions")
            return false
        }

        mViewTypeList.add(toPosition, mViewTypeList.removeAt(fromPosition))
        notifyItemMoved(fromPosition, toPosition)

        // LogHelper.log(msg = "[Main screen Drag & Drop] Before: ${CardDisplay.toValue(cardDisplayList)}")
        cardDisplayList.add(toCardPosition, cardDisplayList.removeAt(fromCardPosition))
        // LogHelper.log(msg = "[Main screen Drag & Drop] After: ${CardDisplay.toValue(cardDisplayList)}")
        SettingsManager.getInstance(mActivity).cardDisplayList = cardDisplayList

        return true
    }

    private var blockedDragHolder: RecyclerView.ViewHolder? = null

    fun attachDragHandling(recyclerView: RecyclerView) {
        recyclerView.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    val card = rv.findChildViewUnder(event.x, event.y)
                    val holder = card?.let(rv::getChildViewHolder)
                    val titleId = when (holder) {
                        is DailyViewHolder -> R.id.daily_block_title
                        is HourlyViewHolder -> R.id.hourly_block_title
                        else -> null
                    }
                    // Only the forecast header starts a drag. The tabs and chart keep their gestures.
                    val title = titleId?.let { holder?.itemView?.findViewById<View>(it) }
                    blockedDragHolder = title?.let {
                        val bounds = Rect(0, 0, it.width, it.height)
                        rv.offsetDescendantRectToMyCoords(it, bounds)
                        holder.takeIf { event.y >= bounds.bottom }
                    }
                }
                return false
            }
        })
        itemTouchHelper.attachToRecyclerView(recyclerView)
    }

    private val itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.Callback() {
        override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
            if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                (viewHolder as? AbstractMainViewHolder)?.cancelEnterAnimation()
            }
            super.onSelectedChanged(viewHolder, actionState)
        }

        override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
            return makeMovementFlags(
                if (viewHolder != blockedDragHolder && isDraggable(viewHolder.bindingAdapterPosition)) {
                    ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
                } else {
                    0
                },
                0
            )
        }

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean {
            val fromPosition = viewHolder.bindingAdapterPosition
            val toPosition = target.bindingAdapterPosition
            if (!isDraggable(fromPosition) || !isDraggable(toPosition)) {
                return false
            }

            return onItemMove(fromPosition, toPosition)
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}
    })

    companion object {
        internal fun createWeatherHolder(parent: ViewGroup, viewType: Int): AbstractMainViewHolder? =
            when (viewType) {
                ViewType.HEADER -> HeaderViewHolder(parent)
                ViewType.ALERT -> AlertViewHolder(parent)
                ViewType.PRECIPITATION_NOWCAST -> PrecipitationNowcastViewHolder(parent)
                ViewType.DAILY -> DailyViewHolder(parent)
                ViewType.HOURLY -> HourlyViewHolder(parent)
                ViewType.PRECIPITATION -> PrecipitationViewHolder(parent)
                ViewType.WIND -> WindViewHolder(parent)
                ViewType.HUMIDITY -> HumidityViewHolder(parent)
                ViewType.UV -> UvViewHolder(parent)
                ViewType.AIR_QUALITY -> AirQualityViewHolder(parent)
                ViewType.POLLEN -> PollenViewHolder(parent)
                ViewType.VISIBILITY -> VisibilityViewHolder(parent)
                ViewType.PRESSURE -> PressureViewHolder(parent)
                ViewType.SUN -> SunViewHolder(parent)
                ViewType.MOON -> MoonViewHolder(parent)
                ViewType.CLOCK -> ClockViewHolder(parent)
                else -> null
            }

        internal fun getViewType(cardDisplay: CardDisplay): Int = when (cardDisplay) {
            CardDisplay.CARD_RADAR -> ViewType.RADAR
            CardDisplay.CARD_NOWCAST -> ViewType.PRECIPITATION_NOWCAST
            CardDisplay.CARD_DAILY_FORECAST -> ViewType.DAILY
            CardDisplay.CARD_HOURLY_FORECAST -> ViewType.HOURLY
            CardDisplay.CARD_PRECIPITATION -> ViewType.PRECIPITATION
            CardDisplay.CARD_WIND -> ViewType.WIND
            CardDisplay.CARD_AIR_QUALITY -> ViewType.AIR_QUALITY
            CardDisplay.CARD_POLLEN -> ViewType.POLLEN
            CardDisplay.CARD_HUMIDITY -> ViewType.HUMIDITY
            CardDisplay.CARD_UV -> ViewType.UV
            CardDisplay.CARD_VISIBILITY -> ViewType.VISIBILITY
            CardDisplay.CARD_PRESSURE -> ViewType.PRESSURE
            CardDisplay.CARD_SUN -> ViewType.SUN
            CardDisplay.CARD_MOON -> ViewType.MOON
            CardDisplay.CARD_CLOCK -> ViewType.CLOCK
        }

        private fun getCardDisplay(viewType: Int): CardDisplay? = when (viewType) {
            ViewType.RADAR -> CardDisplay.CARD_RADAR
            ViewType.PRECIPITATION_NOWCAST -> CardDisplay.CARD_NOWCAST
            ViewType.DAILY -> CardDisplay.CARD_DAILY_FORECAST
            ViewType.HOURLY -> CardDisplay.CARD_HOURLY_FORECAST
            ViewType.PRECIPITATION -> CardDisplay.CARD_PRECIPITATION
            ViewType.WIND -> CardDisplay.CARD_WIND
            ViewType.AIR_QUALITY -> CardDisplay.CARD_AIR_QUALITY
            ViewType.POLLEN -> CardDisplay.CARD_POLLEN
            ViewType.HUMIDITY -> CardDisplay.CARD_HUMIDITY
            ViewType.UV -> CardDisplay.CARD_UV
            ViewType.VISIBILITY -> CardDisplay.CARD_VISIBILITY
            ViewType.PRESSURE -> CardDisplay.CARD_PRESSURE
            ViewType.SUN -> CardDisplay.CARD_SUN
            ViewType.MOON -> CardDisplay.CARD_MOON
            ViewType.CLOCK -> CardDisplay.CARD_CLOCK
            else -> null
        }
    }
}
