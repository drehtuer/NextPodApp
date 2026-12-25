// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import net.drehtuer.nextpod.core.model.port.SwipeMapping
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.listGutterPadding

/**
 * The headings by the row they stand above. Looked up by index instead of searched per row: with thousands
 * of episodes and one update per second during a download, a search in every row takes the whole main
 * thread (issue #91).
 */
@Composable
internal fun rememberMonthHeaders(sections: List<MonthSection>): Map<Int, MonthSection> =
    remember(sections) { sections.associateBy { it.firstIndex } }

/**
 * What is the same for all rows of a list.
 *
 * @property canUndo a swiped decision is still held.
 * @property focus the row it names is where a screen reader goes on, see [FollowRowFocus].
 * @property namePodcast for a list with several podcasts.
 */
internal data class RowsState(
    val selection: Selection?,
    val mapping: SwipeMapping,
    val canUndo: Boolean,
    val focus: RowFocus?,
    val namePodcast: Boolean = false,
)

/** The rows of the inbox and of a podcast, with their headings (`UI.adoc` §5). */
internal fun LazyListScope.episodeRows(
    items: List<EpisodeUi>,
    headers: Map<Int, MonthSection>,
    state: RowsState,
    dates: DateContext,
    onEvent: (EpisodeEvent) -> Unit,
) {
    val selecting = state.selection != null
    itemsIndexed(items, key = { _, episode -> episode.episodeKey }) { index, episode ->
        headers[index]?.let { MonthHeader(it, inset = selecting) }
        SwipeableEpisodeRow(
            episode = episode,
            mapping = state.mapping,
            // The selection owns the gestures while it is active.
            enabled = !selecting,
            onEvent = onEvent,
        ) {
            EpisodeRow(
                episode = episode,
                selected = state.selection?.keys?.contains(episode.episodeKey) == true,
                inSelectionMode = selecting,
                onEvent = onEvent,
                dates = dates,
                spokenActions = spokenActions(episode, selecting, state.mapping, state.canUndo, onEvent),
                namePodcast = state.namePodcast,
                goesOnHere = state.focus?.episodeKey == episode.episodeKey,
            )
        }
        if (!selecting) RowDivider()
    }
}

/**
 * The gutter of the list, less the room that the ground of a selected row takes at each side. So text
 * and artwork stay where they are when the selection starts.
 */
@Composable
internal fun selectionPadding(): PaddingValues {
    val gutter = listGutterPadding()
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = gutter.calculateStartPadding(direction) - SelectedRowInset,
        end = gutter.calculateEndPadding(direction) - SelectedRowInset,
    )
}

@Composable
private fun MonthHeader(section: MonthSection, inset: Boolean) {
    val label = section.label?.let { MONTH.format(YearMonth.of(it.year, it.month)) } ?: "Date unknown"
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            // Otherwise none at the sides, which the list's gutter provides (issue #92).
            .padding(
                start = if (inset) SelectedRowInset else 0.dp,
                top = 16.dp,
                bottom = 4.dp,
            ).semantics {
                heading()
                contentDescription = "Published $label"
            },
    )
}

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy")
