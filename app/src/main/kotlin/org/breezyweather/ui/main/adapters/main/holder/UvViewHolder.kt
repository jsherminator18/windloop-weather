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

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import breezyweather.domain.location.model.Location
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.currentLocale
import org.breezyweather.common.options.appearance.DetailScreen
import org.breezyweather.common.utils.helpers.IntentHelper
import org.breezyweather.domain.weather.model.getContentDescription
import org.breezyweather.domain.weather.model.getLevel
import org.breezyweather.domain.weather.model.getShape
import org.breezyweather.ui.theme.resource.providers.ResourceProvider
import org.breezyweather.unit.formatting.format
import kotlin.math.roundToInt

class UvViewHolder(parent: ViewGroup) : AbstractMainCardViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.container_main_uv, parent, false)
) {
    private val sunShapeView: ImageView = itemView.findViewById(R.id.sun_shape)
    private val uvIndexValueView: TextView = itemView.findViewById(R.id.uv_index_value)
    private val uvIndexLevelView: TextView = itemView.findViewById(R.id.uv_index_level)

    override fun onBindView(
        activity: BreezyActivity,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        super.onBindView(activity, location, provider, listAnimationEnabled, itemAnimationEnabled)

        val weather = location.weather!!
        val day = forecastDay
        val uv = (if (day != null) day.uV else weather.current?.uV)?.takeIf { it.index != null }
        val unavailable = context.getString(R.string.uv_index_unavailable)
        sunShapeView.setImageDrawable(
            AppCompatResources.getDrawable(
                context,
                uv?.getShape() ?: R.drawable.uv_unknown
            )
        )
        uvIndexValueView.text = uv?.index?.roundToInt()
            ?.format(decimals = 0, locale = context.currentLocale)
            ?: "—"
        uvIndexLevelView.text = uv?.getLevel(context) ?: unavailable

        itemView.contentDescription = context.getString(R.string.uv_index) +
            context.getString(R.string.colon_separator) + (uv?.getContentDescription(context) ?: unavailable)

        val hasUvDetails = DetailScreen.TAG_UV_INDEX in DetailScreen.toDetailScreenList(location)
        if (hasUvDetails) {
            itemView.setOnClickListener {
                IntentHelper.startDailyWeatherActivity(
                    activity,
                    location.formattedId,
                    weather.todayIndex,
                    DetailScreen.TAG_UV_INDEX
                )
            }
        } else {
            itemView.setOnClickListener(null)
        }
        itemView.isClickable = hasUvDetails
    }
}
