// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.model.port.SwipeAction
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.core.model.port.SwipeMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scenarios of the inbox about its rows, single decisions and refreshing. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest : InboxTestHarness() {
    @Test
    fun `episodes of several podcasts are listed, each with the name of its podcast`() = runTest {
        threeEpisodes()

        val rows = inbox().rows

        assertEquals(
            listOf("new" to "Alpha", "mid" to "Bravo", "old" to "Charlie"),
            rows.map {
                it.episodeKey to
                    it.feedTitle
            },
        )
        assertEquals(Duration.ofMinutes(30), rows.first().duration)
    }

    @Test
    fun `without a length the row shows the date alone`() = runTest {
        arrive("e", "a", pubDate = 0, durationMs = null)

        assertEquals("1 Jan 1970", inbox().rows.single().metaLine(java.time.ZoneOffset.UTC))
    }

    @Test
    fun `episodes without a date come last under a heading of their own`() = runTest {
        arrive("undated", "a", pubDate = null)
        arrive("dated", "b", pubDate = 5)

        val content = inbox().state.value.content as InboxUiState.Content.Episodes

        assertEquals(listOf("dated", "undated"), content.items.map { it.episodeKey })
        assertNull(content.sections.last().label)
    }

    @Test
    fun `a new episode in the background moves no row, but the number goes up`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        arrive("newest", "a", pubDate = 9)
        runCurrent()

        assertEquals(listOf("new", "mid", "old"), inbox.keys)
        assertEquals(4, inbox.state.value.undecidedCount)
    }

    @Test
    fun `an episode handled in another app keeps its place and says so`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        ledger.seedRow(ledgerRow("mid", LedgerState.HANDLED_REMOTELY))
        runCurrent()

        assertEquals(listOf("new", "mid", "old"), inbox.keys)
        assertEquals("Handled in another app", inbox.rows[1].statusLine())
        assertEquals(2, inbox.state.value.undecidedCount)
    }

    @Test
    fun `opening the inbox again lists what is new and drops what was handled elsewhere`() = runTest {
        threeEpisodes()
        val inbox = inbox()
        ledger.seedRow(ledgerRow("mid", LedgerState.HANDLED_REMOTELY))
        arrive("newest", "a", pubDate = 9)
        runCurrent()

        inbox.onEvent(InboxEvent.Reopened)
        runCurrent()

        assertEquals(listOf("newest", "new", "old"), inbox.keys)
    }

    @Test
    fun `an empty inbox shows new episodes at once`() = runTest {
        val inbox = inbox()
        assertEquals(InboxUiState.Content.AllDecided, inbox.state.value.content)
        assertEquals(0, inbox.state.value.undecidedCount)

        arrive("first", "a")
        runCurrent()

        assertEquals(listOf("first"), inbox.keys)
    }

    @Test
    fun `deciding on the last row lists the episodes that were held back`() = runTest {
        arrive("only", "a")
        val inbox = inbox()
        arrive("held back", "b")
        runCurrent()
        assertEquals(listOf("only"), inbox.keys)

        inbox.onEvent(EpisodeListEvent.Triage("only", EpisodeUiAction.MARK_AS_PLAYED))
        runCurrent()

        assertEquals(listOf("held back"), inbox.keys)
    }

    @Test
    fun `a decision on the episode's own screen takes the row out, withdrawing it brings the row back`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        ledger.seedRow(ledgerRow("mid", LedgerState.SKIPPED))
        runCurrent()
        assertEquals(listOf("new", "old"), inbox.keys)

        ledger.seedRow(ledgerRow("mid", LedgerState.UNPLAYED))
        runCurrent()
        assertEquals(listOf("new", "mid", "old"), inbox.keys)
    }

    @Test
    fun `a swipe takes the row out at once and offers undo, and writes only after five seconds`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))
        runCurrent()

        assertEquals(listOf("new", "old"), inbox.keys)
        assertEquals(2, inbox.state.value.undecidedCount)
        assertEquals(EpisodeListEffect.ShowUndo(EpisodeUiAction.DOWNLOAD, "Title of mid"), messages.single())
        assertTrue(ledger.writes.isEmpty())

        advanceTimeBy(UNDO_WINDOW_MS + 1)
        runCurrent()

        assertEquals(mapOf("mid" to LedgerState.QUEUED), states())
        assertEquals(listOf("mid" to false), scheduler.downloads)
        assertEquals(listOf("new", "old"), inbox.keys)
        assertEquals(2, inbox.state.value.undecidedCount)
    }

    @Test
    fun `the swipes follow the setting`() = runTest {
        settings.swipeMapping = SwipeMapping(right = SwipeAction.MARK_AS_PLAYED, left = SwipeAction.NONE)
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.LEFT))
        inbox.onEvent(EpisodeListEvent.SwipeCommitted("old", SwipeDirection.RIGHT))
        advanceTimeBy(UNDO_WINDOW_MS + 1)
        runCurrent()

        assertEquals(mapOf("old" to LedgerState.SKIPPED), states())
        assertEquals(listOf("new", "mid"), inbox.keys)
    }

    @Test
    fun `undo puts the episode back in its place, and nothing is downloaded or sent`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))
        inbox.onEvent(EpisodeListEvent.UndoRequested)
        advanceTimeBy(2 * UNDO_WINDOW_MS)
        runCurrent()

        assertEquals(listOf("new", "mid", "old"), inbox.keys)
        assertEquals(3, inbox.state.value.undecidedCount)
        assertTrue(ledger.writes.isEmpty())
        assertTrue(scheduler.downloads.isEmpty())
        assertEquals(0, syncTrigger.requests)
    }

    @Test
    fun `two quick swipes are both carried out, and undo means the second`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.SwipeCommitted("new", SwipeDirection.RIGHT))
        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))
        inbox.onEvent(EpisodeListEvent.UndoRequested)
        advanceTimeBy(2 * UNDO_WINDOW_MS)
        runCurrent()

        assertEquals(mapOf("new" to LedgerState.QUEUED), states())
        assertEquals(listOf("mid", "old"), inbox.keys)
    }

    @Test
    fun `leaving the inbox early carries the decision out`() = runTest {
        threeEpisodes()
        val inbox = inbox()
        inbox.onEvent(EpisodeListEvent.SwipeCommitted("mid", SwipeDirection.RIGHT))

        inbox.clearForTest()
        runCurrent()

        assertEquals(mapOf("mid" to LedgerState.QUEUED), states())
    }

    @Test
    fun `the menu decides without waiting`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.Triage("mid", EpisodeUiAction.MARK_AS_PLAYED))
        runCurrent()

        assertEquals(mapOf("mid" to LedgerState.SKIPPED), states())
        assertEquals(listOf("new", "old"), inbox.keys)
        assertEquals(EpisodeListEffect.ShowMessage(SnackbarText.BulkApplied(1)), messages.single())
    }

    @Test
    fun `opening an episode or copying its link decides nothing`() = runTest {
        threeEpisodes()
        val inbox = inbox()

        inbox.onEvent(EpisodeListEvent.RowClicked("mid"))
        inbox.onEvent(EpisodeListEvent.Triage("mid", EpisodeUiAction.COPY_LINK))
        runCurrent()

        assertEquals(EpisodeListEffect.OpenDetail("mid"), messages.first())
        assertEquals(listOf("new", "mid", "old"), inbox.keys)
        assertTrue(ledger.writes.isEmpty())
    }

    @Test
    fun `a refresh lists new episodes when it is done, not before`() = runTest {
        threeEpisodes()
        val inbox = inbox()
        scheduler.inFlightRefresh = CompletableDeferred()
        backgroundScope.launch { refresh.run() }
        arrive("newest", "a", pubDate = 9)
        runCurrent()
        assertEquals(listOf("new", "mid", "old"), inbox.keys)

        scheduler.completeRefresh()
        runCurrent()

        assertEquals(listOf("newest", "new", "mid", "old"), inbox.keys)
        assertEquals(listOf("sync", "refresh"), scheduler.order)
        assertEquals("every feed, not one", listOf<String?>(null), scheduler.refreshes)
    }

    /** CLAUDE.md §1: nothing is downloaded, and nothing sent, that the user did not ask for. */
    @Test
    fun `500 new episodes start no download and send no decision`() = runTest {
        val inbox = inbox()
        repeat(500) { arrive("e$it", listOf("a", "b", "c")[it % 3], pubDate = it.toLong()) }
        runCurrent()

        refresh.run()
        inbox.onEvent(InboxEvent.Reopened)
        advanceTimeBy(2 * UNDO_WINDOW_MS)
        runCurrent()

        assertEquals(500, inbox.rows.size)
        assertTrue(ledger.writes.isEmpty())
        assertTrue(scheduler.downloads.isEmpty())
        assertEquals("no pass for a decision", 0, syncTrigger.requests)
        assertEquals("only the refresh itself syncs", 1, scheduler.syncs)
    }
}
