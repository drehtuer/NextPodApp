// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.LedgerState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * The tab *Podcasts*. Two rules carry real weight: the order is **frozen** between refreshes, and a count of
 * `null` ("never fetched") is not a count of zero.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PodcastListViewModelTest {
    private val feeds = FakeFeedRepository()

    /** One store behind both fakes, which therefore cannot disagree about which episodes exist. */
    private val store = mutableListOf<Episode>()
    private val episodes = FakeEpisodeRepository(store)
    private val ledger = FakeLedgerRepository(store)
    private val refresh = LibraryRefresh(RecordingScheduler())

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.podcasts(): PodcastListViewModel {
        val viewModel =
            PodcastListViewModel(feeds, episodes, ledger, refresh, UnconfinedTestDispatcher(testScheduler))
        backgroundScope.launch { viewModel.state.collect { } }
        runCurrent()
        return viewModel
    }

    private val PodcastListViewModel.rows get() = state.value.podcasts.orEmpty()

    @Test
    fun `podcasts are ordered by newest episode, never-fetched last, then title`() = runTest {
        feeds.seed(
            feed(url = "z", title = "Zulu"),
            feed(url = "b", title = "Bravo"),
            feed(url = "a", title = "Alpha", lastRefreshedAt = 1),
            feed(url = "c", title = "Charlie", lastRefreshedAt = 1),
        )
        episodes.seed(episode("c1", feedUrl = "c", pubDate = 3_000), episode("a1", feedUrl = "a", pubDate = 9_000))

        assertEquals(listOf("a", "c", "b", "z"), podcasts().rows.map { it.url })
    }

    @Test
    fun `a background sync never reorders the list, a refresh by the user does`() = runTest {
        feeds.seed(
            feed(url = "a", title = "Alpha", lastRefreshedAt = 1),
            feed(url = "b", title = "Bravo", lastRefreshedAt = 1),
        )
        episodes.seed(episode("a1", feedUrl = "a", pubDate = 9_000), episode("b1", feedUrl = "b", pubDate = 1_000))
        val podcasts = podcasts()

        episodes.seed(episode("b2", feedUrl = "b", pubDate = 99_000))
        ledger.seedRow(ledgerRow("a1", state = LedgerState.SKIPPED))
        runCurrent()
        assertEquals(listOf("a", "b"), podcasts.rows.map { it.url })
        assertEquals("the numbers follow at once", listOf(0, 2), podcasts.rows.map { it.undecidedCount })

        refresh.run()
        runCurrent()
        assertEquals(listOf("b", "a"), podcasts.rows.map { it.url })
    }

    @Test
    fun `a podcast subscribed meanwhile is appended, not sorted in`() = runTest {
        feeds.seed(feed(url = "b", title = "Bravo"))
        val podcasts = podcasts()

        feeds.seed(feed(url = "a", title = "Alpha"))
        runCurrent()

        assertEquals(listOf("b", "a"), podcasts.rows.map { it.url })
    }

    @Test
    fun `a podcast without new episodes is listed, and one never fetched has no number`() = runTest {
        feeds.seed(feed(url = "done", title = "Done", lastRefreshedAt = 1), feed(url = "never", title = "Never"))
        episodes.seed(episode("d1", feedUrl = "done"))
        ledger.seedRow(ledgerRow("d1", state = LedgerState.DOWNLOADED))

        val rows = podcasts().rows.associateBy { it.url }

        assertEquals(0, rows.getValue("done").undecidedCount)
        assertNull(rows.getValue("never").undecidedCount)
    }

    @Test
    fun `running downloads are counted per podcast, failures are not`() = runTest {
        feeds.seed(feed(lastRefreshedAt = 1), feed(url = "idle", lastRefreshedAt = 1))
        episodes.seed(episode("q"), episode("d"), episode("x"), episode("i", feedUrl = "idle"))
        ledger.seedRow(ledgerRow("q", state = LedgerState.QUEUED))
        ledger.seedRow(ledgerRow("d", state = LedgerState.DOWNLOADING))
        ledger.seedRow(ledgerRow("x", state = LedgerState.ERROR, lastError = "boom"))

        val rows = podcasts().rows.associateBy { it.url }

        assertEquals(2, rows.getValue(FEED_URL).activeDownloads)
        assertEquals(0, rows.getValue("idle").activeDownloads)
    }
}
