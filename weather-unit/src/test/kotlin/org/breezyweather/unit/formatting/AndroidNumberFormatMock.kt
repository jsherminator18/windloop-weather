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

package org.breezyweather.unit.formatting

import android.icu.text.NumberFormat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import java.util.Locale
import java.text.NumberFormat as JavaNumberFormat

/**
 * Android's NumberFormat is an empty stub in local unit tests. Replace it with Java's equivalent, so that tests can
 * check the locale and decimals we ask for. Call `unmockkStatic(NumberFormat::class)` after the test.
 */
internal fun mockAndroidNumberFormat() {
    mockkStatic(NumberFormat::class)
    every { NumberFormat.getNumberInstance(any<Locale>()) } answers {
        val javaFormat = JavaNumberFormat.getNumberInstance(firstArg<Locale>())
        mockk<NumberFormat> {
            every { maximumFractionDigits = any() } answers { javaFormat.maximumFractionDigits = firstArg() }
            every { format(any<Any>()) } answers { javaFormat.format(firstArg<Any>()) }
        }
    }
}
