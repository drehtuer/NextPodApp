// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.database

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.core.database.repository.EpisodeLedgerRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.EpisodeListRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.EpisodeRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.FeedRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.InboxRepositoryImpl
import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.LedgerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two queries of the inbox, over two podcasts with every kind of decision. */
class InboxQueriesTest : RoomTestBase() {
    private val inbox by lazy { InboxRepositoryImpl(db.inboxDao()) }
    private val ledger by lazy { EpisodeLedgerRepositoryImpl(db.episodeLedgerDao()) }

    private suspend fun seed(vararg episodes: Episode) {
        FeedRepositoryImpl(db.feedDao()).replaceAll(listOf(feed("a"), feed("b")))
        val repository = EpisodeRepositoryImpl(db.episodeDao())
        episodes.groupBy { it.feedUrl }.forEach { (url, items) -> repository.replaceForFeed(url, items) }
    }

    @Test
    fun `episodes of all podcasts are listed together, newest first`() = runTest {
        seed(
            episode("a1", "a", pubDate = 100),
            episode("b1", "b", pubDate = 300),
            episode("a2", "a", pubDate = 200),
        )

        assertEquals(listOf("b1", "a2", "a1"), inbox.undecided().map { it.episodeKey })
    }

    @Test
    fun `episodes without a date come last, always in the same order`() = runTest {
        seed(
            episode("u2", "a"),
            episode("old", "a", pubDate = 1),
            episode("u1", "b"),
        )

        assertEquals(listOf("old", "u1", "u2"), inbox.undecided().map { it.episodeKey })
    }

    @Test
    fun `any decision takes an episode out, and withdrawing it brings the episode back`() = runTest {
        val states = LedgerState.entries
        seed(*states.map { episode(it.name, "a", pubDate = 1) }.toTypedArray(), episode("open", "b", pubDate = 2))
        ledger.upsertAll(states.map { ledgerRow(it.name, "a", it) })

        assertEquals(listOf("open", LedgerState.UNPLAYED.name), inbox.undecided().map { it.episodeKey })
    }

    @Test
    fun `the list agrees with the numbers of the podcasts`() = runTest {
        seed(episode("a1", "a"), episode("a2", "a"), episode("a3", "a"), episode("b1", "b"))
        ledger.upsertAll(listOf(ledgerRow("a1", "a", LedgerState.SKIPPED), ledgerRow("a2", "a", LedgerState.UNPLAYED)))
        val counts = EpisodeListRepositoryImpl(db.episodeListDao()).observeUndecidedCounts().first()

        assertEquals(
            counts.associate {
                it.feedUrl to it.count
            },
            inbox.undecided().groupingBy { it.feedUrl }.eachCount(),
        )
    }

    @Test
    fun `descriptions are not read, everything a row shows is`() = runTest {
        val full =
            episode("a1", "a", title = "Title", pubDate = 5).copy(
                description = "<p>Long</p>",
                durationMs = 60_000,
                link = "https://example.org/1",
                imageUrl = "https://example.org/1.jpg",
                sizeBytes = 7,
            )
        seed(full)

        assertEquals(full.copy(description = null), inbox.undecided().single())
    }

    @Test
    fun `decisions cover every known episode and no other`() = runTest {
        seed(episode("a1", "a"), episode("b1", "b"))
        ledger.upsertAll(
            listOf(ledgerRow("a1", "a", LedgerState.HANDLED_REMOTELY), ledgerRow("gone", "x", LedgerState.SKIPPED)),
        )

        val decisions = inbox.observeDecisions().first()

        assertEquals(LedgerState.HANDLED_REMOTELY, decisions["a1"])
        assertTrue("b1" in decisions)
        assertNull(decisions["b1"])
        assertFalse("gone" in decisions)
    }
}
