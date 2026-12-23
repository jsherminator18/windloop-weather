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

package org.breezyweather.ui.search

import android.app.Application
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<SearchActivityRepository>(relaxed = true) {
        every { lastSelectedLocationSearchSource } returns "openmeteo"
    }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun verifySearches(query: String, count: Int) {
        verify(exactly = count) { repository.searchLocationList(any(), query, any(), any()) }
    }

    @Test
    fun `typing searches only the latest text once typing pauses`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(mockk<Application>(relaxed = true), repository)
        viewModel.requestLocationListWhileTyping("Par")
        advanceTimeBy(SearchViewModel.TYPING_PAUSE_MILLIS - 1)
        viewModel.requestLocationListWhileTyping("Paris ")
        advanceTimeBy(SearchViewModel.TYPING_PAUSE_MILLIS - 1)
        verifySearches("Paris", 0)
        advanceTimeBy(1)
        runCurrent()
        verifySearches("Paris", 1)
        verifySearches("Par", 0)
    }

    @Test
    fun `text that is too short cancels the pending search`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(mockk<Application>(relaxed = true), repository)
        viewModel.requestLocationListWhileTyping("Paris")
        viewModel.requestLocationListWhileTyping("Pa")
        advanceTimeBy(SearchViewModel.TYPING_PAUSE_MILLIS * 2)
        verify(exactly = 0) { repository.searchLocationList(any(), any(), any(), any()) }
        viewModel.listResource.value shouldBe Pair(emptyList(), LoadableLocationStatus.SUCCESS)
    }

    @Test
    fun `pressing search replaces the pending search`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(mockk<Application>(relaxed = true), repository)
        viewModel.requestLocationListWhileTyping("Paris")
        viewModel.requestLocationList("Paris")
        advanceTimeBy(SearchViewModel.TYPING_PAUSE_MILLIS * 2)
        verifySearches("Paris", 1)
    }
}
