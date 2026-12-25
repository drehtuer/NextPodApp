// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a screen reader goes on after a decision, and how long it can undo one (`UI.adoc` §12.12). */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxFocusTest : InboxTestHarness() {
    private val InboxViewModel.focused: String? get() = state.value.rowFocus?.episodeKey

    @Test
    fun `nothing is focused before the first decision`() = runTest {
        threeEpisodes()

        assertNull(inbox().focused)
    }

    @Test
    fun `after a decision the next row is focused, after the last one the row above`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.Triage("mid", EpisodeUiAction.MARK_AS_PLAYED))
        runCurrent()
        assertEquals("old", inbox.focused)

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("old", SwipeDirection.RIGHT))
        runCurrent()
        assertEquals("new", inbox.focused)
    }

    @Test
    fun `an action that decides nothing leaves the focus alone`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.Triage("mid", EpisodeUiAction.COPY_LINK))
        runCurrent()

        assertNull(inbox.focused)
    }

    @Test
    fun `after a selection the first row that is left below it is focused`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SelectionStarted("new"))
        inbox.onEvent(EpisodeListEvent.SelectionToggled("old"))
        inbox.onEvent(EpisodeListEvent.BulkConfirmed(EpisodeUiAction.MARK_AS_PLAYED, setOf("new", "old")))
        runCurrent()

        assertEquals("mid", inbox.focused)
    }

    @Test
    fun `selecting keeps the focus on the episode it started with`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SelectionStarted("mid"))
        runCurrent()

        assertEquals("mid", inbox.focused)
    }

    @Test
    fun `undo focuses the episode that came back, also for the second time`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        val serials =
            List(2) {
                inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))
                runCurrent()
                assertTrue(inbox.state.value.canUndo)
                inbox.onEvent(EpisodeListEvent.UndoRequested)
                runCurrent()
                assertFalse(inbox.state.value.canUndo)
                assertEquals("mid", inbox.focused)
                inbox.state.value.rowFocus?.serial
            }

        assertEquals("a repeated request must be told apart", 2, serials.toSet().size)
        assertEquals("the message must not outlive its undo", EpisodeListEffect.HideUndo, messages.last())
    }

    @Test
    fun `a longer time for undo applies to the decision and to its message`() = runTest {
        threeEpisodes()
        val inbox = inbox(undoWindowMs = 20_000)

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))
        advanceTimeBy(19_999)
        runCurrent()
        assertTrue(ledger.writes.isEmpty())
        assertTrue(inbox.state.value.canUndo)
        assertEquals(20_000L, (messages.single() as EpisodeListEffect.ShowUndo).windowMs)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(setOf("mid"), states().keys)
    }
}
