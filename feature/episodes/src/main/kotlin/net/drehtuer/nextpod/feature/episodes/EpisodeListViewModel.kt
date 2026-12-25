// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZoneId
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.drehtuer.nextpod.core.model.EpochTime
import net.drehtuer.nextpod.core.model.Feed
import net.drehtuer.nextpod.core.model.port.BulkScope
import net.drehtuer.nextpod.core.model.port.BulkScopeKind
import net.drehtuer.nextpod.core.model.port.ConnectivityMonitor
import net.drehtuer.nextpod.core.model.port.EpisodeListItem
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.LedgerFilter
import net.drehtuer.nextpod.core.model.port.LogCategory
import net.drehtuer.nextpod.core.model.port.LogEntry
import net.drehtuer.nextpod.core.model.port.LogRepository
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.core.model.port.SwipeMapping

/** `WhileSubscribed` grace period: survives a rotation without restarting the query. */
private const val SUBSCRIPTION_TIMEOUT_MS = 5_000L

/**
 * S2. Observes the ledger join, projects it into rows, and turns events into ledger writes plus
 * scheduling requests — never into network calls (`UI.adoc` §B0.1/§0.3).
 *
 * Not a `@HiltViewModel`: the feed URL is a construction parameter, so `:app` builds it through a
 * factory. That also keeps `:feature:episodes` free of a Hilt dependency, so this whole class is
 * testable as a plain object with fakes.
 */
