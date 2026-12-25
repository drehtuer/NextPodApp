// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.core.model.LedgerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scenarios of the inbox about ticking episodes and confirming. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxSelectionTest : InboxTestHarness() {
    private fun TestScope.inboxWithAllTicked(): InboxViewModel {
        val inbox = inbox()
        inbox.onEvent(EpisodeListEvent.SelectionStarted("new"))
        inbox.onEvent(EpisodeListEvent.SelectionToggled("mid"))
        inbox.onEvent(EpisodeListEvent.SelectionToggled("old"))
        runCurrent()
        return inbox
    }

    private fun TestScope.ask(inbox: InboxViewModel, action: EpisodeUiAction): InboxConfirmation {
        inbox.onEvent(EpisodeListEvent.SelectionActionRequested(action))
        runCurrent()
        return checkNotNull(inbox.state.value.confirmation)
    }

    private fun TestScope.confirm(inbox: InboxViewModel, question: InboxConfirmation) {
        inbox.onEvent(EpisodeListEvent.BulkConfirmed(question.action, question.preview.episodeKeys.toSet()))
        runCurrent()
    }

    @Test
    fun `downloading names the number, the podcasts and the size, and starts only when confirmed`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()
        assertEquals(setOf("new", "mid", "old"), inbox.state.value.selection?.keys)

        val question = ask(inbox, EpisodeUiAction.DOWNLOAD)

        assertEquals(3, question.preview.count)
        assertEquals(setOf("Alpha", "Bravo", "Charlie"), question.podcasts.toSet())
        assertNotNull(question.preview.estimatedBytes)
        assertTrue("nothing is written before the user confirms", ledger.writes.isEmpty())
        assertTrue(scheduler.downloads.isEmpty())

        confirm(inbox, question)

        assertEquals(setOf("new", "mid", "old"), scheduler.downloads.map { it.first }.toSet())
        assertNull(inbox.state.value.selection)
        assertNull(inbox.state.value.confirmation)
        assertEquals(InboxUiState.Content.AllDecided, inbox.state.value.content)
        assertEquals(EpisodeListEffect.ShowMessage(SnackbarText.Queued(3)), messages.single())
    }

    @Test
    fun `marking as played asks too, and downloads nothing`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()

        val question = ask(inbox, EpisodeUiAction.MARK_AS_PLAYED)
        assertEquals(EpisodeUiAction.MARK_AS_PLAYED, question.action)
        confirm(inbox, question)

        assertEquals(setOf(LedgerState.SKIPPED), states().values.toSet())
        assertTrue(scheduler.downloads.isEmpty())
        assertEquals(EpisodeListEffect.ShowMessage(SnackbarText.BulkApplied(3)), messages.single())
    }

    @Test
    fun `cancelling writes nothing and keeps the selection`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()
        ask(inbox, EpisodeUiAction.DOWNLOAD)

        inbox.onEvent(EpisodeListEvent.SelectionActionDismissed)
        runCurrent()

        assertNull(inbox.state.value.confirmation)
        assertEquals(3, inbox.state.value.selection?.keys?.size)
        assertTrue(ledger.writes.isEmpty())
    }

    @Test
    fun `too little space is a warning, and downloading stays possible`() = runTest {
        threeEpisodes()
        spaceProbe.freeBytes = 1
        val inbox = inboxWithAllTicked()

        val question = ask(inbox, EpisodeUiAction.DOWNLOAD)
        assertTrue(question.preview.exceedsFreeSpace)
        confirm(inbox, question)

        assertEquals(3, scheduler.downloads.size)
    }

    @Test
    fun `no size is named when a length is unknown`() = runTest {
        threeEpisodes()
        arrive("unknown", "a", pubDate = 0, durationMs = null)
        val inbox = inboxWithAllTicked()
        inbox.onEvent(EpisodeListEvent.SelectionToggled("unknown"))

        val question = ask(inbox, EpisodeUiAction.DOWNLOAD)

        assertNull(question.preview.estimatedBytes)
        assertFalse(question.preview.exceedsFreeSpace)
    }

    @Test
    fun `an episode handled while the dialog is open is left out, and the message says two`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()
        val question = ask(inbox, EpisodeUiAction.DOWNLOAD)

        ledger.seedRow(ledgerRow("mid", LedgerState.HANDLED_REMOTELY))
        confirm(inbox, question)

        assertEquals(setOf("new", "old"), scheduler.downloads.map { it.first }.toSet())
        assertEquals(EpisodeListEffect.ShowMessage(SnackbarText.Queued(2)), messages.single())
        assertEquals("the other one keeps its place", listOf("mid"), inbox.keys)
    }

    @Test
    fun `if all were handled meanwhile, the message says that instead of a zero`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()
        val question = ask(inbox, EpisodeUiAction.DOWNLOAD)

        listOf("new", "mid", "old").forEach { ledger.seedRow(ledgerRow(it, LedgerState.HANDLED_REMOTELY)) }
        confirm(inbox, question)

        assertTrue(scheduler.downloads.isEmpty())
        assertEquals(EpisodeListEffect.ShowMessage(SnackbarText.AlreadyHandled), messages.single())
    }

    @Test
    fun `the list is not taken again while episodes are being ticked`() = runTest {
        threeEpisodes()
        val inbox = inboxWithAllTicked()
        arrive("newest", "a", pubDate = 9)

        inbox.onEvent(InboxEvent.Reopened)
        runCurrent()
        assertEquals(listOf("new", "mid", "old"), inbox.keys)

        inbox.onEvent(EpisodeListEvent.SelectionCleared)
        runCurrent()
        assertEquals(listOf("newest", "new", "mid", "old"), inbox.keys)
    }
}
