// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import net.drehtuer.nextpod.core.ui.NEXTPOD_MARK_TEST_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * **Where the brand mark appears, and — mostly — where it does not** (`UI.adoc` §C4 and §5).
 *
 * §4 says the mark has exactly four placements and calls that "the complete list"; §5 then names the
 * places it must never be. Those are the kind of rules that hold for a week and then quietly stop
 * holding, because adding a logo to a screen always looks like an improvement in isolation. Counting
 * them is the only way the list stays complete.
 *
 * The screens in this module are S1, S2 and S3. S4–S6 are covered in `:feature:settings` and S7–S8 in
 * `:app`, each beside the screens they test.
 */
@RunWith(RobolectricTestRunner::class)
class LogoPlacementTest {
    @get:Rule
    val compose = createComposeRule()

    private fun marks() = compose.onAllNodesWithTag(NEXTPOD_MARK_TEST_TAG)

    private val start = StartScreenHarness()

    private fun renderStart() = compose.setContent { start.Content() }

    @Test
    fun `the start screen carries the mark in its app bar, and once`() {
        // §4.1: the leading element of the one app bar entitled to it.
        renderStart()

        marks().assertCountEquals(1)
        compose.onAllNodes(hasText("NextPod")).assertCountEquals(1)
        // §4.1: the mark is not described, because "NextPod" is written beside it.
        compose.onAllNodesWithContentDescription("NextPod").assertCountEquals(0)
    }

    @Test
    fun `the first run shows the mark in the app bar and above the welcome, and nothing more`() {
        // The only screen that holds two marks. Pinned as a number so that a third cannot arrive unnoticed.
        start.start = StartUiState(stage = StartStage.NOT_CONNECTED)
        renderStart()

        marks().assertCountEquals(2)
    }

    @Test
    fun `a podcast without artwork gets its monogram, never the brand mark`() {
        // §5: "never as the artwork placeholder". Repeating the logo down a list makes every podcast
        // look like it is ours.
        start.inbox = StartScreenHarness.EMPTY
        start.podcasts =
            PodcastListUiState(listOf(FeedUi(FEED_URL, "Der Podcast"), FeedUi("https://example.org/b", null)))
        renderStart()
        compose.onNodeWithText("Podcasts").performClick()

        marks().assertCountEquals(1)
        compose.onNodeWithText("D").assertIsDisplayed()
    }

    @Test
    fun `the other empty states hold exactly the mark in the app bar`() {
        start.inbox = StartScreenHarness.EMPTY
        start.start = start.start.copy(stage = StartStage.NO_SUBSCRIPTIONS)
        renderStart()

        marks().assertCountEquals(1)
    }

    @Test
    fun `S2 has no mark anywhere, app bar included`() {
        // §5: never in the app bar of S2–S8 — a mark there competes with the context title, which is
        // the one thing the user opened the screen to read.
        compose.setContent {
            EpisodeListScreen(
                state = EpisodeListUiState(feedUrl = FEED_URL, feedTitle = "Der Podcast"),
                onEvent = {},
                zone = ZoneOffset.UTC,
            )
        }

        marks().assertCountEquals(0)
        compose.onAllNodes(hasText("NextPod")).assertCountEquals(0)
    }

    @Test
    fun `S3 has no mark, on a row's own artwork or anywhere else`() {
        // §5: never an episode-row element. The detail sheet is where an episode's own artwork is
        // largest, so it is where a brand fallback would be most tempting.
        compose.setContent {
            EpisodeDetailSheet(
                state =
                EpisodeDetailUiState(
                    episode =
                    EpisodeUi(
                        episodeKey = "e1",
                        feedUrl = FEED_URL,
                        feedTitle = "Der Podcast",
                        title = "Warum Hamburg immer regnet",
                        // null artwork, so the slot falls back — to a monogram, not to us.
                        artworkUrl = null,
                        publishedAt = Instant.parse("2026-07-14T09:00:00Z"),
                        duration = Duration.ofMinutes(48),
                        descriptionSnippet = "Eine Folge über Regen",
                        ledgerState = null,
                    ),
                    descriptionHtml = "<p>Eine Folge über Regen</p>",
                ),
                onEvent = {},
            )
        }

        marks().assertCountEquals(0)
    }
}
