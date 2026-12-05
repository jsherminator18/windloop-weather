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

package org.breezyweather.ui.common.charts.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisTickComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent

@Composable
internal fun rememberForecastEndAxis(
    lineColor: Color,
    valueFormatter: CartesianValueFormatter,
    itemPlacer: VerticalAxis.ItemPlacer,
) = VerticalAxis.rememberEnd(
    line = rememberAxisLineComponent(fill = Fill(lineColor)),
    label = rememberAxisLabelComponent(
        style = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp),
        padding = Insets(start = 3.dp, end = 3.dp),
        background = rememberShapeComponent(
            fill = Fill(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
            shape = RoundedCornerShape(3.dp)
        )
    ),
    horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Inside,
    valueFormatter = valueFormatter,
    tick = rememberAxisTickComponent(fill = Fill(lineColor)),
    tickPosition = BaseAxis.TickPosition.Inside,
    guideline = rememberAxisGuidelineComponent(fill = Fill(lineColor)),
    itemPlacer = itemPlacer
)
