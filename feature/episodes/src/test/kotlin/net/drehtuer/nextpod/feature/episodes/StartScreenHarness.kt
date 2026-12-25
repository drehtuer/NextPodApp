// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import net.drehtuer.nextpod.core.model.LastSync

internal val NOW: Instant = Instant.parse("2026-12-25T12:00:00Z")

/** The start screen with everything in order. A test changes what it is about. */
internal class StartScreenHarness {
    var start by mutableStateOf(
        StartUiState(stage = StartStage.READY, lastSync = LastSync(NOW.minus(Duration.ofMinutes(10)))),
    )
    var inbox by mutableStateOf(inboxOf(row("a"), row("b", feedTitle = "Der Podcast")))
    var podcasts by mutableStateOf(
        PodcastListUiState(
            listOf(FeedUi("p1", "Hafenfunk", lastRefreshedAt = NOW.minus(Duration.ofMinutes(10)), undecidedCount = 5)),
        ),
    )

    val opened = mutableListOf<StartTarget>()
    val openedPodcasts = mutableListOf<String>()
    val inboxEvents = mutableListOf<InboxEvent>()
    var refreshes = 0

    @Composable
    fun Content() = StartScreen(
        start = start,
        inbox = inbox,
        podcasts = podcasts,
        actions = StartActions({ refreshes++ }, { opened += it }, { openedPodcasts += it }, { inboxEvents += it }),
        zone = ZoneOffset.UTC,
        now = NOW,
    )

    companion object {
        fun row(key: String, feedTitle: String = "Hafenfunk", publishedAt: Instant? = NOW) = EpisodeUi(
            episodeKey = key,
            feedUrl = "p1",
            feedTitle = feedTitle,
            title = "Title of $key",
            artworkUrl = null,
            publishedAt = publishedAt,
            duration = Duration.ofMinutes(48),
            descriptionSnippet = "",
            ledgerState = null,
        )

        fun inboxOf(vararg rows: EpisodeUi) = InboxUiState(
            content = InboxUiState.Content.Episodes(rows.toList(), monthSectionsFor(rows.toList(), ZoneOffset.UTC)),
            undecidedCount = rows.size,
        )

        val EMPTY = InboxUiState(InboxUiState.Content.AllDecided, undecidedCount = 0)
    }
}
