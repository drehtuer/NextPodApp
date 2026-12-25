// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.drehtuer.nextpod.core.model.ErrorCause
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.model.SyncProblem
import net.drehtuer.nextpod.core.model.port.NextcloudAccount
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the start screen says around its lists, and refreshing. */
@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModelTest {
    private val feeds = FakeFeedRepository()
    private val ledger = FakeLedgerRepository()
    private val settings = FakeSettingsRepository()
    private val connectivity = FakeConnectivityMonitor()
    private val folder = FakeFolderStatus()
    private val scheduler = RecordingScheduler()
    private val lastSync = MutableStateFlow(LastSync(succeededAt = Instant.EPOCH))
    private val messages = mutableListOf<SnackbarText>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        settings.account.value = NextcloudAccount(serverUrl = "https://cloud.example.org/", username = "author")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start(): StartViewModel {
        val viewModel =
            StartViewModel(
                feedRepository = feeds,
                listRepository = ledger,
                settingsRepository = settings,
                connectivityMonitor = connectivity,
                folderStatus = folder,
                namingPreview = { "Podcast/20261222_Title.mp3" },
                syncStatus = { lastSync },
                refresh = LibraryRefresh(scheduler),
                projectionContext = UnconfinedTestDispatcher(testScheduler),
            )
        backgroundScope.launch { viewModel.state.collect { } }
        backgroundScope.launch { viewModel.messages.collect { messages += it } }
        runCurrent()
        return viewModel
    }

    @Test
    fun `without an account the app is not connected, and there are no setup steps yet`() = runTest {
        settings.account.value = null
        folder.state = FolderState.NOT_CHOSEN

        val state = start().state.value

        assertEquals(StartStage.NOT_CONNECTED, state.stage)
        assertNull(state.setup)
    }

    @Test
    fun `an empty list means different things before, after and without a sync`() = runTest {
        val start = start()
        assertEquals(StartStage.NO_SUBSCRIPTIONS, start.state.value.stage)

        lastSync.value = LastSync()
        runCurrent()
        assertEquals("the first sync is running", StartStage.LOADING, start.state.value.stage)

        lastSync.value = LastSync(problem = SyncProblem.FAILED)
        runCurrent()
        assertEquals(StartStage.SUBSCRIPTIONS_UNKNOWN, start.state.value.stage)
    }

    @Test
    fun `while offline the first sync is not waited for`() = runTest {
        lastSync.value = LastSync()
        connectivity.online = false

        assertEquals(StartStage.SUBSCRIPTIONS_UNKNOWN, start().state.value.stage)
    }

    @Test
    fun `podcasts that were never fetched are not caught up`() = runTest {
        feeds.seed(feed(url = "a"), feed(url = "b"))
        val start = start()
        assertEquals(StartStage.NOTHING_FETCHED, start.state.value.stage)

        feeds.seed(feed(url = "a", lastRefreshedAt = 1))
        runCurrent()
        assertEquals(StartStage.READY, start.state.value.stage)
    }

    @Test
    fun `without a folder the setup is shown instead of a fault`() = runTest {
        folder.state = FolderState.NOT_CHOSEN

        val state = start().state.value

        assertEquals(SetupSteps("cloud.example.org", "Podcast/20261222_Title.mp3"), state.setup)
        assertNull(state.paused)
    }

    @Test
    fun `a folder that is gone pauses the downloads and names how many wait`() = runTest {
        folder.state = FolderState.REVOKED
        ledger.seed(episode("a"), episode("b"), episode("c"))
        ledger.seedRow(ledgerRow("a", LedgerState.QUEUED))
        ledger.seedRow(ledgerRow("b", LedgerState.DOWNLOADING))
        ledger.seedRow(ledgerRow("c", LedgerState.ERROR, lastError = "boom"))

        val state = start().state.value

        assertEquals(QueueStatus.PauseCause.FOLDER_REVOKED, state.paused)
        assertEquals(2, state.waitingDownloads)
        assertNull(state.setup)
    }

    @Test
    fun `a download that failed for lack of space pauses too`() = runTest {
        ledger.seed(episode("a"))
        ledger.seedRow(ledgerRow("a", LedgerState.ERROR, lastError = "full", lastErrorCause = ErrorCause.DISK_FULL))

        val state = start().state.value

        assertEquals(QueueStatus.PauseCause.DISK_FULL, state.paused)
        assertFalse("a failed download is not running", state.downloadsRunning)
    }

    @Test
    fun `a rejected login is said until a sync gets through, with the number of unsent decisions`() = runTest {
        ledger.seedRow(ledgerRow("a", LedgerState.SKIPPED))
        ledger.seedRow(ledgerRow("b", LedgerState.SKIPPED, syncedToServer = true))
        lastSync.value = LastSync(Instant.EPOCH, SyncProblem.LOGIN_REJECTED)
        val start = start()

        assertTrue(start.state.value.loginRejected)
        assertEquals(1, start.state.value.unsent)

        lastSync.value = LastSync(Instant.EPOCH)
        runCurrent()
        assertFalse(start.state.value.loginRejected)
    }

    @Test
    fun `refreshing syncs, then fetches every feed, and is shown for as long as it takes`() = runTest {
        scheduler.inFlightRefresh = CompletableDeferred()
        val start = start()

        start.refresh()
        runCurrent()
        assertTrue(start.state.value.isRefreshing)
        assertEquals(listOf("sync", "refresh"), scheduler.order)
        assertEquals(listOf<String?>(null), scheduler.refreshes)

        scheduler.completeRefresh()
        runCurrent()
        assertFalse(start.state.value.isRefreshing)
    }

    @Test
    fun `refreshing offline says so at once and starts nothing`() = runTest {
        connectivity.online = false

        start().refresh()
        runCurrent()

        assertEquals(listOf<SnackbarText>(SnackbarText.Offline), messages)
        assertEquals(0, scheduler.syncs)
        assertTrue(scheduler.refreshes.isEmpty())
    }
}
