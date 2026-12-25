// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import net.drehtuer.nextpod.core.model.LedgerState
import org.junit.After
import org.junit.Before

/** The inbox over fakes, with three episodes of three podcasts: `new`, `mid` and `old`. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class InboxTestHarness {
    protected val ledger = FakeLedgerRepository()
    protected val episodes = FakeEpisodeRepository()
    protected val feeds = FakeFeedRepository()
    protected val settings = FakeSettingsRepository()
    protected val scheduler = RecordingScheduler()
    protected val spaceProbe = FakeSpaceProbe()
    protected val syncTrigger = RecordingSyncTrigger()
    protected val refresh = LibraryRefresh(scheduler)
    protected val messages = mutableListOf<EpisodeEffect>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        listOf("a" to "Alpha", "b" to "Bravo", "c" to "Charlie").forEach { (url, title) ->
            feeds.seed(feed(url = url, title = title, lastRefreshedAt = 1))
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    protected fun arrive(key: String, feedUrl: String, pubDate: Long? = 1, durationMs: Long? = 1_800_000) {
        val item = episode(key, title = "Title of $key", feedUrl = feedUrl, pubDate = pubDate, durationMs = durationMs)
        episodes.seed(item)
        ledger.seed(item)
    }

    protected fun threeEpisodes() {
        arrive("new", "a", pubDate = 3)
        arrive("mid", "b", pubDate = 2)
        arrive("old", "c", pubDate = 1)
    }

    /** Collected in the background, as the screen does it. */
    protected fun TestScope.inbox(undoWindowMs: Long = UNDO_WINDOW_MS): InboxViewModel {
        val viewModel =
            InboxViewModel(
                inboxRepository = ledger,
                feedRepository = feeds,
                episodeRepository = episodes,
                ledgerRepository = ledger,
                settingsRepository = settings,
                triageWriter =
                TriageWriter(ledger, Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC), syncTrigger),
                scheduler = scheduler,
                spaceProbe = spaceProbe,
                refresh = refresh,
                zone = ZoneOffset.UTC,
                commitScope = backgroundScope,
                projectionContext = UnconfinedTestDispatcher(testScheduler),
                undoWindowMs = { undoWindowMs },
            )
        backgroundScope.launch { viewModel.state.collect { } }
        backgroundScope.launch { viewModel.effect.collect { messages += it } }
        runCurrent()
        return viewModel
    }

    protected val InboxViewModel.rows: List<EpisodeUi>
        get() = (state.value.content as? InboxUiState.Content.Episodes)?.items.orEmpty()

    protected val InboxViewModel.keys: List<String> get() = rows.map { it.episodeKey }

    protected fun states(): Map<String, LedgerState> = ledger.writes.flatten().associate { it.episodeKey to it.state }
}
