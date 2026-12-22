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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import breezyweather.domain.weather.model.Hourly
import kotlinx.coroutines.launch
import org.breezyweather.R
import org.breezyweather.common.extensions.isMotionReduced
import org.breezyweather.common.extensions.pxToDp
import org.breezyweather.common.extensions.spToPx
import org.breezyweather.common.extensions.toCalendarWithTimeZone
import org.breezyweather.common.extensions.toTimezoneSpecificHour
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.ui.common.widgets.Material3ExpressiveCardListItem
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun DetailsItem(
    headlineText: String,
    supportingText: String?,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    withHelp: Boolean = false,
) {
    val context = LocalContext.current

    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        if (icon != null) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
            )
        }
        Column {
            Row(
                horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headlineText,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                if (withHelp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        // TooltipBox already takes care of adding the info that there is a tooltip
                        contentDescription = null,
                        modifier = Modifier
                            .size(
                                context.pxToDp(
                                    context.spToPx(
                                        MaterialTheme.typography.bodyLarge.fontSize.value.roundToInt()
                                    ).roundToInt()
                                ).dp
                            )
                    )
                }
            }
            supportingText?.let {
                Text(text = it)
            }
        }
    }
}

@Composable
internal fun DetailsUnavailable(title: String, supportingText: String? = null) {
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.small_margin))
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_about),
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (supportingText != null) {
                Text(supportingText, style = MaterialTheme.typography.bodyMedium, color = secondaryColor)
            }
        }
    }
}

@Composable
fun DaytimeLabel(
    modifier: Modifier = Modifier,
) {
    TextFixedHeight(
        text = stringResource(R.string.daytime),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
    )
}

@Composable
fun NighttimeLabelWithInfo(
    modifier: Modifier = Modifier,
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val coroutineScope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip { Text(stringResource(R.string.nighttime_details)) }
        },
        state = tooltipState
    ) {
        Row(
            modifier = modifier
                .clickable {
                    coroutineScope.launch {
                        tooltipState.show()
                    }
                }
                .height(
                    with(LocalDensity.current) {
                        MaterialTheme.typography.labelMedium.lineHeight.toDp()
                    }
                ),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nighttime),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = null, // TooltipBox already takes care of adding the info that there is a tooltip
                modifier = Modifier
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
fun DetailsSectionHeader(
    sectionName: AnnotatedString,
    subtitle: AnnotatedString? = null,
    modifier: Modifier = Modifier,
) {
    DetailsSectionHeader(
        section = {
            Text(
                text = sectionName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(
                        bottom = if (subtitle == null) dimensionResource(R.dimen.small_margin) else 0.dp
                    )
            )
        },
        subtitle = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(
                            bottom = dimensionResource(R.dimen.small_margin)
                        )
                )
            }
        },
        modifier = modifier
    )
}

@Composable
fun DetailsSectionHeader(
    sectionName: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    DetailsSectionHeader(
        section = {
            Text(
                text = sectionName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(
                        bottom = if (subtitle == null) dimensionResource(R.dimen.small_margin) else 0.dp
                    )
            )
        },
        subtitle = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(
                            bottom = dimensionResource(R.dimen.small_margin)
                        )
                )
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun DetailsSectionHeader(
    section: @Composable () -> Unit,
    subtitle: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(start = dimensionResource(R.dimen.normal_margin))
    ) {
        section()
        subtitle?.invoke()
    }
}

