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

package org.breezyweather.background.updater

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AppUpdateCheckerTest {
    @Test
    fun notifiesStraightAwayWithoutSilentUpdates() {
        shouldNotifyOfUpdate(silent = false, silentTriedFromVersion = 0, installedVersion = 10) shouldBe true
    }

    @Test
    fun givesSilentUpdateAChanceFirst() {
        shouldNotifyOfUpdate(silent = true, silentTriedFromVersion = 0, installedVersion = 10) shouldBe false
        // The previous silent update worked, so the installed version has changed since.
        shouldNotifyOfUpdate(silent = true, silentTriedFromVersion = 9, installedVersion = 10) shouldBe false
    }

    @Test
    fun notifiesIfSilentUpdateHasNotInstalledByTheNextCheck() {
        shouldNotifyOfUpdate(silent = true, silentTriedFromVersion = 10, installedVersion = 10) shouldBe true
    }
}
