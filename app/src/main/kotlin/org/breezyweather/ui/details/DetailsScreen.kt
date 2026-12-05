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

package org.breezyweather.ui.details

import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.getCalendarMonth
import org.breezyweather.common.extensions.getFormattedDate
import org.breezyweather.common.extensions.getFormattedDayOfTheMonth
import org.breezyweather.common.extensions.getFormattedFullDayAndMonth
import org.breezyweather.common.extensions.getFormattedMediumDayAndMonthInAdditionalCalendar
import org.breezyweather.common.extensions.getThemeColor
import org.breezyweather.common.extensions.getWeek
import org.breezyweather.common.extensions.isMotionReduced
import org.breezyweather.common.extensions.setSystemBarStyle
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import org.breezyweather.common.options.appearance.CalendarHelper
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.common.source.PollenIndexSource
import org.breezyweather.domain.weather.index.PollutantIndex
import org.breezyweather.domain.weather.model.getConcentration
import org.breezyweather.domain.weather.model.isToday
import org.breezyweather.ui.common.widgets.Material3Scaffold
import org.breezyweather.ui.common.widgets.insets.BWCenterAlignedTopAppBar
import org.breezyweather.ui.details.components.DayForecastBackground
import org.breezyweather.ui.details.components.DayForecastTiles
import org.breezyweather.ui.details.components.DetailsAirQuality
import org.breezyweather.ui.details.components.DetailsCloudCover
import org.breezyweather.ui.details.components.DetailsConditions
import org.breezyweather.ui.details.components.DetailsHumidity
import org.breezyweather.ui.details.components.DetailsPollen
import org.breezyweather.ui.details.components.DetailsPrecipitation
import org.breezyweather.ui.details.components.DetailsPressure
import org.breezyweather.ui.details.components.DetailsSunMoon
import org.breezyweather.ui.details.components.DetailsUV
import org.breezyweather.ui.details.components.DetailsVisibility
import org.breezyweather.ui.details.components.DetailsWind
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import java.util.Calendar
import java.util.Date

