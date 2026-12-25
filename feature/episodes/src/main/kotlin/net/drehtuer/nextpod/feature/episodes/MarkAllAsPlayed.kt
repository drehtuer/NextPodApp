// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.TextButtonInset

/**
 * *Mark all as played*, on the **Downloaded** filter only.
 *
 * Scoped there deliberately. On *To decide* the equivalent already exists in S4 with a per-feed
 * preview (`decisions/0013`), and on *Played* it would be a no-op. What it answers is
 * the case the author actually hit: a pile of episodes already fetched onto the phone, all of which
 * should stop being offered anywhere else.
 *
 * It confirms first, and that is not decoration — this writes `PLAY` actions to a shared log that
 * other clients act on, and no undo reaches them.
 */
@Composable
internal fun MarkAllRow(state: EpisodeListUiState, onEvent: (EpisodeListEvent) -> Unit) {
    val items = (state.content as? EpisodeListUiState.Content.Episodes)?.items.orEmpty()
    if (state.filter != EpisodeFilter.DOWNLOADED || items.isEmpty()) return

    PlainButton(
        text = "Mark all ${items.size} as played",
        onClick = { onEvent(EpisodeListEvent.MarkAllRequested) },
        // The label, not the edge of the button, stands on the line of the chips above.
        modifier = Modifier.padding(horizontal = RowPadding - TextButtonInset),
    )
}

/** Names the count and says where the state goes, as the bulk preview in the settings does. */
@Composable
internal fun MarkAllDialog(keys: List<String>, onEvent: (EpisodeListEvent) -> Unit) {
    NextPodDialog(
        title = "Mark ${keys.size} downloaded episodes as played?",
        dismiss = DialogAction("Cancel") { onEvent(EpisodeListEvent.MarkAllDismissed) },
        confirm = DialogAction("Mark as played") { onEvent(EpisodeListEvent.MarkAllConfirmed) },
    ) { PlayedExplanation() }
}