@Composable
internal fun DetailsChartList(
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val spacing = dimensionResource(R.dimen.small_margin)
    val scope = rememberCoroutineScope()
    val limit = with(LocalDensity.current) { 24.dp.toPx() }
    val effect = remember(scope, limit) { DetailsOverscrollEffect(scope, limit) }
        .takeUnless { LocalContext.current.isMotionReduced }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { translationY = effect?.offset ?: 0f },
        contentPadding = PaddingValues(
            start = dimensionResource(R.dimen.normal_margin),
            top = spacing,
            end = dimensionResource(R.dimen.normal_margin),
            // Keep the last card scrollable above the floating chart button.
            bottom = 72.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing),
        overscrollEffect = effect
    ) {
        content()
        item(key = "bottom_inset") {
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
internal fun DetailsChartCard(
    title: String? = null,
    endPadding: Dp = dimensionResource(R.dimen.normal_margin),
    content: @Composable () -> Unit,
) {
    val padding = dimensionResource(R.dimen.normal_margin)
    Material3ExpressiveCardListItem(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = padding, top = padding, end = endPadding, bottom = padding),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

internal val LocalIsSettledDetailsPage = compositionLocalOf { false }

@Composable
internal fun DetailsChart(sampleCount: Int, chart: @Composable () -> Unit) {
    if (sampleCount >= DetailScreen.CHART_MIN_COUNT) {
        // Retain the chart model and rendered icons across vertical scrolls. Pinning also
        // retains the parent pager page, so release it as soon as another day settles.
        if (LocalIsSettledDetailsPage.current) {
            val container = LocalPinnableContainer.current
            DisposableEffect(container) {
                val handle = container?.pin()
                onDispose { handle?.release() }
            }
        }
        chart()
    } else {
        DetailsUnavailable(
            title = stringResource(R.string.forecast_hourly_chart_unavailable),
            supportingText = stringResource(
                if (sampleCount == 0) R.string.chart_no_hourly_data else R.string.chart_not_enough_hourly_data
            )
        )
    }
}

internal fun forecastDaySamples(location: Location, daily: Daily, samples: List<Hourly>): List<Hourly> {
    val start = daily.date.toTimezoneSpecificHour(location.timeZone, 0)
    val end = start.toCalendarWithTimeZone(location.timeZone).apply {
        add(Calendar.DAY_OF_MONTH, 1)
    }.time.toTimezoneSpecificHour(location.timeZone, 0)
    return samples.filter { it.date >= start && it.date < end }
}

@Composable
internal fun DetailsReading(label: String, value: String, supportingText: String? = null) {
    // Reserve the same space for the daily summary and every hourly reading.
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    TextFixedHeight(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = secondaryColor,
        overflow = TextOverflow.Ellipsis
    )
    TextFixedHeight(value, style = MaterialTheme.typography.headlineMedium, overflow = TextOverflow.Ellipsis)
    Text(
        supportingText.orEmpty(),
        style = MaterialTheme.typography.bodyMedium,
        color = secondaryColor,
        minLines = 2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun DetailsMoreButton(
    expanded: Boolean,
    @StringRes label: Int = R.string.forecast_more_details,
    onClick: () -> Unit,
) {
    val state = stringResource(if (expanded) R.string.label_expanded else R.string.label_collapsed)
    TextButton(onClick = onClick, modifier = Modifier.semantics { stateDescription = state }) {
        Text(stringResource(label))
        Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
    }
}

@Composable
internal fun DetailsChartLegend(vararg entries: Pair<String, Color>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.normal_margin)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin))
    ) {
        entries.forEach { (label, color) ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.small_margin)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(3.dp)
                        .background(color, MaterialTheme.shapes.extraSmall)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DetailsCardText(
    text1: String,
    text2: String? = null,
    modifier: Modifier = Modifier,
) {
    Material3ExpressiveCardListItem(
        isFirst = true,
        isLast = true,
        modifier = modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.normal_margin),
                vertical = dimensionResource(R.dimen.small_margin)
            ),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.normal_margin))
        ) {
            Text(text1)
            text2?.let {
                Text(it)
            }
        }
    }
}

@Composable
fun TextFixedHeight(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    autoSize: TextAutoSize? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = 1,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(
        text,
        modifier
            .height(
                with(LocalDensity.current) {
                    style.lineHeight.times(maxLines).toDp()
                }
            )
            .wrapContentHeight(align = Alignment.CenterVertically),
        color,
        autoSize,
        fontSize,
        fontStyle,
        fontWeight,
        fontFamily,
        letterSpacing,
        textDecoration,
        textAlign,
        lineHeight,
        overflow,
        softWrap,
        maxLines,
        minLines,
        onTextLayout,
        style
    )
}

@Composable
fun TextFixedHeight(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    autoSize: TextAutoSize? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = 1,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    Text(
        text,
        modifier
            .height(
                with(LocalDensity.current) {
                    style.lineHeight.times(maxLines).toDp()
                }
            )
            .wrapContentHeight(align = Alignment.CenterVertically),
        color,
        autoSize,
        fontSize,
        fontStyle,
        fontWeight,
        fontFamily,
        letterSpacing,
        textDecoration,
        textAlign,
        lineHeight,
        overflow,
        softWrap,
        maxLines,
        minLines,
        inlineContent,
        onTextLayout,
        style
    )
}
