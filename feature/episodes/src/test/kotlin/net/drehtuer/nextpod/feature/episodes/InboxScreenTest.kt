// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.inboxOf
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The rows of the inbox, selecting and the confirmation. */
@RunWith(RobolectricTestRunner::class)
class InboxScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen = StartScreenHarness()

    private fun show() = compose.setContent { screen.Content() }

    private fun nothingForAll() = listOf("Select all", "Download all").forEach {
        compose.onAllNodes(hasText(it, substring = true)).assertCountEquals(0)
        compose.onAllNodes(hasContentDescription(it, substring = true)).assertCountEquals(0)
    }

    @Test
    fun `a row names the title, the podcast, the date and the length`() {
        screen.inbox = inboxOf(row("a"), row("undated", publishedAt = null))
        show()

        compose.onNodeWithText("Title of a").assertIsDisplayed()
        compose.onNode(hasText("Hafenfunk") and hasText("25 Dec · 48 min")).assertIsDisplayed()
        compose.onNodeWithText("December 2026").assertIsDisplayed()
        compose.onNodeWithText("Date unknown").assertIsDisplayed()
    }

    @Test
    fun `a row handled in another app says so`() {
        screen.inbox = inboxOf(row("a").copy(ledgerState = LedgerState.HANDLED_REMOTELY))
        show()

        compose.onNodeWithText("Handled in another app").assertIsDisplayed()
    }

    @Test
    fun `swiping a row and choosing from its menu decide on it`() {
        show()

        compose.onNodeWithText("Title of a").performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Actions for Title of b").performClick()
        compose.onNodeWithText("Mark as played").performClick()

        assertEquals(
            listOf(
                EpisodeListEvent.SwipeCommitted("a", SwipeDirection.RIGHT),
                EpisodeListEvent.Triage("b", EpisodeUiAction.MARK_AS_PLAYED),
            ),
            screen.inboxEvents,
        )
    }

    /** Android's back gesture starts at the edge. A row that began there would take it for a swipe. */
    @Test
    fun `rows keep away from the edges of the screen`() {
        show()

        assertTrue(compose.onNodeWithText("Title of a").getUnclippedBoundsInRoot().left.value >= 16f)
    }

    @Test
    fun `selecting starts with a long press, or with an action of the screen reader`() {
        show()
        compose.onNodeWithText("Title of a").performTouchInput { longClick() }
        val spoken =
            compose.onNodeWithText("Title of b").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions)
        compose.runOnIdle { spoken.orEmpty().single { it.label == "Select" }.action() }

        assertEquals(
            listOf(EpisodeListEvent.SelectionStarted("a"), EpisodeListEvent.SelectionStarted("b")),
            screen.inboxEvents,
        )
    }

    @Test
    fun `while selecting there is a count and two actions, but nothing for all episodes`() {
        nothingForAllInMenu()
        screen.inbox = inboxOf(row("a"), row("b"), row("c")).copy(selection = Selection(setOf("a", "b", "c"), 3))
        compose.waitForIdle()

        compose.onNodeWithText("3 selected").assertIsDisplayed()
        compose.onAllNodes(hasText("Podcasts")).assertCountEquals(0)
        nothingForAll()
        compose.onNodeWithText("Mark as played").performClick()
        compose.onNodeWithText("Download").performClick()

        assertEquals(
            listOf(
                EpisodeListEvent.SelectionActionRequested(EpisodeUiAction.MARK_AS_PLAYED),
                EpisodeListEvent.SelectionActionRequested(EpisodeUiAction.DOWNLOAD),
            ),
            screen.inboxEvents,
        )
    }

    @Test
    fun `after selecting at the top, the line about the sync is in view again`() {
        screen.inbox = inboxOf(*Array(30) { row("e$it") })
        show()
        screen.inbox = screen.inbox.copy(selection = Selection(setOf("e0"), 30))
        compose.waitForIdle()

        screen.inbox = screen.inbox.copy(selection = null)
        compose.waitForIdle()

        compose.onNodeWithText("Synced 10 min ago").assertIsDisplayed()
    }

    private fun nothingForAllInMenu() {
        show()
        compose.onNodeWithContentDescription("Actions for Title of a").performClick()
        nothingForAll()
    }

    private fun ask(action: EpisodeUiAction, bytes: Long? = 145_000_000, free: Long? = null) {
        val preview = BulkPreview(listOf("a", "b", "c"), emptyList(), bytes, free)
        screen.inbox =
            screen.inbox.copy(
                selection = Selection(setOf("a", "b", "c"), 3),
                confirmation = InboxConfirmation(action, preview, listOf("Hafenfunk", "Küchenlabor", "Gleis 9")),
            )
        show()
    }

    @Test
    fun `the question before downloading names number, podcasts and size`() {
        ask(EpisodeUiAction.DOWNLOAD)

        compose.onNodeWithText("Download 3 episodes?").assertIsDisplayed()
        compose.onNode(hasText("From 3 podcasts: Hafenfunk, Küchenlabor and Gleis 9. About", substring = true))
            .assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(listOf<InboxEvent>(EpisodeListEvent.SelectionActionDismissed), screen.inboxEvents)
    }

    @Test
    fun `too little space is warned about, an unknown size is left out`() {
        ask(EpisodeUiAction.DOWNLOAD, free = 1_000_000)
        compose.onNode(hasText("some episodes may not fit", substring = true)).assertIsDisplayed()

        val question = checkNotNull(screen.inbox.confirmation)
        screen.inbox =
            screen.inbox.copy(confirmation = question.copy(preview = question.preview.copy(estimatedBytes = null)))
        compose.waitForIdle()
        compose.onAllNodes(hasText("About", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `the question before marking as played says that Nextcloud is told`() {
        ask(EpisodeUiAction.MARK_AS_PLAYED)

        compose.onNodeWithText("Mark 3 episodes as played?").assertIsDisplayed()
        compose.onNode(hasText("sent to Nextcloud", substring = true)).assertIsDisplayed()
    }
}