@Composable
internal fun DailyWeatherScreen(
    onBackPressed: () -> Unit,
    startInOverview: Boolean = false,
    detailsViewModel: DetailsViewModel = viewModel(),
) {
    val detailsUiState by detailsViewModel.uiState.collectAsState()
    var showOverview by rememberSaveable { mutableStateOf(startInOverview) }
    var showPrecipitationChance by rememberSaveable { mutableStateOf(true) }
    var showDewPoint by rememberSaveable { mutableStateOf(false) }
    val goBack = {
        if (startInOverview && !showOverview) showOverview = true else onBackPressed()
    }
    BackHandler(enabled = startInOverview && !showOverview, onBack = goBack)

    val context = LocalContext.current
    val activity = LocalActivity.current

    val isLightTheme = ThemeManager.isLightTheme(context, detailsUiState.location)
    LaunchedEffect(detailsUiState.location, isLightTheme) {
        // re-setting the status bar color once the location is fetched
        if (detailsUiState.location != null && activity != null) {
            if (startInOverview) (activity as? BreezyActivity)?.updateLocalNightMode(isLightTheme)
            activity.window.setSystemBarStyle(isLightTheme)
        }
    }

    BreezyWeatherTheme(!isLightTheme) {
        val location = detailsUiState.location
        val days = location?.weather?.dailyForecast.orEmpty()
        val pagerState = if (days.isNotEmpty()) {
            rememberPagerState(initialPage = detailsUiState.initialIndex.coerceIn(days.indices)) { days.size }
        } else {
            null
        }
        val settledPage = pagerState?.settledPage?.coerceIn(days.indices) ?: 0
        val overviewDay = days.getOrNull(settledPage)?.takeIf { showOverview }
        val forecastTextColor = overviewDay?.let {
            Color(context.getThemeColor(com.google.android.material.R.attr.colorSurfaceInverse))
        }
        val scrollOffsets = remember(location?.formattedId) { mutableStateMapOf<Long, Int>() }
        val overviewLayouts = remember(location?.formattedId) { mutableMapOf<Long, Parcelable?>() }

        Box(modifier = Modifier.fillMaxSize()) {
            if (overviewDay != null) {
                DayForecastBackground(overviewDay, scrollOffsets[overviewDay.date.time] ?: 0)
            }
            Material3Scaffold(
                containerColor = if (overviewDay != null) Color.Transparent else MaterialTheme.colorScheme.surface,
                topBar = {
                    BWCenterAlignedTopAppBar(
                        title = if (showOverview) {
                            stringResource(R.string.daily_forecast)
                        } else {
                            detailsUiState.selectedChart.getName(context)
                        },
                        onBackPressed = goBack,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (forecastTextColor != null) {
                                Color.Transparent
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            navigationIconContentColor = forecastTextColor ?: MaterialTheme.colorScheme.onSurface,
                            titleContentColor = forecastTextColor ?: MaterialTheme.colorScheme.onSurface
                        )
                    )
                },
                floatingActionButton = {
                    location?.takeUnless { showOverview }?.let { loc ->
                        DetailsDropdownMenu(
                            location = loc,
                            selectedChart = detailsUiState.selectedChart,
                            setSelectedChart = { chart -> detailsViewModel.setSelectedChart(chart) }
                        )
                    }
                },
                floatingActionButtonPosition = FabPosition.End
            ) { paddings ->
                if (location != null && pagerState != null) {
                    val scope = rememberCoroutineScope()
                    val reduceMotion = context.isMotionReduced
                    val settleAnimation = remember(reduceMotion) {
                        tween<Float>(if (reduceMotion) 0 else 220, easing = LinearOutSlowInEasing)
                    }
                    val pages = remember(days) { days.map { it.date }.toImmutableList() }
                    val pollenIndexSource = remember(location) { detailsViewModel.getPollenIndexSource(location) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = paddings.calculateTopPadding(),
                                start = paddings.calculateStartPadding(LocalLayoutDirection.current),
                                end = paddings.calculateEndPadding(LocalLayoutDirection.current)
                            )
                    ) {
                        DailyPagerIndicator(
                            pages = pages,
                            selected = settledPage,
                            location = location,
                            onClick = { index ->
                                scope.launch {
                                    if (reduceMotion) {
                                        pagerState.scrollToPage(index)
                                    } else {
                                        pagerState.animateScrollToPage(index, animationSpec = settleAnimation)
                                    }
                                }
                            },
                            todayIndex = location.weather?.todayIndex,
                            forecastTextColor = forecastTextColor
                        )
                        val backGestureExclusionHeight = with(LocalDensity.current) { 160.dp.toPx() }
                        val contentViewConfiguration = LocalViewConfiguration.current
                        val daySwipeViewConfiguration = remember(contentViewConfiguration) {
                            object : ViewConfiguration by contentViewConfiguration {
                                // Let the page's vertical scroller reach its normal drag threshold first.
                                override val touchSlop = contentViewConfiguration.touchSlop * 2f
                            }
                        }
                        CompositionLocalProvider(LocalViewConfiguration provides daySwipeViewConfiguration) {
                            HorizontalPager(
                                state = pagerState,
                                key = { days[it].date.time },
                                // Keep the tile pages ready, but let the pager prefetch charts in the swipe direction.
                                beyondViewportPageCount = if (showOverview) 1 else 0,
                                flingBehavior = PagerDefaults.flingBehavior(
                                    state = pagerState,
                                    snapAnimationSpec = settleAnimation
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    // Keep Android Back available along the top and bottom edges.
                                    .systemGestureExclusion { coordinates ->
                                        val height = coordinates.size.height.toFloat()
                                        val padding = ((height - backGestureExclusionHeight) / 2f).coerceAtLeast(0f)
                                        Rect(0f, padding, coordinates.size.width.toFloat(), height - padding)
                                    }
                            ) { page ->
                                val day = days.getOrNull(page) ?: return@HorizontalPager
                                val date = day.date.time
                                CompositionLocalProvider(LocalViewConfiguration provides contentViewConfiguration) {
                                    if (showOverview) {
                                        DayForecastTiles(
                                            location = location,
                                            daily = day,
                                            pollenIndexSource = pollenIndexSource,
                                            bottomPadding = paddings.calculateBottomPadding(),
                                            savedLayout = overviewLayouts[date],
                                            onSaveLayout = { overviewLayouts[date] = it },
                                            onScroll = { scrollOffsets[date] = it },
                                            onOpenChart = { chart ->
                                                detailsViewModel.setSelectedChart(chart)
                                                showOverview = false
                                            }
                                        )
                                    } else {
                                        DailyPagerContent(
                                            location = location,
                                            daily = day,
                                            selectedChart = detailsUiState.selectedChart,
                                            setSelectedChart = { chart -> detailsViewModel.setSelectedChart(chart) },
                                            selectedPollutant = detailsUiState.selectedPollutant,
                                            setSelectedPollutant = detailsViewModel::setSelectedPollutant,
                                            showPrecipitationChance = showPrecipitationChance,
                                            onShowPrecipitationChanceChange = { showPrecipitationChance = it },
                                            showDewPoint = showDewPoint,
                                            onShowDewPointChange = { showDewPoint = it },
                                            pollenIndexSource = pollenIndexSource
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyPagerIndicator(
    pages: ImmutableList<Date>,
    selected: Int,
    location: Location,
    onClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    todayIndex: Int? = null,
    forecastTextColor: Color? = null,
) {
    val context = LocalContext.current
    val alternateCalendar = remember {
        CalendarHelper.getAlternateCalendarSetting(context)
    }

    PrimaryScrollableTabRow(
        selectedTabIndex = selected,
        modifier = modifier.fillMaxWidth(),
        containerColor = if (forecastTextColor != null) Color.Transparent else MaterialTheme.colorScheme.surface,
        contentColor = forecastTextColor ?: MaterialTheme.colorScheme.primary
    ) {
        pages.forEachIndexed { i, date ->
            Tab(
                selected = (selected == i),
                unselectedContentColor = forecastTextColor?.copy(alpha = 0.82f)
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = {
                    onClick(i)
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clearAndSetSemantics {
                                contentDescription = when {
                                    todayIndex == null -> date.getWeek(location, context, full = true)
                                    i == todayIndex - 1 -> context.getString(R.string.daily_yesterday)
                                    i == todayIndex -> context.getString(R.string.daily_today)
                                    i == todayIndex + 1 -> context.getString(R.string.daily_tomorrow)
                                    else -> date.getWeek(location, context, full = true)
                                } +
                                    " " +
                                    date.getFormattedFullDayAndMonth(location, context)
                            }
                    ) {
                        Text(
                            text = when {
                                todayIndex == null -> date.getWeek(location, context)
                                i == todayIndex - 1 -> stringResource(R.string.daily_yesterday_short)
                                i == todayIndex -> stringResource(R.string.daily_today_short)
                                i == todayIndex + 1 -> stringResource(R.string.daily_tomorrow_short)
                                else -> date.getWeek(location, context)
                            }
                        )
                        Text(
                            text = date.getFormattedDayOfTheMonth(location, context),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = alternateCalendar?.let {
                                date.getFormattedMediumDayAndMonthInAdditionalCalendar(location, context)
                            } ?: date.getFormattedDate("MMM", location, context, withBestPattern = true)
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun DetailsDropdownMenu(
    location: Location,
    selectedChart: DetailScreen,
    setSelectedChart: (DetailScreen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val detailScreenEntries = remember(location) {
        DetailScreen.toDetailScreenList(location)
    }

    val listState = rememberLazyListState()
    val fabVisible by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    Box(
        modifier = modifier
    ) {
        var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }

        BackHandler(fabMenuExpanded) { fabMenuExpanded = false }

        FloatingActionButtonMenu(
            modifier = Modifier.align(Alignment.BottomEnd),
            expanded = fabMenuExpanded,
            button = {
                ToggleFloatingActionButton(
                    modifier = Modifier
                        .semantics {
                            traversalIndex = -1f
                            stateDescription = context.getString(
                                if (fabMenuExpanded) R.string.label_expanded else R.string.label_collapsed
                            )
                            contentDescription = context.getString(R.string.action_toggle_data_type_menu)
                        }.animateFloatingActionButton(
                            visible = fabVisible || fabMenuExpanded,
                            alignment = Alignment.BottomEnd
                        ),
                    checked = fabMenuExpanded,
                    onCheckedChange = { fabMenuExpanded = !fabMenuExpanded }
                ) {
                    val imageVector by remember(selectedChart.iconId, checkedProgress) {
                        derivedStateOf {
                            if (checkedProgress > 0.5f) R.drawable.ic_close else selectedChart.iconId
                        }
                    }
                    Icon(
                        painter = painterResource(imageVector),
                        contentDescription = null,
                        modifier = Modifier.animateIcon({ checkedProgress })
                    )
                }
            }
        ) {
            // Workaround until the missing spacing is fixed upstream
            Spacer(modifier = Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() * 2))
            detailScreenEntries.forEachIndexed { i, item ->
                FloatingActionButtonMenuItem(
                    modifier = Modifier
                        .semantics {
                            isTraversalGroup = true
                            // Add a custom a11y action to allow closing the menu when focusing
                            // the last menu item, since the close button comes before the first
                            // menu item in the traversal order.
                            if (i == detailScreenEntries.size - 1) {
                                customActions =
                                    listOf(
                                        CustomAccessibilityAction(
                                            label = context.getString(R.string.action_close_menu),
                                            action = {
                                                fabMenuExpanded = false
                                                true
                                            }
                                        )
                                    )
                            }
                        },
                    onClick = {
                        setSelectedChart(item)
                        fabMenuExpanded = false
                    },
                    icon = { Icon(painterResource(item.iconId), contentDescription = null) },
                    text = { Text(text = item.getName(context)) }
                )
            }
        }
    }
}

@Composable
private fun DailyPagerContent(
    location: Location,
    daily: Daily,
    selectedChart: DetailScreen,
    setSelectedChart: (DetailScreen) -> Unit,
    selectedPollutant: PollutantIndex?,
    setSelectedPollutant: (PollutantIndex?) -> Unit,
    showPrecipitationChance: Boolean,
    onShowPrecipitationChanceChange: (Boolean) -> Unit,
    showDewPoint: Boolean,
    onShowDewPointChange: (Boolean) -> Unit,
    pollenIndexSource: PollenIndexSource?,
    modifier: Modifier = Modifier,
) {
    val weather = location.weather ?: return
    val hourlyList = remember(weather.hourlyForecast, daily.date, location.timeZone) {
        val startingDate = daily.date.toTimezoneSpecificHour(location.timeZone, 0)
        val endingDate = daily.date.toCalendarWithTimeZone(location.timeZone).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }.time.toTimezoneSpecificHour(location.timeZone, 0)

        val hours = weather.hourlyForecast
        val firstInDay = hours.indexOfFirst { it.date >= startingDate }
        if (firstInDay == -1 || hours[firstInDay].date >= endingDate) return@remember persistentListOf()

        // Include the samples bracketing the day for providers with coarse hourly intervals.
        val first = if (firstInDay > 0 && hours[firstInDay].date > startingDate) firstInDay - 1 else firstInDay
        val end = (firstInDay until hours.size).firstOrNull { hours[it].date >= endingDate }
            ?: hours.lastIndex
        hours.subList(first, end + 1).toImmutableList()
    }

    val currentUpdateTime = weather.base.currentUpdateTime
        ?: weather.base.forecastUpdateTime
        ?: weather.base.refreshTime
        ?: daily.date
    val current = weather.current.takeIf { daily.isToday(location) && currentUpdateTime > daily.date }

    Column(
        modifier = modifier
    ) {
        when (selectedChart) {
            DetailScreen.TAG_CONDITIONS, DetailScreen.TAG_FEELS_LIKE -> {
                DetailsConditions(
                    location,
                    hourlyList,
                    daily,
                    weather.normals.getOrElse(daily.date.getCalendarMonth(location)) { null },
                    selectedChart,
                    { setSelectedChart(if (it) DetailScreen.TAG_CONDITIONS else DetailScreen.TAG_FEELS_LIKE) }
                )
            }
            DetailScreen.TAG_PRECIPITATION -> {
                DetailsPrecipitation(
                    location,
                    hourlyList,
                    daily,
                    showChance = showPrecipitationChance,
                    onShowChanceChange = onShowPrecipitationChanceChange
                )
            }
            DetailScreen.TAG_WIND -> {
                DetailsWind(
                    location,
                    hourlyList,
                    daily,
                    current?.wind?.let {
                        if (it.isValid) Pair(currentUpdateTime, it) else null
                    }
                )
            }
            DetailScreen.TAG_AIR_QUALITY -> {
                val supportedPollutants = remember(location) {
                    PollutantIndex.entries
                        .filter { pollutant ->
                            weather.dailyForecast.any {
                                it.airQuality?.getConcentration(pollutant) != null
                            } ||
                                weather.hourlyForecast.any {
                                    it.airQuality?.getConcentration(pollutant) != null
                                } ||
                                weather.current?.airQuality?.getConcentration(pollutant) != null
                        }.toImmutableList()
                }

                DetailsAirQuality(
                    location,
                    supportedPollutants,
                    selectedPollutant,
                    setSelectedPollutant,
                    hourlyList,
                    daily,
                    current?.airQuality?.let {
                        if (it.isValid) Pair(currentUpdateTime, it) else null
                    }
                )
            }
            DetailScreen.TAG_POLLEN -> {
                DetailsPollen(daily.pollen, pollenIndexSource)
            }
            DetailScreen.TAG_UV_INDEX -> {
                DetailsUV(
                    location,
                    hourlyList,
                    daily,
                    current?.uV?.let {
                        if (it.isValid) Pair(currentUpdateTime, it) else null
                    }
                )
            }
            DetailScreen.TAG_HUMIDITY -> {
                DetailsHumidity(
                    location,
                    hourlyList,
                    daily,
                    current?.relativeHumidity?.let { relativeHumidity ->
                        Pair(currentUpdateTime, relativeHumidity)
                    },
                    current?.dewPoint?.let { dewPoint ->
                        Pair(currentUpdateTime, dewPoint)
                    },
                    showDewPoint = showDewPoint,
                    onShowDewPointChange = onShowDewPointChange
                )
            }
            DetailScreen.TAG_PRESSURE -> {
                DetailsPressure(
                    location,
                    hourlyList,
                    daily,
                    current?.pressure?.let { pressure ->
                        Pair(currentUpdateTime, pressure)
                    }
                )
            }
            DetailScreen.TAG_CLOUD_COVER -> {
                DetailsCloudCover(
                    location,
                    hourlyList,
                    daily,
                    current?.cloudCover?.let { cloudCover ->
                        Pair(currentUpdateTime, cloudCover)
                    }
                )
            }
            DetailScreen.TAG_VISIBILITY -> {
                DetailsVisibility(
                    location,
                    hourlyList,
                    daily,
                    current?.visibility?.let { visibility ->
                        Pair(currentUpdateTime, visibility)
                    }
                )
            }
            DetailScreen.TAG_SUN_MOON -> {
                val sunTimes = remember(location) {
                    weather.dailyForecast.mapNotNull { it.sun }
                }
                val moonTimes = remember(location) {
                    weather.dailyForecast.mapNotNull { it.moon }
                }
                DetailsSunMoon(location, daily, sunTimes, moonTimes)
            }
        }
    }
}
