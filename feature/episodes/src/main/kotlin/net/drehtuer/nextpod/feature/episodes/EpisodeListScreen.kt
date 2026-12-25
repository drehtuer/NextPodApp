// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.ZoneId
import net.drehtuer.nextpod.core.ui.Banner
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.EmptyState
import net.drehtuer.nextpod.core.ui.FilterRow
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.PlaceholderRows
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.Tone
import net.drehtuer.nextpod.core.ui.chromeGutterPadding
import net.drehtuer.nextpod.core.ui.listGutterPadding

internal const val SNIPPET_LINES = 2
internal const val TITLE_LINES = 2

/**
 * S2 — the episodes of one podcast (`UI.adoc` §5).
 *
 * It renders [state] and emits [onEvent], and holds no decision of its own. What an episode offers
 * comes from `EpisodeUi.actions`, which the view model computed once, so the row, its menu and the
 * accessibility actions cannot disagree (`UI.adoc` §12.6).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeListScreen(
    state: EpisodeListUiState,
    onEvent: (EpisodeListEvent) -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
) {
    val dates = DateContext(zone, now.atZone(zone).year)
    Scaffold(
        modifier = modifier,
        topBar = { EpisodeListAppBar(state, onEvent) },
        bottomBar = { state.selection?.let { SelectionBottomBar(it, onEvent) } },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onEvent(EpisodeListEvent.PullToRefresh) },
            modifier =
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = MaxContentWidth)) {
                    ListHeader(state, dates, onEvent)

                    when (val content = state.content) {
                        EpisodeListUiState.Content.Loading -> PlaceholderRows("Loading episodes")
                        is EpisodeListUiState.Content.Empty -> NothingHere(content.filter, onEvent)
                        is EpisodeListUiState.Content.Episodes -> EpisodeRows(content.items, state, onEvent, dates)
                    }
                }
            }
        }
    }

    state.pendingBulk?.let { DownloadAllDialog(it, state.feedTitle, onEvent) }
    state.pendingMarkAll?.let { MarkAllDialog(it, onEvent) }
    // Both non-null only together: the action is only ever requested from the selection bar.
    state.pendingSelectionAction?.let { action ->
        state.selection?.let { selection -> SelectionActionDialog(action, selection, onEvent) }
    }
}

/**
 * Banners, filters and *Mark all as played*.
 *
 * They are outside the list, so they take only what the list's gutter has beyond their own padding.
 * Otherwise chips and rows would stand on different lines (issue #92).
 */
@Composable
private fun ListHeader(state: EpisodeListUiState, dates: DateContext, onEvent: (EpisodeListEvent) -> Unit) {
    // While selecting, the list is about one thing only, and a filter would throw the selection away.
    if (state.inSelectionMode) return
    Column(modifier = Modifier.padding(chromeGutterPadding())) {
        FilterRow(EpisodeFilter.entries, state.filter, { it.label }) { onEvent(EpisodeListEvent.FilterChanged(it)) }
        (state.queueStatus as? QueueStatus.Paused)?.let {
            PausedBanner(it, onFix = { onEvent(EpisodeListEvent.PausedBannerActionClicked) })
        }
        if (state.isOffline) OfflineBanner()
        // Above the list, never in its place: a failed refresh keeps the episodes (UI.adoc §5).
        state.feedError?.let { FeedErrorBanner(it, state.refreshedAt, dates, onEvent) }
        MarkAllRow(state, onEvent)
    }
}

/**
 * The feed could not be loaded. [message] is the sentence that also went to the error log, so that the
 * two cannot describe one failure differently.
 */
@Composable
private fun FeedErrorBanner(
    message: String,
    refreshedAt: Instant?,
    dates: DateContext,
    onEvent: (EpisodeListEvent) -> Unit,
) {
    Banner(
        tone = Tone.ERROR,
        icon = NextPodIcons.SyncFailed,
        title = message,
        modifier = BannerPlace,
        detail = refreshedAt?.let { "These are the episodes from ${it.dayAndMonth(dates.zone, dates.currentYear)}." },
    ) { ink ->
        PlainButton("Try again", onClick = { onEvent(EpisodeListEvent.RetryFeedClicked) }, color = ink)
        PlainButton("Details", onClick = { onEvent(EpisodeListEvent.FeedErrorDetailsClicked) }, color = ink)
    }
}

private val EpisodeFilter.label: String
    get() =
        when (this) {
            EpisodeFilter.TO_DECIDE -> "To decide"
            EpisodeFilter.DOWNLOADED -> "Downloaded"
            EpisodeFilter.PLAYED_OR_HANDLED -> "Played"
            EpisodeFilter.ALL -> "All"
        }

@Composable
private fun NothingHere(filter: EpisodeFilter, onEvent: (EpisodeListEvent) -> Unit) {
    val undecided = filter == EpisodeFilter.TO_DECIDE
    EmptyState(
        icon = if (undecided) NextPodIcons.AllDone else NextPodIcons.Empty,
        title = if (undecided) "Nothing to decide in this podcast." else "Nothing here.",
        action =
        if (filter == EpisodeFilter.ALL) {
            null
        } else {
            { PlainButton("Show all episodes", { onEvent(EpisodeListEvent.FilterChanged(EpisodeFilter.ALL)) }) }
        },
    )
}

@Composable
private fun EpisodeRows(
    items: List<EpisodeUi>,
    state: EpisodeListUiState,
    onEvent: (EpisodeListEvent) -> Unit,
    dates: DateContext,
) {
    val headers = rememberMonthHeaders(state.sections)
    val listState = rememberLazyListState()
    FollowRowFocus(state.rowFocus, items, listState)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = if (state.inSelectionMode) selectionPadding() else listGutterPadding(),
    ) {
        episodeRows(
            items = items,
            headers = headers,
            state =
            RowsState(
                selection = state.selection,
                mapping = state.swipeMapping,
                canUndo = state.pendingUndo != null,
                focus = state.rowFocus,
            ),
            dates = dates,
            onEvent = onEvent,
        )
    }
}

@Composable
private fun DownloadAllDialog(preview: BulkPreview, podcast: String, onEvent: (EpisodeListEvent) -> Unit) {
    val episodes = if (preview.count == 1) "1 episode" else "${preview.count} episodes"
    val size = preview.estimatedBytes?.let { " About ${it.formatSize()}." }.orEmpty()
    NextPodDialog(
        title = "Download $episodes?",
        dismiss = DialogAction("Cancel") { onEvent(EpisodeListEvent.DownloadAllDismissed) },
        confirm = DialogAction("Download") { onEvent(EpisodeListEvent.DownloadAllConfirmed(preview.episodeKeys)) },
    ) {
        DialogText("Everything in “To decide” of $podcast.$size")
        SpaceWarning(preview)
    }
}

/** Only a warning. The size is an estimate and must not veto the user (`decisions/0014`). */
@Composable
internal fun SpaceWarning(preview: BulkPreview) {
    if (!preview.exceedsFreeSpace) return
    Banner(
        tone = Tone.ERROR,
        icon = NextPodIcons.Warning,
        title =
        "Only ${preview.freeBytes?.formatSize()} are free in the download folder, so some episodes may not fit.",
    )
}
