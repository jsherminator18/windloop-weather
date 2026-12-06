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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Astro
import breezyweather.domain.weather.model.Daily
import org.breezyweather.R
import org.breezyweather.common.extensions.formatTime
import org.breezyweather.common.extensions.getFormattedDate
import org.breezyweather.common.extensions.getFormattedTime
import org.breezyweather.common.extensions.getIsoFormattedDate
import org.breezyweather.common.extensions.getThemeColor
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.domain.weather.model.getMoonPhaseDescription
import org.breezyweather.ui.common.widgets.astro.MoonPhaseView
import java.util.Calendar
import java.util.Date
import kotlin.time.Duration.Companion.days
import kotlin.time.DurationUnit

@Composable
fun DetailsSunMoon(
    location: Location,
    today: Daily,
    modifier: Modifier = Modifier,
) {
    var showMore by rememberSaveable(today.date.time) { mutableStateOf(false) }
    val hasRiseOrSet = listOfNotNull(today.sun, today.moon).any {
        it.riseDate != null || it.setDate != null
    }
    val hasTwilight = today.twilight?.let { it.riseDate != null || it.setDate != null } == true

    DetailsChartList(modifier) {
        item(key = "sun") {
            DetailsChartCard(title = stringResource(R.string.ephemeris_sun)) {
                SunDetails(location, today)
            }
        }
        item(key = "moon") {
            DetailsChartCard(title = stringResource(R.string.ephemeris_moon)) {
                MoonDetails(location, today)
            }
        }
        if (hasRiseOrSet || hasTwilight) {
            item(key = "more_details") {
                DetailsMoreButton(showMore) { showMore = !showMore }
            }
            if (showMore) {
                item(key = "about_times_title") {
                    DetailsSectionHeader(stringResource(R.string.ephemeris_about))
                }
                item(key = "about_times") {
                    val paragraphs = buildList {
                        if (hasRiseOrSet) {
                            add(
                                stringResource(R.string.ephemeris_about_rise) + " " +
                                    stringResource(R.string.ephemeris_about_set)
                            )
                        }
                        if (hasTwilight) {
                            add(
                                stringResource(R.string.ephemeris_about_dawn) + " " +
                                    stringResource(R.string.ephemeris_about_dusk)
                            )
                        }
                    }
                    DetailsCardText(paragraphs.joinToString("\n\n"))
                }
            }
        }
    }
}

@Composable
private fun SunDetails(location: Location, today: Daily) {
    val context = LocalContext.current
    val sun = today.sun
    val twilight = today.twilight?.takeUnless { it.isAboveHorizonAllDay(today.date) }
    val dawn = twilight?.riseEvent(today.date)
    val dusk = twilight?.setDate

    when {
        sun == null && dawn == null && dusk == null -> {
            DetailsUnavailable(stringResource(R.string.ephemeris_sun_unavailable))
        }
        sun?.isAboveHorizonAllDay(today.date) == true -> {
            DetailsUnavailable(
                title = stringResource(R.string.ephemeris_polar_day),
                supportingText = stringResource(R.string.ephemeris_sun_always_up)
            )
        }
        sun != null && sun.riseDate == null && sun.setDate == null -> {
            DetailsUnavailable(
                title = stringResource(R.string.ephemeris_polar_night),
                supportingText = stringResource(R.string.ephemeris_sun_always_down)
            )
        }
        else -> {
            AstroTimes(
                location,
                today.date,
                stringResource(R.string.ephemeris_sunrise),
                sun?.riseEvent(today.date),
                stringResource(R.string.ephemeris_sunset),
                sun?.setDate
            )
            sun?.takeIf { it.isValid }?.duration?.let {
                Text(
                    text = stringResource(
                        R.string.ephemeris_daylight_duration,
                        it.formatTime(context, smallestUnit = DurationUnit.MINUTES)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (dawn != null || dusk != null) {
        AstroTimes(
            location,
            today.date,
            stringResource(R.string.ephemeris_dawn),
            dawn,
            stringResource(R.string.ephemeris_dusk),
            dusk,
            compact = true
        )
    }
}

@Composable
private fun MoonDetails(location: Location, today: Daily) {
    val context = LocalContext.current
    val moon = today.moon
    val aboveHorizon = moon?.isAboveHorizonAllDay(today.date) == true
    val moonrise = moon?.riseEvent(today.date)
    val moonset = moon?.setDate
    val phaseAngle = today.moonPhase?.angle
    val phaseName = remember(context, today.date, phaseAngle, location.timeZone) {
        today.getMoonPhaseDescription(context, location)
    }

    if (phaseName == null && moonrise == null && moonset == null) {
        DetailsUnavailable(stringResource(R.string.ephemeris_moon_unavailable))
        return
    }

    if (phaseName != null && phaseAngle != null) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MoonIllustration(phaseAngle)
            Text(phaseName, style = MaterialTheme.typography.titleMedium)
        }
    } else {
        Text(
            stringResource(R.string.ephemeris_moon_phase_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (aboveHorizon) {
        Text(stringResource(R.string.ephemeris_moon_always_up), style = MaterialTheme.typography.bodyMedium)
    } else {
        AstroTimes(
            location,
            today.date,
            stringResource(R.string.ephemeris_moonrise),
            moonrise,
            stringResource(R.string.ephemeris_moonset),
            moonset
        )
    }
}

@Composable
private fun MoonIllustration(angle: Int) {
    AndroidView(
        modifier = Modifier.size(40.dp),
        factory = { context ->
            MoonPhaseView(context).apply {
                setColor(
                    ContextCompat.getColor(context, R.color.colorTextLight2nd),
                    ContextCompat.getColor(context, R.color.colorTextDark2nd),
                    context.getThemeColor(R.attr.colorBodyText)
                )
            }
        },
        update = { it.setSurfaceAngle(angle.toFloat()) }
    )
}

@Composable
private fun AstroTimes(
    location: Location,
    day: Date,
    firstLabel: String,
    firstTime: Date?,
    secondLabel: String,
    secondTime: Date?,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val dayKey = remember(location.timeZone, day) { day.getIsoFormattedDate(location) }
    val nextDayKey = remember(location.timeZone, day) {
        day.toCalendarWithTimeZone(location.timeZone).apply { add(Calendar.DAY_OF_MONTH, 1) }
            .time.getIsoFormattedDate(location)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.normal_margin))
    ) {
        listOf(firstLabel to firstTime, secondLabel to secondTime).forEach { (label, time) ->
            Column(modifier = Modifier.weight(1f)) {
                val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
                Text(label, style = MaterialTheme.typography.labelLarge, color = secondaryColor)
                Text(
                    time?.getFormattedTime(location, context, context.is12Hour)
                        ?: stringResource(R.string.forecast_reading_unavailable),
                    style = if (compact || time == null) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    color = if (time == null) secondaryColor else MaterialTheme.colorScheme.onSurface
                )
                if (time != null) {
                    val eventDay = time.getIsoFormattedDate(location)
                    if (eventDay != dayKey) {
                        Text(
                            if (eventDay == nextDayKey) {
                                stringResource(R.string.ephemeris_event_next_day)
                            } else {
                                time.getFormattedDate("MMMd", location, context, withBestPattern = true)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryColor
                        )
                    }
                }
            }
        }
    }
}

// The converter uses the day's starting time as a stand-in when the body was already up.
private fun Astro.riseEvent(day: Date): Date? = riseDate?.takeUnless { it == day }

private fun Astro.isAboveHorizonAllDay(day: Date): Boolean =
    riseDate == day && setDate?.time == day.time + 1.days.inWholeMilliseconds - 1