@Suppress("LongParameterList", "TooManyFunctions")
class EpisodeListViewModel(
    private val feedUrl: String,
    private val feedRepository: FeedRepository,
    private val episodeRepository: EpisodeRepository,
    private val listRepository: EpisodeListRepository,
    private val settingsRepository: SettingsRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val triageWriter: TriageWriter,
    private val scheduler: EpisodeScheduler,
    private val spaceProbe: DownloadSpaceProbe,
    private val folderStatus: DownloadFolderStatus,
    private val workMonitor: DownloadWorkMonitor,
    private val logRepository: LogRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    /**
     * Where a decision still inside its undo window is written when the screen goes away.
     *
     * A scope that **outlives this view model**, because `viewModelScope` is already cancelled by
     * the time `onCleared` runs — a write launched there would never happen. Injected so tests can
     * pass the test scope rather than waiting on a real dispatcher (`UI.adoc` §12.3).
     */
    private val commitScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /**
     * Where the projection runs — **not** the main thread (issue #91).
     *
     * `stateIn(viewModelScope)` collects on `Dispatchers.Main.immediate`, so without this every
     * mapping above it is main-thread work: once per ledger write, and once per second for the whole
     * of a download, because live byte progress is one of the sources being combined. Injected so a
     * test can supply its own dispatcher and assert where the work happened.
     */
    private val projectionContext: CoroutineContext = Dispatchers.Default,
    private val undoWindowMs: () -> Long = { UNDO_WINDOW_MS },
) : ViewModel() {
    private val filter = MutableStateFlow(EpisodeFilter.TO_DECIDE)
    private val refreshing = MutableStateFlow(false)
    private val pendingBulk = MutableStateFlow<BulkPreview?>(null)
    private val pendingMarkAll = MutableStateFlow<List<String>?>(null)

    private val effects = Channel<EpisodeListEffect>(Channel.BUFFERED)
    val effect: Flow<EpisodeListEffect> = effects.receiveAsFlow()

    private val actions = EpisodeActions(episodeRepository, triageWriter, scheduler, ::emit)
    private val selecting = SelectionHolder()
    private val focus = RowFocusHolder()
    private val undo =
        UndoWindow(viewModelScope, commitScope) {
            actions.perform(listOf(it.episodeKey), it.action, notify = false)
        }

    /**
     * The feed's own row — title, artwork, and `lastRefreshedAt`.
     *
     * **Observed, not read once.** It used to be a one-shot read, which was fine for a title but
     * cannot support the feed-error banner: that has to disappear the moment a later refresh
     * succeeds, and "succeeded" *is* a change to this row. Subscription lists are tiny, so filtering
     * the full list costs nothing.
     */
    private val feedFlow: Flow<Feed?> =
        feedRepository.observeAll().map { feeds ->
            feeds.firstOrNull { it.url == feedUrl }
        }

    /**
     * The banner `UI.adoc` §5 specifies for a failed fetch — **which nothing has ever been able
     * to show.** `feedError` existed as a state field with a KDoc, set by nobody and read by nobody,
     * so a feed that failed to load was completely silent on the screen that lists it.
     *
     * The text comes from the error log rather than from a second error channel, because
     * `FeedRefresher` already writes a plain-language sentence there for exactly these failures
     * ("Feed server did not respond.") and §5 wants that sentence verbatim. One writer, two readers —
     * S8 and this banner — rather than two writers that can disagree.
     */
    private val feedErrorFlow: Flow<LogEntry?> =
        logRepository.observe(LogCategory.FEED).map { entries -> entries.firstOrNull { it.feedUrl == feedUrl } }

    /**
     * Derived rather than pushed into a `MutableStateFlow` from an `init` block.
     *
     * `WhileSubscribed` means the query runs when a screen is looking and stops when it isn't —
     * a list of 500 episodes should not be re-projected on every ledger write while the user is in
     * settings. It also makes the whole class testable without an `init`-launched job to pump.
     */
    @Suppress("OPT_IN_USAGE")
    val state: StateFlow<EpisodeListUiState> =
        combine(
            filter,
            // All describe "which rows are special right now", and combine tops out at five sources.
            combine(selecting.selection, undo.pending, focus.current, ::Triple),
            // Nested because `combine` tops out at five sources; these three are the screen's
            // chrome — the indicator, the dialog and the paused banner — rather than its content.
            combine(
                refreshing,
                pendingBulk,
                folderStatus.observe(),
                pendingMarkAll,
                selecting.pendingAction,
                ::Chrome,
            ),
            settingsRepository.observeSwipeMapping(),
            connectivityMonitor.observe(),
        ) { current, (selection, pendingUndo, rowFocus), chrome, mapping, connectivity ->
            Snapshot(
                filter = current,
                selection = selection,
                pendingUndo = pendingUndo,
                rowFocus = rowFocus,
                refreshing = chrome.refreshing,
                pendingBulk = chrome.pendingBulk,
                folder = chrome.folder,
                pendingMarkAll = chrome.pendingMarkAll,
                pendingSelectionAction = chrome.pendingSelectionAction,
                mapping = mapping,
                online = connectivity.online,
            )
        }.flatMapLatest { snapshot ->
            // flatMapLatest, not combine: a filter change must *replace* the query, so rows from the
            // previous filter can never be rendered under the new chip.
            combine(
                listRepository.observeEpisodes(
                    LedgerFilter(state = snapshot.filter.ledgerState, feedUrl = feedUrl),
                ),
                feedFlow,
                // Live byte progress, which no screen had until issue #47: the ledger says an
                // episode is DOWNLOADING, only this process knows how far along.
                workMonitor.observe(),
                feedErrorFlow,
            ) { items, feed, work, lastFeedError ->
                resumeStranded(work, items)
                snapshot.toUiState(
                    items = items,
                    feedTitle = feed?.title ?: feedUrl,
                    feedArtwork = feed?.imageUrl,
                    work = work,
                    feedError = lastFeedError.takeIf { it.isNewerThanLastSuccess(feed) }?.message,
                ).copy(refreshedAt = EpochTime.ofMillisOrNull(feed?.lastRefreshedAt))
            }
        }.flowOn(projectionContext)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
                initialValue = EpisodeListUiState(feedUrl = feedUrl, feedTitle = feedUrl),
            )

    /**
     * `UI.adoc` §B7's third case: a `DOWNLOADING` row with no work behind it was killed
     * mid-download, so the work is re-enqueued **on first observation**.
     *
     * This does not weaken the no-auto-download invariant (CLAUDE.md §1). It resumes a download the
     * user already asked for — the ledger row is the proof they asked — and it is deliberately
     * limited to `DOWNLOADING`: a `QUEUED` row is not resumed here, and no row without a ledger entry
     * is ever touched. `userRequested` stays `false`, so this can never get past `DownloadWorker`'s
     * terminal-row refusal.
     *
     * [alreadyResumed] makes it once-per-key-per-ViewModel: without it, every re-emission of the
     * query while the worker is starting up would enqueue again.
     */
    private fun resumeStranded(work: DownloadWork, items: List<EpisodeListItem>) {
        work.strandedIn(items).forEach { key ->
            if (alreadyResumed.add(key)) scheduler.enqueueDownload(key, userRequested = false)
        }
    }

    private val alreadyResumed = mutableSetOf<String>()

    @Suppress("LongParameterList")
    private fun Snapshot.toUiState(
        items: List<EpisodeListItem>,
        feedTitle: String,
        feedArtwork: String?,
        work: DownloadWork,
        feedError: String?,
    ): EpisodeListUiState {
        val rows =
            items
                .map { it.toUi(feedTitle = feedTitle, feedArtworkUrl = feedArtwork, work = work) }
                // The held decision is shown as though it had been taken. Nothing is written yet
                // (`UI.adoc` §12.3) — but a swipe that appeared to do nothing for five seconds
                // would read as the app ignoring it, and the user would swipe again.
                .map { row ->
                    pendingUndo?.takeIf { it.episodeKey == row.episodeKey }?.let { row.asPending(it) } ?: row
                }
        return EpisodeListUiState(
            feedUrl = feedUrl,
            feedTitle = feedTitle,
            filter = filter,
            content =
            if (rows.isEmpty()) {
                EpisodeListUiState.Content.Empty(filter)
            } else {
                EpisodeListUiState.Content.Episodes(rows)
            },
            sections = monthSectionsFor(rows, zone),
            queueStatus = queueStatusFor(folder, rows),
            selection = selection,
            isRefreshing = refreshing,
            pendingBulk = pendingBulk,
            pendingMarkAll = pendingMarkAll,
            pendingSelectionAction = pendingSelectionAction,
            pendingUndo = pendingUndo,
            rowFocus = rowFocus,
            feedError = feedError,
            isOffline = !online,
            swipeMapping = mapping,
            // The overflow reads "Download all (n)"; n is the *undecided* count, so the item is
            // meaningless — and hidden — on any filter but "to decide".
            downloadAllCount = if (filter == EpisodeFilter.TO_DECIDE) rows.size else 0,
        )
    }

    // `@Suppress("CyclomaticComplexMethod")`: an exhaustive `when` over a sealed event hierarchy.
    // Its complexity is the number of events, and splitting it would hide the one place that lists
    // every thing this screen can do.
    @Suppress("CyclomaticComplexMethod")
    fun onEvent(event: EpisodeListEvent) {
        when (event) {
            is EpisodeListEvent.RowClicked -> emit(EpisodeListEffect.OpenDetail(event.episodeKey))
            EpisodeListEvent.BackClicked -> emit(EpisodeListEffect.NavigateUp)
            EpisodeListEvent.ActivityClicked -> emit(EpisodeListEffect.OpenActivity)
            EpisodeListEvent.FeedErrorDetailsClicked -> emit(EpisodeListEffect.OpenErrorLog)
            is EpisodeListEvent.FilterChanged -> {
                filter.value = event.filter
                // A filter change invalidates a selection made under the old one: acting on rows the
                // user can no longer see is exactly the accidental bulk action §14.2 warns about.
                selecting.clear()
            }
            is EpisodeListEvent.SelectionStarted -> startSelecting(event.episodeKey)
            EpisodeListEvent.SelectionOpened -> selecting.start(emptySet(), currentRowCount())
            is EpisodeListEvent.SelectionToggled -> selecting.toggle(event.episodeKey, currentRowCount())
            EpisodeListEvent.SelectionCleared -> selecting.clear()
            EpisodeListEvent.SelectAllInFilter -> selectAll()
            // Opens the confirmation and writes nothing; only BulkConfirmed writes.
            is EpisodeListEvent.SelectionActionRequested -> selecting.ask(event.action)
            EpisodeListEvent.SelectionActionDismissed -> selecting.stopAsking()
            is EpisodeListEvent.Triage -> {
                if (event.action.changesState) goOnAfter(setOf(event.episodeKey))
                viewModelScope.launch { actions.perform(listOf(event.episodeKey), event.action) }
            }
            is EpisodeListEvent.SwipeCommitted -> onSwipe(event.episodeKey, event.direction)
            is EpisodeListEvent.BulkConfirmed -> {
                goOnAfter(event.keys)
                viewModelScope.launch {
                    selecting.stopAsking()
                    actions.perform(event.keys.toList(), event.action)
                    selecting.clear()
                }
            }
            EpisodeListEvent.DownloadAllRequested -> viewModelScope.launch { emitDownloadAllPreview() }
            is EpisodeListEvent.DownloadAllConfirmed ->
                viewModelScope.launch {
                    pendingBulk.value = null
                    actions.perform(event.keys, EpisodeUiAction.DOWNLOAD)
                }
            EpisodeListEvent.DownloadAllDismissed -> pendingBulk.value = null
            // Confirmed before writing, like every other bulk mark-as-played: these become `PLAY`
            // actions on a shared log and no undo reaches them (decisions/0013).
            EpisodeListEvent.MarkAllRequested ->
                pendingMarkAll.value =
                    (state.value.content as? EpisodeListUiState.Content.Episodes)
                        ?.items
                        ?.map { it.episodeKey }
                        ?.takeIf { it.isNotEmpty() }
            EpisodeListEvent.MarkAllConfirmed ->
                viewModelScope.launch {
                    val keys = pendingMarkAll.value.orEmpty()
                    pendingMarkAll.value = null
                    if (keys.isNotEmpty()) actions.perform(keys, EpisodeUiAction.MARK_AS_PLAYED)
                }
            EpisodeListEvent.MarkAllDismissed -> pendingMarkAll.value = null
            // Nothing was written, so the row simply returns to undecided (`UI.adoc` §12.3).
            EpisodeListEvent.UndoRequested -> undo.undo()?.let(::cameBack)
            // Both mean "fetch this feed again"; the banner is simply the affordance a user who is
            // looking at the failure will reach for first.
            EpisodeListEvent.PullToRefresh, EpisodeListEvent.RetryFeedClicked -> refresh()
            // The fix lives outside this screen (the SAF picker, or the user freeing space), so the
            // host handles it; S2 only reports that the queue is held.
            EpisodeListEvent.PausedBannerActionClicked -> emit(EpisodeListEffect.ResolvePausedQueue)
        }
    }

    private fun onSwipe(episodeKey: String, direction: SwipeDirection) {
        viewModelScope.launch {
            // Read from the stored mapping rather than from `state.value`: the swipe background
            // renders from the same setting, so the gesture and its label cannot disagree
            // (UI.adoc §12.1) — and this stays correct even before anything collects `state`.
            val action = settingsRepository.observeSwipeMapping().first().triageFor(direction) ?: return@launch
            val windowMs = undoWindowMs()
            goOnAfter(setOf(episodeKey))
            undo.hold(PendingUndo(episodeKey, action), windowMs)
            emit(EpisodeListEffect.ShowUndo(action, windowMs = windowMs))
        }
    }

    /** A decided episode stays only in *All*. Everywhere else, a screen reader needs another row to go on with. */
    private fun goOnAfter(decided: Set<String>) {
        if (filter.value != EpisodeFilter.ALL) focus.moveTo(currentRows().rowAfter(decided))
    }

    /** The top bar is another one while selecting, and a screen reader may then look for a new place. */
    private fun startSelecting(episodeKey: String) {
        selecting.start(setOf(episodeKey), currentRowCount())
        focus.moveTo(episodeKey)
    }

    private fun cameBack(undone: PendingUndo) {
        focus.moveTo(undone.episodeKey)
        emit(EpisodeListEffect.HideUndo)
    }

    override fun onCleared() {
        undo.commitOnLeaving()
        super.onCleared()
    }

    /**
     * Produces the confirmation dialog's preview and **writes nothing** — `decisions/0014`'s
     * whole safeguard is that the count is named before anything happens. Only
     * [EpisodeListEvent.DownloadAllConfirmed] writes.
     */
    private suspend fun emitDownloadAllPreview() {
        val undecided =
            listRepository.undecided(BulkScope(kind = BulkScopeKind.ALL_UNDECIDED, feedUrl = feedUrl))
        pendingBulk.value = if (undecided.isEmpty()) null else buildBulkPreview(undecided, spaceProbe.freeBytes())
    }

    private fun refresh() {
        viewModelScope.launch {
            // Checked before anything is started: an offline pull returns immediately rather than
            // hanging on a timeout the user could have been told about instantly (UI.adoc §12.10).
            if (!connectivityMonitor.observe().first().online) {
                emit(EpisodeListEffect.ShowMessage(SnackbarText.Offline))
                return@launch
            }
            // Held until the refreshed rows arrive rather than cleared on the next line: enqueueing is
            // synchronous, so clearing it here would make `isRefreshing` never observably true and the
            // pull-to-refresh indicator would never appear.
            refreshing.value = true
            try {
                // Both halves, and the indicator covers both — `UI.adoc` §4 specifies a sync pass
                // *and* a feed refresh, and until issue #60 only the second one happened. Which is
                // why pulling to refresh could not make a decision reach Nextcloud, nor bring one
                // back: the gesture fetched RSS and touched the server's action log not at all.
                //
                // Sequential rather than parallel: the sync pulls the subscription list, and a feed
                // refresh that starts first would be refreshing yesterday's set of feeds.
                scheduler.syncAndAwait()
                scheduler.requestFeedRefresh(feedUrl)
            } finally {
                refreshing.value = false
            }
        }
    }

    private fun selectAll() {
        val rows = currentRows()
        if (rows.isEmpty()) return
        selecting.start(rows.map { it.episodeKey }.toSet(), rows.size)
    }

    private fun currentRows(): List<EpisodeUi> =
        (state.value.content as? EpisodeListUiState.Content.Episodes)?.items.orEmpty()

    private fun currentRowCount(): Int = currentRows().size

    private fun emit(effect: EpisodeListEffect) {
        effects.trySend(effect)
    }

    private data class Snapshot(
        val filter: EpisodeFilter,
        val selection: Selection?,
        val refreshing: Boolean,
        val pendingBulk: BulkPreview?,
        val folder: FolderState,
        val mapping: SwipeMapping,
        val online: Boolean,
        val pendingMarkAll: List<String>?,
        val pendingSelectionAction: EpisodeUiAction?,
        val pendingUndo: PendingUndo?,
        val rowFocus: RowFocus?,
    )

    /** `combine` tops out at five sources; these four are all "transient chrome". */
    private data class Chrome(
        val refreshing: Boolean,
        val pendingBulk: BulkPreview?,
        val folder: FolderState,
        val pendingMarkAll: List<String>?,
        val pendingSelectionAction: EpisodeUiAction?,
    )
}

