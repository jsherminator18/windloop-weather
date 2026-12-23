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

package org.breezyweather.domain.settings

import android.content.Context
import android.content.SharedPreferences
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class SettingsManagerTest {
    @Test
    fun updateOptionsFollowAutomaticChecksUntilChanged() {
        val saved = mutableMapOf<String, Boolean>()
        val preferences = mockk<SharedPreferences>()
        every { preferences.getBoolean(any(), any()) } answers {
            saved[firstArg<String>()] ?: secondArg<Boolean>()
        }
        every { preferences.getString(any(), any()) } returns null
        val context = mockk<Context>()
        every { context.packageName } returns "org.breezyweather.test"
        every { context.getSharedPreferences(any(), any()) } returns preferences
        val settings = SettingsManager.getInstance(context)

        settings.isBetaAutoInstallEnabled shouldBe false
        settings.isAppUpdateNotificationEnabled shouldBe false

        // An existing install with automatic checks on and no saved choice for the other options
        saved["app_update_check_switch"] = true
        settings.isBetaAutoInstallEnabled shouldBe true
        settings.isAppUpdateNotificationEnabled shouldBe true

        // Explicit choices are kept
        saved["beta_auto_install"] = false
        saved["app_update_notification_switch"] = false
        settings.isBetaAutoInstallEnabled shouldBe false
        settings.isAppUpdateNotificationEnabled shouldBe false
    }
}
