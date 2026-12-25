// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import java.time.Duration
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.SyncProblem
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.EMPTY
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.inboxOf
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The two tabs, what is said above them, and why a list is empty. */
@RunWith(RobolectricTestRunner::class)
class StartScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val screen = StartScreenHarness()

    private fun show() = compose.setContent { screen.Content() }

    private fun nowhere(text: String) =
        compose.onAllNodes(hasText(text, substring = true, ignoreCase = true)).assertCountEquals(0)

    private fun shown(text: String) = compose.onNodeWithText(text, substring = true).assertIsDisplayed()

    @Test
    fun `the app opens with the inbox and its number`() {
        show()

        compose.onNode(hasText("Inbox")).assertIsSelected()
        compose.onNodeWithContentDescription("2 episodes to decide", useUnmergedTree = true).assertIsDisplayed()
        shown("Title of a")
        shown("Synced 10 min ago")
    }

    @Test
    fun `without undecided episodes the tab has no number`() {
        screen.inbox = EMPTY
        show()

        compose.onAllNodesWithContentDescription("to decide", substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `coming back from a podcast shows the same tab at the same position`() {
        screen.podcasts = PodcastListUiState(List(60) { FeedUi("p$it", "Podcast $it", undecidedCount = 1) })
        var away by mutableStateOf(false)
        compose.setContent {
            // What the navigation does with a destination that another one covers.
            val destinations = rememberSaveableStateHolder()
            if (away) {
                destinations.SaveableStateProvider("podcast") {}
            } else {
                destinations.SaveableStateProvider("start") { screen.Content() }
            }
        }
        compose.onNodeWithText("Podcasts").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Podcast 40"))
        compose.onNodeWithText("Podcast 40").performClick()
        assertEquals(listOf("p40"), screen.openedPodcasts)

        away = true
        compose.waitForIdle()
        away = false
        compose.waitForIdle()

        compose.onNodeWithText("Podcasts").assertIsSelected()
        compose.onNodeWithText("Podcast 40").assertIsDisplayed()
    }

    @Test
    fun `switching the tab keeps the position in the inbox`() {
        screen.inbox = inboxOf(*Array(60) { row("e$it") })
        show()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Title of e40"))

        compose.onNodeWithText("Podcasts").performClick()
        compose.onNodeWithText("Inbox").performClick()

        compose.onNodeWithText("Title of e40").assertIsDisplayed()
    }

    @Test
    fun `the system's back leaves the app from either tab, but first ends a selection`() {
        show()
        val back = compose.activity.onBackPressedDispatcher
        assertFalse("inbox", back.hasEnabledCallbacks())
        compose.onNodeWithText("Podcasts").performClick()
        compose.waitForIdle()
        assertFalse("podcasts", back.hasEnabledCallbacks())

        compose.onNodeWithText("Inbox").performClick()
        screen.inbox = screen.inbox.copy(selection = Selection(setOf("a"), 2))
        compose.waitForIdle()
        compose.runOnUiThread { back.onBackPressed() }

        assertEquals(listOf<InboxEvent>(EpisodeListEvent.SelectionCleared), screen.inboxEvents)
    }

    @Test
    fun `pulling down refreshes from either tab`() {
        show()
        listOf("Inbox" to "Title of a", "Podcasts" to "Hafenfunk").forEach { (tab, row) ->
            compose.onNodeWithText(tab).performClick()
            compose.onAllNodesWithText(row)[0].performTouchInput {
                swipeDown(startY = centerY, endY = centerY + PULL_DISTANCE_PX)
            }
            compose.waitForIdle()
        }

        assertEquals(2, screen.refreshes)
    }

    @Test
    fun `offline is said above a list that stays usable`() {
        screen.start = screen.start.copy(isOffline = true, unsent = 3)
        show()

        shown("No network connection")
        shown("3 decisions will be sent to Nextcloud later.")
        nowhere("Synced")
        compose.onNodeWithText("Title of a").performClick()
        assertEquals(listOf<InboxEvent>(EpisodeListEvent.RowClicked("a")), screen.inboxEvents)
    }

    @Test
    fun `a rejected login names the unsent decisions and offers to connect again`() {
        screen.start = screen.start.copy(loginRejected = true, unsent = 3)
        show()

        shown("Nextcloud rejected the login")
        shown("Connect again to send your 3 decisions. Nothing is lost.")
        compose.onNodeWithText("Connect again").performClick()
        assertEquals(listOf(StartTarget.CONNECT), screen.opened)
        compose.onNodeWithContentDescription("Activity, sync problem").assertIsDisplayed()
    }

    @Test
    fun `a folder that is gone names the waiting downloads and offers to choose one`() {
        screen.start =
            screen.start.copy(
                paused = QueueStatus.PauseCause.FOLDER_REVOKED,
                waitingDownloads = 2,
                downloadsRunning = true,
            )
        show()

        shown("Downloads paused")
        shown("The download folder is not available. 2 downloads are waiting.")
        compose.onNodeWithText("Choose folder").performClick()
        assertEquals(listOf(StartTarget.DOWNLOAD_FOLDER), screen.opened)
        shown("Title of a")
    }

    @Test
    fun `a full folder leads to the downloads`() {
        screen.start = screen.start.copy(paused = QueueStatus.PauseCause.DISK_FULL, waitingDownloads = 1)
        show()

        shown("The download folder is full. 1 download is waiting.")
        compose.onNodeWithText("Show downloads").performClick()
        assertEquals(listOf(StartTarget.ACTIVITY), screen.opened)
    }

    @Test
    fun `the line about the sync follows what happens`() {
        show()
        val cases =
            listOf(
                screen.start.copy(isRefreshing = true) to "Syncing",
                screen.start.copy(unsent = 1) to "1 decision still to send",
                screen.start.copy(lastSync = LastSync(NOW, SyncProblem.FAILED)) to "The last sync failed",
                screen.start.copy(lastSync = LastSync()) to "Never synced",
            )
        cases.forEach { (state, text) ->
            screen.start = state
            compose.waitForIdle()
            shown(text)
        }
    }

    @Test
    fun `before Nextcloud is connected the app explains itself, without tabs`() {
        screen.start = StartUiState(stage = StartStage.NOT_CONNECTED)
        screen.inbox = EMPTY
        show()

        shown("Your podcasts from Nextcloud")
        nowhere("Inbox")
        compose.onAllNodesWithContentDescription("Activity").assertCountEquals(0)
        compose.onNodeWithText("Connect Nextcloud").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        assertEquals(listOf(StartTarget.CONNECT, StartTarget.SETTINGS), screen.opened)
    }

    @Test
    fun `an unfinished setup shows its steps above the list`() {
        screen.start = screen.start.copy(setup = SetupSteps("cloud.example.org", "Podcast/20261222_Title.mp3"))
        show()

        shown("Finish setting up")
        shown("cloud.example.org")
        compose.onNodeWithText("Choose folder").performClick()
        compose.onNodeWithText("Check file names (optional)").performClick()
        assertEquals(listOf(StartTarget.DOWNLOAD_FOLDER, StartTarget.NAMING), screen.opened)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Title of b"))
    }

    @Test
    fun `without subscriptions it points to Nextcloud and offers no way to add one here`() {
        screen.start = screen.start.copy(stage = StartStage.NO_SUBSCRIPTIONS)
        screen.inbox = EMPTY
        screen.podcasts = PodcastListUiState(emptyList())
        show()

        listOf("Inbox", "Podcasts").forEach { tab ->
            compose.onNodeWithText(tab).performClick()
            shown("No subscriptions found")
            shown("Add feeds in Nextcloud, then refresh here.")
            compose.onNodeWithText("Refresh").performClick()
            nowhere("add podcast")
            nowhere("add feed ")
        }
        assertEquals(2, screen.refreshes)
        assertTrue(screen.opened.isEmpty())
    }

    @Test
    fun `an empty inbox gives its own reason in each case`() {
        screen.inbox = EMPTY
        show()
        listOf(
            StartStage.READY to "All caught up",
            StartStage.NOTHING_FETCHED to "No episodes loaded yet",
            StartStage.SUBSCRIPTIONS_UNKNOWN to "Your subscriptions could not be loaded",
        ).forEach { (stage, text) ->
            screen.start = screen.start.copy(stage = stage)
            compose.waitForIdle()
            shown(text)
        }

        screen.start = screen.start.copy(stage = StartStage.LOADING)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Loading Inbox").assertIsDisplayed()
    }

    @Test
    fun `all caught up leads to the podcasts`() {
        screen.inbox = EMPTY
        show()

        compose.onNodeWithText("Show podcasts").performClick()

        compose.onNodeWithText("Podcasts").assertIsSelected()
        shown("Hafenfunk")
    }

    @Test
    fun `the podcasts have numbers, a dash for one never fetched, and no filter`() {
        screen.podcasts =
            PodcastListUiState(
                listOf(
                    FeedUi("p1", "Hafenfunk", undecidedCount = 5, activeDownloads = 2),
                    FeedUi("p2", "Der Podcast", lastRefreshedAt = NOW.minus(Duration.ofHours(2)), undecidedCount = 0),
                    FeedUi("https://example.org/feed.xml", title = null),
                ),
            )
        show()
        compose.onNodeWithText("Podcasts").performClick()

        shown("2 downloading")
        shown("Der Podcast")
        shown("Refreshed 2 h ago")
        shown("https://example.org/feed.xml")
        shown("Never refreshed")
        shown("–")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("5 episodes to decide in 1 podcast"))
        nowhere("With new episodes")
        nowhere("All podcasts")
    }
}