/**
 * The scheduling surface a screen is allowed to touch.
 *
 * A view model never sees `WorkManager` (`UI.adoc` §B0.2); `:app`'s `WorkScheduler`
 * implements this, which also keeps `:feature:episodes` free of a WorkManager dependency and
 * therefore testable without Robolectric.
 */
interface EpisodeScheduler {
    fun enqueueDownload(episodeKey: String, userRequested: Boolean)

    fun cancelDownload(episodeKey: String)

    /** Suspends until the refresh reaches a terminal state, so the UI can show it for its duration. */
    suspend fun requestFeedRefresh(feedUrl: String?)

    /**
     * A full sync pass — subscriptions, outbox, episode actions, reconcile — suspending until it
     * finishes, for the same reason [requestFeedRefresh] does: `UI.adoc` §4 says pull-to-refresh
     * holds its indicator for *the whole chain*, and half a chain is what shipped until issue #60.
     *
     * Distinct from [SyncTrigger.requestSyncNow], which is fire-and-forget and is what a *writer*
     * uses — a triage decision must never block on the network to be recorded. Same work underneath;
     * the difference is whether anyone is waiting to be told it finished.
     */
    suspend fun syncAndAwait()
}

/**
 * Whether a logged feed failure is still the *current* state of this feed.
 *
 * The rule is "newer than the last successful refresh", not "exists": an error from three days ago
 * that a later refresh cleared must not sit on the screen for ever. A feed that has never been
 * refreshed has no success to compare against, so any error stands.
 *
 * This is why a 304 has to move `lastRefreshedAt` (see `FeedRefresher`): a feed that is reached
 * successfully and is merely unchanged would otherwise never clear its banner.
 */
internal fun LogEntry?.isNewerThanLastSuccess(feed: Feed?): Boolean {
    val error = this ?: return false
    return error.at > (feed?.lastRefreshedAt ?: 0L)
}
