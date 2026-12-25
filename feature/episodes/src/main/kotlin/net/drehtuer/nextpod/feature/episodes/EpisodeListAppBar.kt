// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogNote
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.NextPodBottomBar
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodMenu
import net.drehtuer.nextpod.core.ui.NextPodMenuItem
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.SideButton

/** The bar of a podcast (`UI.adoc` §5). While selecting, the bar of the selection takes its place. */
@Composable
internal fun EpisodeListAppBar(state: EpisodeListUiState, onEvent: (EpisodeListEvent) -> Unit) {
    // It replaces the bar instead of adding to it: "back" beside "3 selected" invites leaving the
    // screen when the user means to leave the selection.
    if (state.selection != null) {
        // Everything the current filter shows, never every episode of the podcast.
        SelectionAppBar(
            count = state.selection.keys.size,
            onEvent = onEvent,
            onSelectAll = { onEvent(EpisodeListEvent.SelectAllInFilter) },
        )
        return
    }
    // The address of the feed until the first refresh brings a title.
    NextPodTopBar(title = state.feedTitle, onBack = { onEvent(EpisodeListEvent.BackClicked) }) {
        NextPodIconButton(NextPodIcons.Activity, "Activity", onClick = { onEvent(EpisodeListEvent.ActivityClicked) })
        ListOverflow(state, onEvent)
    }
}

/** @param onSelectAll `null` in the inbox, where there is no such button (`decisions/0034`). */
@Composable
internal fun SelectionAppBar(count: Int, onEvent: (EpisodeEvent) -> Unit, onSelectAll: (() -> Unit)? = null) {
    BackHandler { onEvent(EpisodeListEvent.SelectionCleared) }
    NextPodTopBar(
        title = {
            Text(
                text = if (count == 0) "Select episodes" else "$count selected",
                // Spoken on every change. Without it, a screen reader never tells that a tap did
                // something (UI.adoc §12.12).
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
        navigation = {
            NextPodIconButton(
                NextPodIcons.Close,
                "Leave selection mode",
                onClick = { onEvent(EpisodeListEvent.SelectionCleared) },
            )
        },
        raised = true,
    ) {
        onSelectAll?.let { NextPodIconButton(NextPodIcons.SelectAll, "Select all", onClick = it) }
    }
}

/**
 * What to do with the selection. Both buttons only ask: the dialog names the count, and nothing is
 * written before it is confirmed (`decisions/0014`).
 */
@Composable
internal fun SelectionBottomBar(selection: Selection, onEvent: (EpisodeEvent) -> Unit) {
    val any = selection.keys.isNotEmpty()
    NextPodBottomBar {
        SideButton(
            text = "Mark as played",
            onClick = { onEvent(EpisodeListEvent.SelectionActionRequested(EpisodeUiAction.MARK_AS_PLAYED)) },
            modifier = Modifier.weight(1f),
            icon = NextPodIcons.Played,
            enabled = any,
        )
        MainButton(
            text = "Download",
            onClick = { onEvent(EpisodeListEvent.SelectionActionRequested(EpisodeUiAction.DOWNLOAD)) },
            modifier = Modifier.weight(1f),
            icon = NextPodIcons.Download,
            enabled = any,
        )
    }
}

/** Names the exact count and, for *Mark as played*, where that goes (`UI.adoc` §5, `decisions/0014`). */
@Composable
internal fun SelectionActionDialog(
    action: EpisodeUiAction,
    selection: Selection,
    onEvent: (EpisodeListEvent) -> Unit,
) {
    val count = selection.keys.size
    val episodes = if (count == 1) "1 episode" else "$count episodes"
    val download = action == EpisodeUiAction.DOWNLOAD
    NextPodDialog(
        title = if (download) "Download $episodes?" else "Mark $episodes as played?",
        dismiss = DialogAction("Cancel") { onEvent(EpisodeListEvent.SelectionActionDismissed) },
        confirm =
        DialogAction(if (download) "Download" else "Mark as played") {
            onEvent(EpisodeListEvent.BulkConfirmed(action, selection.keys))
        },
    ) {
        if (!download) PlayedExplanation()
    }
}

/** What a bulk *Mark as played* does and does not do. No undo reaches it, so it is said before. */
@Composable
internal fun PlayedExplanation() {
    DialogText("Downloaded files stay in your folder. NextPod never deletes files.")
    DialogNote("This is sent to Nextcloud, so your other apps see it too.")
}

/**
 * *Download all* and *Select episodes*. In a menu on purpose: downloading all is a command for a set
 * the user can see, not something that invites itself (`decisions/0014`).
 *
 * Only while there is something to decide. Every other filter shows episodes that are decided
 * already; a long press still selects there.
 */
@Composable
private fun ListOverflow(state: EpisodeListUiState, onEvent: (EpisodeListEvent) -> Unit) {
    if (state.downloadAllCount == 0) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        NextPodIconButton(NextPodIcons.Overflow, "More actions", onClick = { expanded = true })
        NextPodMenu(expanded, onDismiss = { expanded = false }) {
            NextPodMenuItem(
                text = "Download all (${state.downloadAllCount})",
                icon = NextPodIcons.Download,
                onClick = {
                    // Asks for the preview. Only the dialog writes.
                    expanded = false
                    onEvent(EpisodeListEvent.DownloadAllRequested)
                },
                unavailable = (state.queueStatus as? QueueStatus.Paused)?.shortReason,
            )
            NextPodMenuItem("Select episodes", NextPodIcons.Checked, onClick = {
                expanded = false
                onEvent(EpisodeListEvent.SelectionOpened)
            })
        }
    }
}

/** The banner says it in full. A menu item has room for a few words. */
private val QueueStatus.Paused.shortReason: String
    get() =
        when (cause) {
            QueueStatus.PauseCause.FOLDER_NOT_CHOSEN -> "no folder chosen"
            QueueStatus.PauseCause.FOLDER_REVOKED -> "folder unavailable"
            QueueStatus.PauseCause.DISK_FULL -> "no space left"
        }
