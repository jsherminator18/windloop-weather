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

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Alert
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.utils.helpers.IntentHelper
import org.breezyweather.domain.weather.model.getFormattedDates
import org.breezyweather.ui.alert.AlertCategoryLabel
import org.breezyweather.ui.alert.alertBackgroundColor
import org.breezyweather.ui.theme.ThemeManager
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import org.breezyweather.ui.theme.compose.themeRipple
import org.breezyweather.ui.theme.resource.providers.ResourceProvider

class AlertViewHolder(parent: ViewGroup) : AbstractMainCardViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.container_main_alert, parent, false)
) {

    @SuppressLint("DefaultLocale")
    override fun onBindView(
        activity: BreezyActivity,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        super.onBindView(activity, location, provider, listAnimationEnabled, itemAnimationEnabled)

        val weather = location.weather
        val alerts = weather?.toAlertsWrapper()
            ?.sortedWith(compareByDescending<Alert> { it.severity.id }.thenBy { it.startDate?.time ?: Long.MAX_VALUE })
            .orEmpty()
        if (weather != null && alerts.isNotEmpty()) {
            val activeAlerts = weather.currentAlertList.toSet()
            val (currentAlerts, upcomingAlerts) = alerts.partition { it in activeAlerts }
            val singleUpcomingAlert = upcomingAlerts.singleOrNull()?.takeIf { currentAlerts.isEmpty() }
            itemView.visibility = View.VISIBLE
            itemView.setOnClickListener {
                IntentHelper.startAlertActivity(activity, location.formattedId, singleUpcomingAlert?.alertId)
            }
            itemView.findViewById<ComposeView>(R.id.container_main_first_card_alert_list).setContent {
                BreezyWeatherTheme(!ThemeManager.isLightTheme(activity, location)) {
                    AlertList(location, currentAlerts, upcomingAlerts)
                }
            }
        } else {
            itemView.visibility = View.GONE
        }
    }

    @Composable
    private fun UpcomingAlert(
        location: Location,
        alert: Alert,
        modifier: Modifier = Modifier,
    ) {
        val activity = LocalActivity.current
        val context = LocalContext.current
        val timing = alert.getFormattedDates(location, context, labelSingleEndpoint = true)
        ListItem(
            modifier = modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = themeRipple(),
                    onClickLabel = stringResource(R.string.action_view_alert_details),
                    onClick = {
                        activity?.let {
                            IntentHelper.startAlertActivity(it, location.formattedId, alert.alertId)
                        }
                    }
                ),
            colors = ListItemDefaults.colors(
                containerColor = alert.category.alertBackgroundColor()
            ),
            headlineContent = {
                Text(
                    alert.headline?.takeUnless { it.isBlank() } ?: stringResource(R.string.alert),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            supportingContent = if (alert.category != null || timing != null) {
                {
                    Column {
                        alert.category?.let { AlertCategoryLabel(it) }
                        timing?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            } else {
                null
            },
            leadingContent = {
                AlertSeverityIcon(alert)
            }
        )
    }

    @Composable
    private fun AlertList(
        location: Location,
        currentAlerts: List<Alert>,
        upcomingAlerts: List<Alert>,
        modifier: Modifier = Modifier,
    ) {
        val activity = LocalActivity.current
        val context = LocalContext.current
        Column {
            currentAlerts.forEach { currentAlert ->
                val timing = currentAlert.getFormattedDates(location, context)
                ListItem(
                    modifier = modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = themeRipple(),
                            onClick = {
                                activity?.let {
                                    IntentHelper.startAlertActivity(it, location.formattedId, currentAlert.alertId)
                                }
                            }
                        ),
                    colors = ListItemDefaults.colors(
                        containerColor = currentAlert.category.alertBackgroundColor()
                    ),
                    headlineContent = {
                        Text(
                            currentAlert.headline?.ifEmpty {
                                stringResource(R.string.alert)
                            } ?: stringResource(R.string.alert),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    supportingContent = if (currentAlert.category != null || timing != null) {
                        {
                            Column {
                                currentAlert.category?.let { AlertCategoryLabel(it) }
                                timing?.let { dateTime ->
                                    Text(
                                        dateTime,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clearAndSetSemantics {
                                                contentDescription = currentAlert.getFormattedDates(
                                                    location,
                                                    context,
                                                    full = true
                                                ) ?: dateTime
                                            }
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    leadingContent = {
                        AlertSeverityIcon(currentAlert)
                    }
                )
            }
            upcomingAlerts.forEach { upcomingAlert ->
                UpcomingAlert(location, upcomingAlert, modifier)
            }
        }
    }

    @Composable
    private fun AlertSeverityIcon(alert: Alert) {
        Box(
            modifier = Modifier
                .size(dimensionResource(R.dimen.material_icon_size))
                .aspectRatio(ratio = 1F)
                .clip(shape = MaterialShapes.Triangle.toShape())
                .background(Color(alert.color))
        )
    }
}
