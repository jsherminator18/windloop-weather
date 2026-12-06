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

package org.breezyweather.sources.librewxr

import breezyweather.domain.radar.model.RadarColorScheme
import java.security.MessageDigest

internal data class LibreWxrLegend(val firstDbz: Int, val colors: List<Int>)

internal class LibreWxrColorTable private constructor(
    private val names: List<String>,
    private val rainRows: List<List<String>>,
) {
    fun legend(scheme: RadarColorScheme): LibreWxrLegend? {
        val index = scheme.replacePath.toIntOrNull() ?: return null
        if (names.getOrNull(index) != scheme.name) return null
        val colors = rainRows.map { row ->
            val rgba = row.getOrNull(index + 1)?.takeIf { it.length == 9 && it.startsWith('#') }
                ?.substring(1)?.toLongOrNull(16) ?: return null
            Integer.rotateRight(rgba.toInt(), 8) // Published RGBA to Android ARGB.
        }
        val first = colors.indexOfFirst { it ushr 24 != 0 }
        val last = colors.indexOfLast { it ushr 24 != 0 }
        if (first < 0 || first == last) return null
        return LibreWxrLegend(FIRST_DBZ + first, colors.subList(first, last + 1))
    }

    companion object {
        private const val RAIN_ROW_COUNT = 128
        private const val FIRST_DBZ = -32

        fun verified(bytes: ByteArray, expectedVersion: String): LibreWxrColorTable? {
            // /health reports the first 12 hex digits of the active table's SHA-256.
            val version = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString().take(12)
            if (version != expectedVersion) return null

            val rows = bytes.decodeToString().trimEnd().lines()
            if (rows.size != 1 + RAIN_ROW_COUNT * 2) return null
            val names = rows.first().split(',').drop(1).map { it.trim() }
            // Current palette names are unquoted. Decline future schemas we can't read.
            if (names.isEmpty() || names.any { it.isEmpty() || '"' in it }) return null
            // Radar tiles request /1_0.png, which uses the rain block for all reflectivity.
            val rainRows = rows.subList(1, 1 + RAIN_ROW_COUNT).map { it.split(',') }
            if (rainRows.withIndex().any { (index, row) ->
                    row.size != names.size + 1 || row[0].toIntOrNull() != FIRST_DBZ + index
                }
            ) {
                return null
            }
            return LibreWxrColorTable(names, rainRows)
        }
    }
}
