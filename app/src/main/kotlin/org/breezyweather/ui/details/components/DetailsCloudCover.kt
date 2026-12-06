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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerVisibilityListener
import java.util.Date
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import org.breezyweather.R
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.common.extensions.formatTime
import org.breezyweather.common.extensions.getCloudCoverDescription
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.toDate
import org.breezyweather.domain.weather.model.getRangeDescriptionSummary
import org.breezyweather.domain.weather.model.getRangeSummary
import org.breezyweather.ui.common.charts.compose.BreezyLineChart
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.ratio.Ratio
import org.breezyweather.unit.ratio.Ratio.Companion.percent

@Composable
fun DetailsCloudCover(
    location: Location,
    hourlyList: ImmutableList<Hourly>,
    daily: Daily,
    defaultValue: Pair<Date, Ratio>?,
    modifier: Modifier = Modifier,
) {
    val mappedValues = remember(hourlyList) {
        buildMap(hourlyList.size) {
            hourlyList.forEach { hourly ->
                val cloudCover = hourly.cloudCover ?: return@forEach
                put(hourly.date.time, cloudCover)
            }
        }.toImmutableMap()
    }
    var activeItem: Pair<Date, Ratio>? by remember(mappedValues) { mutableStateOf(null) }
    val markerVisibilityListener = remember(mappedValues) {
        object : CartesianMarkerVisibilityListener {
            override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                activeItem = targets.firstOrNull()?.let { target ->
                    mappedValues.getOrElse(target.x.toLong()) { null }?.let {
                        Pair(target.x.toLong().toDate(), it)
                    }
                }
            }

            override fun onUpdated(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                onShown(marker, targets)
            }

            override fun onHidden(marker: CartesianMarker) {
                activeItem = null
            }
        }
    }

    val context = LocalContext.current
    var showMore by rememberSaveable(daily.date.time) { mutableStateOf(false) }

    DetailsChartList(modifier) {
        item {
            DetailsChartCard {
                val hour = activeItem ?: defaultValue
                val range = daily.cloudCover?.getRangeSummary(context)
                val average = daily.cloudCover?.average
                val hasDailyReading = range != null || average != null
                val reading = activeItem?.second ?: average ?: defaultValue?.second
                DetailsReading(
                    if (activeItem != null || !hasDailyReading) {
                        hour?.first?.getFormattedTime(location, context, context.is12Hour)
                            ?: stringResource(R.string.cloud_cover)
                    } else {
                        stringResource(
                            if (range !=
                                null
                            ) {
                                R.string.forecast_cloud_cover_range
                            } else {
                                R.string.forecast_cloud_cover_average
                            }
                        )
                    },
                    range?.takeIf { activeItem == null } ?: reading?.formatPercent(context)
                        ?: stringResource(R.string.forecast_reading_unavailable),
                    if (activeItem == null && range != null) {
                        daily.cloudCover?.getRangeDescriptionSummary(context)
                    } else {
                        reading?.getCloudCoverDescription(context)
                    }
                )
                DetailsChart(mappedValues.size) {
                    CloudCoverChart(location, mappedValues, daily, markerVisibilityListener)
                }
            }
        }
        daily.sunshineDuration?.let { sunshineDuration ->
            item {
                SunshineItem(sunshineDuration)
            }
        }
        daily.cloudCover?.summary?.let {
            if (it.isNotEmpty()) {
                item {
                    DetailsSectionHeader(stringResource(R.string.daily_summary))
                }
                item {
                    DetailsCardText(it)
                }
            }
        }
        item {
            DetailsMoreButton(showMore) { showMore = !showMore }
        }
        if (showMore) {
            item {
                DetailsSectionHeader(stringResource(R.string.cloud_cover_about))
            }
            item {
                DetailsCardText(stringResource(R.string.cloud_cover_about_description))
            }
        }
    }
}

@Composable
private fun CloudCoverChart(
    location: Location,
    mappedValues: ImmutableMap<Long, Ratio>,
    daily: Daily,
    markerVisibilityListener: CartesianMarkerVisibilityListener,
) {
    val context = LocalContext.current

    val layerModel = remember(mappedValues) {
        LineCartesianLayerModel.build {
            series(
                x = mappedValues.keys,
                y = mappedValues.values.map { it.inPercent }
            )
        }
    }

    BreezyLineChart(
        location = location,
        layerModel = layerModel,
        theDay = daily.date,
        maxY = 100.0,
        endAxisValueFormatter = { _, value, _ -> value.percent.formatPercent(context) },
        colors = remember {
            persistentListOf(
                persistentMapOf(
                    100f to Color(213, 213, 205),
                    98f to Color(198, 201, 201),
                    95f to Color(171, 180, 179),
                    50f to Color(116, 116, 116),
                    10f to Color(132, 119, 70),
                    0f to Color(146, 130, 70)
                )
            )
        },
        endAxisItemPlacer = remember { VerticalAxis.ItemPlacer.step({ 20.0 }) }, // Every 20 %
        markerVisibilityListener = markerVisibilityListener
    )
}

@Composable
fun SunshineItem(
    sunshineDuration: Duration,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    DetailsItem(
        headlineText = stringResource(R.string.sunshine_duration),
        supportingText = sunshineDuration.formatTime(context, smallestUnit = DurationUnit.MINUTES),
        icon = R.drawable.ic_sunshine_duration,
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .clearAndSetSemantics {
                contentDescription = context.getString(R.string.sunshine_duration) +
                    context.getString(R.string.colon_separator) +
                    sunshineDuration.formatTime(
                        context = context,
                        smallestUnit = DurationUnit.MINUTES,
                        unitWidth = UnitWidth.LONG
                    )
            }
    )
}
