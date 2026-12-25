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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.drehtuer.nextpod.core.model.Feed
import net.drehtuer.nextpod.core.model.port.EpisodeLedgerRepository
import net.drehtuer.nextpod.core.model.port.EpisodeListItem
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.InboxRepository
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SwipeDirection

/** Survives a rotation and a look at another screen without projecting the whole library again. */
private const val SUBSCRIPTION_TIMEOUT_MS = 5_000L

/**
 * The undecided episodes of all podcasts (`UI.adoc` §4). What may change on screen, and when, is
 * [InboxList]'s job; this class feeds it and carries out decisions.
 *
 * It shares [EpisodeActions], [UndoWindow] and [SelectionHolder] with [EpisodeListViewModel], so that an
 * episode is decided on in the same way in both lists.
 */
@Suppress("LongParameterList")
class InboxViewModel(
    private val inboxRepository: InboxRepository,
    private val feedRepository: FeedRepository,
    private val episodeRepository: EpisodeRepository,
    private val ledgerRepository: EpisodeLedgerRepository,
    private val settingsRepository: SettingsRepository,
    triageWriter: TriageWriter,
    scheduler: EpisodeScheduler,
    private val spaceProbe: DownloadSpaceProbe,
    private val refresh: LibraryRefresh,
    private val zone: ZoneId = ZoneId.systemDefault(),
    commitScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** Never the main thread: this goes through the whole library (issue #91). */
    private val projectionContext: CoroutineContext = Dispatchers.Default,
    private val undoWindowMs: () -> Long = { UNDO_WINDOW_MS },
) : ViewModel() {
    private val list = MutableStateFlow(InboxList())
    private val confirmation = MutableStateFlow<InboxConfirmation?>(null)

    private val effects = Channel<EpisodeEffect>(Channel.BUFFERED)
    val effect: Flow<EpisodeEffect> = effects.receiveAsFlow()

    private val actions = EpisodeActions(episodeRepository, triageWriter, scheduler) { effects.trySend(it) }
    private val selecting = SelectionHolder()
    private val focus = RowFocusHolder()
    private val undo =
        UndoWindow(viewModelScope, commitScope) {
            actions.perform(listOf(it.episodeKey), it.action, notify = false)
        }

    /** Conflated: several reasons to take the list again are one, and it is taken by one at a time. */
    private val takeRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            takeRequests.receiveAsFlow().collect {
                // Not under the user's finger while episodes are being ticked.
                selecting.selection.first { selection -> selection == null }
                takeRows()
            }
        }
        viewModelScope.launch { refresh.completed.collect { takeRequests.trySend(Unit) } }
        viewModelScope.launch(projectionContext) {
            inboxRepository.observeDecisions().collect { decisions ->
                list.update { it.withDecisions(decisions) }
                if (list.value.shouldTakeNewEpisodes) takeRequests.trySend(Unit)
            }
        }
    }

    val state: StateFlow<InboxUiState> =
        combine(
            // On its own, so that ticking an episode does not go through the whole library again.
            list.map { it.toContent(zone) to it.undecidedCount }.distinctUntilChanged(),
            selecting.selection,
            confirmation,
            settingsRepository.observeSwipeMapping(),
            combine(undo.pending, focus.current, ::Pair),
        ) { (content, count), selection, confirmation, mapping, (pendingUndo, rowFocus) ->
            InboxUiState(content, count, selection, confirmation, mapping, pendingUndo != null, rowFocus)
        }.flowOn(projectionContext)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), InboxUiState())

    private suspend fun takeRows() {
        val episodes = inboxRepository.undecided()
        val feeds = feedRepository.getAll().associateBy { it.url }
        val rows =
            withContext(projectionContext) { episodes.map { EpisodeListItem(it, null).toInboxRow(feeds[it.feedUrl]) } }
        list.update { it.copy(rows = rows) }
    }

    fun onEvent(event: InboxEvent) {
        when (event) {
            InboxEvent.Reopened -> takeRequests.trySend(Unit)
            is EpisodeListEvent.RowClicked -> effects.trySend(EpisodeListEffect.OpenDetail(event.episodeKey))
            is EpisodeListEvent.Triage -> perform(event.episodeKey, event.action)
            is EpisodeListEvent.SwipeCommitted -> onSwipe(event.episodeKey, event.direction)
            EpisodeListEvent.UndoRequested ->
                undo.undo()?.let { undone ->
                    list.update { it.stay(undone.episodeKey) }
                    focus.moveTo(undone.episodeKey)
                    effects.trySend(EpisodeListEffect.HideUndo)
                }
            is EpisodeListEvent.SelectionStarted -> startSelecting(event.episodeKey)
            is EpisodeListEvent.SelectionToggled -> selecting.toggle(event.episodeKey, rowCount())
            EpisodeListEvent.SelectionCleared -> {
                selecting.clear()
                confirmation.value = null
            }
            is EpisodeListEvent.SelectionActionRequested -> viewModelScope.launch { ask(event.action) }
            EpisodeListEvent.SelectionActionDismissed -> confirmation.value = null
            is EpisodeListEvent.BulkConfirmed -> viewModelScope.launch { performOnSelection(event) }
        }
    }

    /** The top bar is another one while selecting, and a screen reader may then look for a new place. */
    private fun startSelecting(episodeKey: String) {
        selecting.start(setOf(episodeKey), rowCount())
        focus.moveTo(episodeKey)
    }

    private fun perform(episodeKey: String, action: EpisodeUiAction) {
        // At once, instead of when the ledger says so: the row must not stay to be tapped a second time.
        if (action.decides) leave(listOf(episodeKey))
        viewModelScope.launch { actions.perform(listOf(episodeKey), action) }
    }

    private fun onSwipe(episodeKey: String, direction: SwipeDirection) {
        viewModelScope.launch {
            val action = settingsRepository.observeSwipeMapping().first().triageFor(direction) ?: return@launch
            val title = list.value.rows?.firstOrNull { it.episodeKey == episodeKey }?.title
            val windowMs = undoWindowMs()
            leave(listOf(episodeKey))
            // Before holding, which first writes the decision before it.
            effects.trySend(EpisodeListEffect.ShowUndo(action, title, windowMs))
            undo.hold(PendingUndo(episodeKey, action), windowMs)
        }
    }

    private fun leave(keys: List<String>) {
        val next = list.value.listed.rowAfter(keys)
        list.update { it.leave(keys) }
        focus.moveTo(next)
    }

    /** Asks and writes nothing. Naming the number first is the safeguard (`decisions/0034`). */
    private suspend fun ask(action: EpisodeUiAction) {
        val keys = selecting.selection.value?.keys.orEmpty()
        val episodes = keys.mapNotNull { episodeRepository.get(it) }
        val titles = feedRepository.getAll().associate { it.url to it.displayTitle }
        val preview = buildBulkPreview(episodes, spaceProbe.freeBytes())
        // The user may have stopped selecting meanwhile.
        if (selecting.selection.value?.keys != keys) return
        confirmation.value =
            InboxConfirmation(action, preview, preview.perFeed.map { titles[it.feedUrl] ?: it.feedUrl })
    }

    /**
     * A sync may have brought in decisions while the dialog was open. Those episodes are left out, and the
     * message names the number that is really done.
     */
    private suspend fun performOnSelection(event: EpisodeListEvent.BulkConfirmed) {
        confirmation.value = null
        selecting.clear()
        val open = event.keys.filter { ledgerRepository.get(it)?.state.isUndecided }
        if (open.isEmpty()) {
            effects.trySend(EpisodeListEffect.ShowMessage(SnackbarText.AlreadyHandled))
            return
        }
        leave(open)
        actions.perform(open, event.action)
    }

    private fun rowCount(): Int = list.value.rows?.size ?: 0

    override fun onCleared() {
        undo.commitOnLeaving()
        super.onCleared()
    }
}

/** Without the size: the podcast's name needs the room, and the confirmation of a selection names it. */
private fun EpisodeListItem.toInboxRow(feed: Feed?): EpisodeUi = toUi(
    feedTitle = feed?.displayTitle ?: episode.feedUrl,
    feedArtworkUrl = feed?.imageUrl,
).copy(sizeBytes = null)

/** The address until the first fetch brings a title, like everywhere else. */
private val Feed.displayTitle: String get() = title.ifBlank { url }
