// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same as [InboxFocusTest] for the episodes of one podcast, where a decided row may also stay. */
@OptIn(ExperimentalCoroutinesApi::class)
class EpisodeListFocusTest : EpisodeListTestHarness() {
    private val EpisodeListViewModel.focused: String? get() = state.value.rowFocus?.episodeKey

    private fun EpisodeListViewModel.keyAt(index: Int): String =
        (state.value.content as EpisodeListUiState.Content.Episodes).items[index].episodeKey

    private fun threeEpisodes() = listOf("e1", "e2", "e3").forEach { seed(episode(it)) }

    @Test
    fun `a decision goes on to the next row, and undo comes back`() = runTest {
        threeEpisodes()
        val vm = viewModel()
        runCurrent()
        val (first, second) = vm.keyAt(0) to vm.keyAt(1)

        vm.onEvent(EpisodeListEvent.SwipeCommitted(first, SwipeDirection.RIGHT))
        runCurrent()
        assertEquals(second, vm.focused)

        vm.onEvent(EpisodeListEvent.UndoRequested)
        runCurrent()
        assertEquals(first, vm.focused)
    }

    @Test
    fun `selecting keeps the focus on the episode it started with`() = runTest {
        threeEpisodes()
        val vm = viewModel()
        runCurrent()
        val second = vm.keyAt(1)

        vm.onEvent(EpisodeListEvent.SelectionStarted(second))
        runCurrent()

        assertEquals(second, vm.focused)
    }

    @Test
    fun `the menu and a selection go on to the next row too`() = runTest {
        threeEpisodes()
        val vm = viewModel()
        runCurrent()
        val (first, second, third) = List(3) { vm.keyAt(it) }

        vm.onEvent(EpisodeListEvent.Triage(first, EpisodeUiAction.MARK_AS_PLAYED))
        runCurrent()
        assertEquals(second, vm.focused)

        vm.onEvent(EpisodeListEvent.BulkConfirmed(EpisodeUiAction.DOWNLOAD, setOf(second)))
        runCurrent()
        assertEquals(third, vm.focused)
    }

    @Test
    fun `in the list of all episodes the decided row stays, and so does the focus`() = runTest {
        threeEpisodes()
        val vm = viewModel(EpisodeFilter.ALL)
        runCurrent()

        vm.onEvent(EpisodeListEvent.Triage(vm.keyAt(0), EpisodeUiAction.MARK_AS_PLAYED))
        runCurrent()

        assertNull(vm.focused)
    }
}
