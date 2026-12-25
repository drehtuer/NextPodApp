// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogNote
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.listGutterPadding

/** The [header] is an item with a key, so that new episodes appear below it while the list is at its top. */
internal const val HEADER_KEY = "header"

/** The undecided episodes of all podcasts (`UI.adoc` §4), with the same rows as in a podcast. */
@Composable
internal fun InboxRows(
    episodes: InboxUiState.Content.Episodes,
    state: InboxUiState,
    listState: LazyListState,
    dates: DateContext,
    onEvent: (InboxEvent) -> Unit,
    header: @Composable () -> Unit,
) {
    val months = rememberMonthHeaders(episodes.sections)
    FollowRowFocus(state.rowFocus, episodes.items, listState, itemsBefore = 1)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = if (state.selection == null) listGutterPadding() else selectionPadding(),
    ) {
        item(key = HEADER_KEY) {
            // While selecting, the list is about one thing only. The place is kept, because an item that
            // comes back above the first row would be out of view.
            if (state.selection == null) header() else Spacer(Modifier.height(1.dp))
        }
        episodeRows(
            items = episodes.items,
            headers = months,
            state =
            RowsState(
                selection = state.selection,
                mapping = state.swipeMapping,
                canUndo = state.canUndo,
                focus = state.rowFocus,
                namePodcast = true,
            ),
            dates = dates,
            onEvent = onEvent,
        )
    }
}

/** Names the number, the podcasts and the size before anything is written (`decisions/0034`). */
@Composable
internal fun InboxConfirmationDialog(question: InboxConfirmation, onEvent: (InboxEvent) -> Unit) {
    val preview = question.preview
    val episodes = if (preview.count == 1) "1 episode" else "${preview.count} episodes"
    val download = question.action == EpisodeUiAction.DOWNLOAD
    NextPodDialog(
        title = if (download) "Download $episodes?" else "Mark $episodes as played?",
        dismiss = DialogAction("Cancel") { onEvent(EpisodeListEvent.SelectionActionDismissed) },
        confirm =
        DialogAction(if (download) "Download" else "Mark as played") {
            onEvent(EpisodeListEvent.BulkConfirmed(question.action, preview.episodeKeys.toSet()))
        },
    ) {
        if (download) {
            val size = preview.estimatedBytes?.let { " About ${it.formatSize()}." }.orEmpty()
            DialogText(fromPodcasts(question.podcasts) + size)
            SpaceWarning(preview)
            DialogNote("You can cancel each download in Activity.")
        } else {
            DialogText(fromPodcasts(question.podcasts))
            PlayedExplanation()
        }
    }
}

internal fun fromPodcasts(titles: List<String>): String = when (titles.size) {
    0 -> ""
    1 -> "From ${titles.single()}."
    else -> "From ${titles.size} podcasts: ${titles.dropLast(1).joinToString()} and ${titles.last()}."
}
