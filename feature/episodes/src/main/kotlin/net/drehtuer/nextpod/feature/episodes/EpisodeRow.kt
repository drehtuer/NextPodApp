// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.ui.DownloadBar
import net.drehtuer.nextpod.core.ui.MinRowHeight
import net.drehtuer.nextpod.core.ui.NextPodArtwork
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodMenu
import net.drehtuer.nextpod.core.ui.NextPodMenuItem
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.StateLine

/** How far the ground of a selected row reaches beyond its content. */
internal val SelectedRowInset = 8.dp

/**
 * One episode in a list (`UI.adoc` §5). The screen owns what is around the list; this owns what a
 * single episode looks like.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EpisodeRow(
    episode: EpisodeUi,
    selected: Boolean,
    inSelectionMode: Boolean,
    onEvent: (EpisodeEvent) -> Unit,
    dates: DateContext,
    namePodcast: Boolean = false,
) {
    val select =
        if (inSelectionMode) {
            EpisodeListEvent.SelectionToggled(episode.episodeKey)
        } else {
            EpisodeListEvent.SelectionStarted(episode.episodeKey)
        }
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = MinRowHeight)
            .then(if (inSelectionMode) Modifier.clip(shape) else Modifier)
            // Tapping the row opens the episode and never decides: a mis-tap must not queue a
            // download (UI.adoc §5).
            .combinedClickable(
                onLongClick = { onEvent(EpisodeListEvent.SelectionStarted(episode.episodeKey)) },
                onClick = {
                    onEvent(if (inSelectionMode) select else EpisodeListEvent.RowClicked(episode.episodeKey))
                },
            ).semantics {
                // A long press alone is out of reach with a screen reader (UI.adoc §12.12), so the
                // same event is also a spoken action.
                customActions =
                    listOf(
                        CustomAccessibilityAction(if (inSelectionMode) "Toggle selection" else "Select") {
                            onEvent(select)
                            true
                        },
                    )
                if (inSelectionMode) this.selected = selected
            }.background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            )
            // No room at the sides outside the selection mode: the list keeps the swipe surface away
            // from the edges of the screen (issue #92).
            .padding(horizontal = if (inSelectionMode) SelectedRowInset else 0.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
        verticalAlignment = Alignment.Top,
    ) {
        NextPodArtwork(url = episode.artworkUrl, title = episode.title, faded = episode.isDeEmphasised)
        EpisodeRowBody(episode, selected, dates, namePodcast, Modifier.weight(1f))
        if (inSelectionMode) {
            NextPodIcon(
                icon = if (selected) NextPodIcons.Checked else NextPodIcons.Unchecked,
                contentDescription = if (selected) "Selected" else "Not selected",
                modifier = Modifier.padding(top = 16.dp),
                tint =
                if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        } else {
            EpisodeMenu(episode, episode.actions, "Actions for ${episode.title}") {
                onEvent(EpisodeListEvent.Triage(episode.episodeKey, it))
            }
        }
    }
}

/**
 * The menu of an episode, and the way to every swipe without a gesture (`UI.adoc` §12.1).
 *
 * It shows [actions] and decides nothing itself, so that the menu, the swipe and the episode screen
 * cannot disagree about what an episode offers (§12.6).
 */
@Composable
internal fun EpisodeMenu(
    episode: EpisodeUi,
    actions: Collection<EpisodeUiAction>,
    label: String,
    onAction: (EpisodeUiAction) -> Unit,
) {
    if (actions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        NextPodIconButton(NextPodIcons.Overflow, label, onClick = { expanded = true })
        NextPodMenu(expanded, onDismiss = { expanded = false }) {
            actions.forEach { action ->
                NextPodMenuItem(action.menuLabelFor(episode), action.icon, onClick = {
                    expanded = false
                    onAction(action)
                })
            }
        }
    }
}

@Composable
private fun EpisodeRowBody(
    episode: EpisodeUi,
    selected: Boolean,
    dates: DateContext,
    namePodcast: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val secondary = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    Column(modifier = modifier) {
        Text(
            text = episode.title,
            style = MaterialTheme.typography.titleMedium,
            // The title is cut off first, never the actions (UI.adoc §12.12).
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
            // Dimmed with a colour of its own instead of transparency, which would drop the title
            // below a contrast of 4.5:1 (§12.7).
            color = if (selected || episode.isDeEmphasised) secondary else colors.onSurface,
        )
        if (namePodcast) {
            Text(
                episode.feedTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val meta = episode.metaLine(dates.zone, dates.currentYear)
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = secondary)

        val status = episode.statusLine()
        when {
            episode.ledgerState == LedgerState.DOWNLOADING -> {
                DownloadBar(episode.progress?.percent, Modifier.padding(vertical = 4.dp))
                StateLine(NextPodIcons.Download, progressLine(episode.progress), episode.statusTint())
            }
            status != null -> episode.statusIcon()?.let { StateLine(it, status, episode.statusTint()) }
            // Only while the episode is undecided: the text is there to decide by.
            episode.descriptionSnippet.isNotEmpty() ->
                Text(
                    text = episode.descriptionSnippet,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = SNIPPET_LINES,
                    overflow = TextOverflow.Ellipsis,
                    color = secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
        }
    }
}
