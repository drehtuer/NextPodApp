// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.activity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.time.Instant
import net.drehtuer.nextpod.core.model.ErrorCause
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.feature.episodes.DownloadProgress
import net.drehtuer.nextpod.feature.episodes.EpisodeUi
import net.drehtuer.nextpod.feature.episodes.FailureUi
import net.drehtuer.nextpod.feature.episodes.QueueStatus
import net.drehtuer.nextpod.feature.episodes.WaitReason
import net.drehtuer.nextpod.feature.settings.SyncSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * S7's rendering. Two rules get most of the attention: it is **not a file manager** (no delete, no
 * open-file, no existence check), and a failure the user must fix offers the fix, never a Retry.
 */
@RunWith(RobolectricTestRunner::class)
class ActivityScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<ActivityEvent>()
    private val now = Instant.parse("2026-08-02T12:00:00Z")

    private fun episode(
        key: String = "e1",
        ledgerState: LedgerState? = null,
        progress: DownloadProgress? = null,
        failure: FailureUi? = null,
    ) = EpisodeUi(
        episodeKey = key,
        feedUrl = "https://example.org/feed.xml",
        feedTitle = "Der Podcast",
        title = "Die Elbe von unten",
        artworkUrl = null,
        publishedAt = null,
        duration = null,
        descriptionSnippet = "",
        ledgerState = ledgerState,
        progress = progress,
        lastError = failure,
    )

    private fun render(state: ActivityUiState) {
        compose.setContent {
            ActivityScreen(state = state, onEvent = { events += it }, onBack = {}, now = now)
        }
    }

    @Test
    fun `an idle app says so instead of showing empty group headings`() {
        render(ActivityUiState())

        compose.onNodeWithText("Nothing is downloading").assertIsDisplayed()
        compose.onAllNodes(hasText("Downloading")).assertCountEquals(0)
        compose.onAllNodes(hasText("Failed")).assertCountEquals(0)
    }

    @Test
    fun `a downloading row with live progress draws the percentage`() {
        render(
            ActivityUiState(
                downloading =
                listOf(
                    episode(ledgerState = LedgerState.DOWNLOADING, progress = DownloadProgress(620, 1_000)),
                ),
            ),
        )

        compose.onNodeWithContentDescription("downloading, 62 percent").assertIsDisplayed()
    }

    @Test
    fun `a downloading row with no live progress says resuming, not zero percent`() {
        // After process death WorkManager's progress is gone (UI.adoc §B7).
        render(ActivityUiState(downloading = listOf(episode(ledgerState = LedgerState.DOWNLOADING))))

        compose.onNodeWithContentDescription("resuming").assertIsDisplayed()
    }

    @Test
    fun `a queued row says what it is waiting for`() {
        render(
            ActivityUiState(
                queued = listOf(QueuedUi(episode(ledgerState = LedgerState.QUEUED), WaitReason.WIFI)),
            ),
        )

        compose.onNodeWithText("Waiting for Wi-Fi").assertIsDisplayed()
    }

    @Test
    fun `a folder failure offers Choose folder, never Retry`() {
        // architecture §11 again, on a third screen — reusing FailureUi.remedy is what keeps them agreeing.
        render(
            ActivityUiState(
                failed =
                listOf(
                    episode(
                        ledgerState = LedgerState.ERROR,
                        failure = FailureUi(ErrorCause.FOLDER_UNAVAILABLE, "folder gone", 1, retryable = false),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Choose folder").assertIsDisplayed()
        compose.onAllNodes(hasText("Retry")).assertCountEquals(0)
    }

    @Test
    fun `a network failure does offer Retry, with the message verbatim`() {
        render(
            ActivityUiState(
                failed =
                listOf(
                    episode(
                        ledgerState = LedgerState.ERROR,
                        failure = FailureUi(ErrorCause.NETWORK, "connection reset", 2, retryable = true),
                    ),
                ),
            ),
        )

        compose.onNode(hasText("connection reset", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()

        assertTrue(events.contains(ActivityEvent.RetryClicked("e1")))
    }

    @Test
    fun `Sync now is disabled offline, with the reason on screen`() {
        render(
            ActivityUiState(
                sync = SyncUi(canSyncNow = false, blockedReason = BlockedReason.OFFLINE),
            ),
        )

        compose.onNodeWithText("Sync now").assertIsNotEnabled()
        compose.onNode(hasText("No network connection", substring = true)).assertIsDisplayed()
    }

    @Test
    fun `the sync line distinguishes nothing-to-do from things-stuck`() {
        val synced = SyncUi(lastSync = LastSync(now.minusSeconds(600)))

        assertEquals(SyncSummary("Synced 10 min ago", "Everything has been sent"), synced.summary(now))
        assertEquals(
            SyncSummary("3 decisions still to send", "Last synced 10 min ago"),
            synced.copy(outboxDepth = 3).summary(now),
        )
        assertEquals(SyncSummary("Never synced", null), SyncUi().summary(now))
    }

    @Test
    fun `a delivered file leads with the episode and still names the file`() {
        render(
            ActivityUiState(
                recent =
                listOf(
                    DeliveredUi(
                        fileName = "20260630_Hafen-Kran-Kaffee.mp3",
                        feedTitle = "Der Podcast",
                        episodeKey = "e1",
                        feedUrl = "https://example.org/feed.xml",
                        episodeTitle = "Hafen, Kran, Kaffee",
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Hafen, Kran, Kaffee").assertIsDisplayed()
        compose.onNodeWithText("20260630_Hafen-Kran-Kaffee.mp3").assertIsDisplayed()
    }

    @Test
    fun `a running download tells its figures and a failed one its attempts`() {
        render(
            ActivityUiState(
                downloading =
                listOf(
                    episode(
                        ledgerState = LedgerState.DOWNLOADING,
                        progress = DownloadProgress(20_460_000, 33_000_000),
                    ),
                ),
                failed =
                listOf(
                    episode(
                        key = "f",
                        ledgerState = LedgerState.ERROR,
                        failure = FailureUi(ErrorCause.NETWORK, "connection reset", 3, retryable = true),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("62 % · 20 of 33 MB").assertIsDisplayed()
        compose.onNodeWithText("connection reset · tried 3 times").assertIsDisplayed()
    }

    /**
     * Recently downloaded shows what was written and nothing that would make S7 a file manager
     * (README: NextPod does not delete files, open them, or check whether they still exist).
     *
     * *Clear list* empties the delivered list and **must not read as deleting anything**: the list
     * is projected from `DOWNLOADED` ledger rows, which are the record that stops an episode being
     * fetched again (CLAUDE.md §11) — so the label says "list", and the word "Delete" must stay
     * absent from this screen for the same reason it always has.
     */
    @Test
    fun `recently downloaded shows the file, offers Clear list, and nothing that makes it a file manager`() {
        render(
            ActivityUiState(
                recent =
                listOf(
                    DeliveredUi(
                        fileName = "20260630_Hafen-Kran-Kaffee.mp3",
                        feedTitle = "Der Podcast",
                        episodeKey = "e1",
                        feedUrl = "https://example.org/feed.xml",
                    ),
                ),
            ),
        )

        compose.onNodeWithText("20260630_Hafen-Kran-Kaffee.mp3").assertIsDisplayed()
        compose.onAllNodes(hasText("Delete", substring = true)).assertCountEquals(0)
        compose.onAllNodes(hasText("Open", substring = true)).assertCountEquals(0)

        compose.onNodeWithText("Clear list").performClick()

        assertTrue(events.contains(ActivityEvent.ClearDeliveredClicked))
    }

    /** Nothing to clear, nothing to offer — an empty list must not show a button that does nothing. */
    @Test
    fun `clear list is absent when nothing has been delivered`() {
        render(ActivityUiState())

        compose.onAllNodes(hasText("Clear list")).assertCountEquals(0)
    }

    /**
     * Issue #90. The group names the episode and what was done to it in the user's words — "Played",
     * not `SKIPPED` — because it is read by someone trying to recognise a row they swiped by mistake.
     */
    @Test
    fun `a recent action names the episode, the decision and its way back`() {
        render(
            ActivityUiState(
                history =
                listOf(
                    ActionUi(
                        episodeKey = "e1",
                        feedUrl = "https://example.org/feed.xml",
                        episodeTitle = "Warum Hamburg immer regnet",
                        feedTitle = "Der Podcast",
                        state = LedgerState.SKIPPED,
                        actionedAt = now.minusSeconds(120),
                        canMarkAsUnplayed = true,
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Recent decisions").assertIsDisplayed()
        compose.onNodeWithText("Warum Hamburg immer regnet").assertIsDisplayed()
        compose.onNode(hasText("Played", substring = true)).assertIsDisplayed()

        compose.onNodeWithText("Mark as unplayed").performClick()

        assertEquals(listOf(ActivityEvent.MarkAsUnplayedClicked("e1")), events)
    }

    /** `HANDLED_REMOTELY` was not this device's decision, so the row must not claim it was. */
    @Test
    fun `an action handled elsewhere says so rather than claiming the user played it`() {
        render(
            ActivityUiState(
                history =
                listOf(
                    ActionUi(
                        episodeKey = "e2",
                        feedUrl = "https://example.org/feed.xml",
                        episodeTitle = "Regenradar",
                        feedTitle = "Der Podcast",
                        state = LedgerState.HANDLED_REMOTELY,
                        actionedAt = now.minusSeconds(60),
                        canMarkAsUnplayed = true,
                    ),
                ),
            ),
        )

        compose.onNode(hasText("Handled in another app", substring = true)).assertIsDisplayed()
    }

    /**
     * The paused banner names its cause and offers the one fix for it. Every cause routes through the
     * same event; which screen it opens is the host's business.
     */
    @Test
    fun `a paused queue names its cause and offers the fix`() {
        var status: QueueStatus by
            mutableStateOf(QueueStatus.Paused(QueueStatus.PauseCause.FOLDER_NOT_CHOSEN, queuedCount = 2))
        compose.setContent {
            ActivityScreen(
                state = ActivityUiState(queueStatus = status),
                onEvent = { events += it },
                onBack = {},
                now = now,
            )
        }

        compose.onNodeWithText("Downloads paused — no download folder chosen").assertIsDisplayed()
        compose.onNodeWithText("Choose folder").performClick()
        assertEquals(listOf(ActivityEvent.PausedBannerActionClicked), events)

        status = QueueStatus.Paused(QueueStatus.PauseCause.FOLDER_REVOKED, queuedCount = 2)
        compose.onNode(hasText("no longer available", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("Choose folder").assertIsDisplayed()

        status = QueueStatus.Paused(QueueStatus.PauseCause.DISK_FULL, queuedCount = 2)
        compose.onNodeWithText("Downloads paused — no space left").assertIsDisplayed()
        compose.onNodeWithText("Free up space").assertIsDisplayed()
    }

    @Test
    fun `a running queue shows no paused banner`() {
        render(ActivityUiState(queueStatus = QueueStatus.Running))

        compose.onAllNodes(hasText("Downloads paused", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `Sync now, the error log and a queued row's Cancel each fire their event`() {
        render(
            ActivityUiState(
                queued = listOf(QueuedUi(episode(key = "q", ledgerState = LedgerState.QUEUED), WaitReason.FOLDER)),
            ),
        )

        compose.onNodeWithText("Waiting for a download folder").assertIsDisplayed()
        compose.onNodeWithText("Sync now").performClick()
        compose.onNodeWithContentDescription("Error log").performClick()
        compose.onNodeWithContentDescription("Cancel download").performClick()

        assertEquals(
            listOf(ActivityEvent.SyncNowClicked, ActivityEvent.ErrorLogClicked, ActivityEvent.CancelClicked("q")),
            events,
        )
    }

    @Test
    fun `the sync line puts a blocking reason first and counts one action in the singular`() {
        val synced = SyncUi(lastSync = LastSync(now.minusSeconds(600)))

        assertEquals(
            SyncSummary("No Nextcloud connected", "Never synced"),
            SyncUi(blockedReason = BlockedReason.NOT_CONFIGURED).summary(now),
        )
        assertEquals(
            SyncSummary("No network connection", "1 decision still to send · Last synced 10 min ago"),
            synced.copy(blockedReason = BlockedReason.OFFLINE, outboxDepth = 1).summary(now),
        )
    }

    @Test
    fun `relative times stay coarse at every scale`() {
        assertEquals("just now", relative(now.minusSeconds(30), now))
        assertEquals("1 h ago", relative(now.minusSeconds(60 * 60), now))
        assertEquals("3 d ago", relative(now.minusSeconds(3 * 24 * 60 * 60), now))
    }
}
