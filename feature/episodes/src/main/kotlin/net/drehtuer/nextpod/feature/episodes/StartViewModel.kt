// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.drehtuer.nextpod.core.model.ErrorCause
import net.drehtuer.nextpod.core.model.Feed
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.model.SyncProblem
import net.drehtuer.nextpod.core.model.port.ConnectivityMonitor
import net.drehtuer.nextpod.core.model.port.EpisodeListItem
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.NamingSettings
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SyncStatus

private const val SUBSCRIPTION_TIMEOUT_MS = 5_000L

/** Everything on the start screen that both tabs share: what is wrong, what is left to set up, and refreshing. */
@Suppress("LongParameterList")
class StartViewModel(
    feedRepository: FeedRepository,
    listRepository: EpisodeListRepository,
    settingsRepository: SettingsRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    folderStatus: DownloadFolderStatus,
    private val namingPreview: NamingPreview,
    syncStatus: SyncStatus,
    private val refresh: LibraryRefresh,
    projectionContext: CoroutineContext = Dispatchers.Default,
) : ViewModel() {
    private val messageChannel = Channel<SnackbarText>(Channel.BUFFERED)
    val messages: Flow<SnackbarText> = messageChannel.receiveAsFlow()

    val state: StateFlow<StartUiState> =
        combine(
            combine(
                settingsRepository.observeNextcloudAccount(),
                settingsRepository.observeNaming(),
                folderStatus.observe(),
            ) { account, naming, folder -> Setup(account?.serverUrl, naming, folder) },
            combine(connectivityMonitor.observe(), syncStatus.observe(), refresh.running) { network, last, running ->
                Connection(network.online, last, running)
            },
            feedRepository.observeAll(),
            listRepository.observeInFlight(),
            listRepository.observeUnsyncedCount(),
            ::build,
        ).flowOn(projectionContext)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), StartUiState())

    private fun build(
        setup: Setup,
        connection: Connection,
        feeds: List<Feed>,
        inFlight: List<EpisodeListItem>,
        unsent: Int,
    ): StartUiState {
        val active = inFlight.count { it.ledger?.state in ACTIVE_STATES }
        return StartUiState(
            stage = stageFor(setup, connection, feeds),
            setup = setup.stepsLeft(),
            isOffline = !connection.online,
            loginRejected = connection.lastSync.problem == SyncProblem.LOGIN_REJECTED,
            paused = pauseCauseFor(setup.folder, inFlight),
            waitingDownloads = active,
            unsent = unsent,
            lastSync = connection.lastSync,
            isRefreshing = connection.refreshing,
            downloadsRunning = active > 0,
        )
    }

    private fun stageFor(setup: Setup, connection: Connection, feeds: List<Feed>): StartStage = when {
        setup.serverUrl == null -> StartStage.NOT_CONNECTED
        feeds.isNotEmpty() ->
            if (feeds.all { it.lastRefreshedAt == null }) StartStage.NOTHING_FETCHED else StartStage.READY
        connection.lastSync.succeededAt != null -> StartStage.NO_SUBSCRIPTIONS
        connection.lastSync.problem != null || !connection.online -> StartStage.SUBSCRIPTIONS_UNKNOWN
        else -> StartStage.LOADING
    }

    private fun Setup.stepsLeft(): SetupSteps? {
        if (serverUrl == null || folder != FolderState.NOT_CHOSEN) return null
        return SetupSteps(serverUrl.substringAfter("://").trimEnd('/'), namingPreview.render(naming))
    }

    /** A sync with Nextcloud, then every feed. Without a network it says so at once and starts nothing. */
    fun refresh() {
        viewModelScope.launch {
            if (connectivityMonitor.observe().first().online) {
                refresh.run()
            } else {
                messageChannel.trySend(SnackbarText.Offline)
            }
        }
    }

    private data class Setup(val serverUrl: String?, val naming: NamingSettings, val folder: FolderState)

    private data class Connection(val online: Boolean, val lastSync: LastSync, val refreshing: Boolean)
}

/** A folder that was never chosen is a step of the setup, not a fault. */
private fun pauseCauseFor(folder: FolderState, inFlight: List<EpisodeListItem>): QueueStatus.PauseCause? = when {
    folder == FolderState.REVOKED -> QueueStatus.PauseCause.FOLDER_REVOKED
    folder == FolderState.GRANTED && inFlight.any { it.ledger?.lastErrorCause == ErrorCause.DISK_FULL } ->
        QueueStatus.PauseCause.DISK_FULL
    else -> null
}

/** Downloading now or next. A failed download is not on its way any more. */
internal val ACTIVE_STATES = setOf(LedgerState.QUEUED, LedgerState.DOWNLOADING)

/**
 * The example of a file name in the setup. A port, because the templates belong to `:core:naming`, and one
 * line of text is no reason to depend on it.
 */
fun interface NamingPreview {
    fun render(settings: NamingSettings): String
}
