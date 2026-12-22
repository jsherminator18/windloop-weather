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

package org.breezyweather.sources.lorenz

import org.breezyweather.common.source.NonFreeNetSource
import org.breezyweather.common.source.RadarSource

object LorenzAtlas : RadarSource, NonFreeNetSource {
    override val id = "lorenz_atlas"
    override val name = "Dark Sky · David Lorenz"

    const val INFO_URL = "https://djlorenz.github.io/astronomy/lp/"
    const val TILES = "https://djlorenz.github.io/astronomy/image_tiles/tiles2025/tile_{z}_{x}_{y}.png"
}
