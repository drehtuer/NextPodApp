// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.ui.semantics.CustomAccessibilityAction
import net.drehtuer.nextpod.core.model.port.SwipeAction
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.core.model.port.SwipeMapping

/**
 * What a screen reader offers for a row in place of its gestures (`UI.adoc` §12.12).
 *
 * The two swipes come from [mapping], like the panel behind a swiped row, and take the same way, so they can be
 * undone too. *Undo* is on every row, because the button in the message is at the other end of the screen.
 */
internal fun spokenActions(
    episode: EpisodeUi,
    selecting: Boolean,
    mapping: SwipeMapping,
    canUndo: Boolean,
    onEvent: (EpisodeEvent) -> Unit,
): List<CustomAccessibilityAction> {
    val key = episode.episodeKey
    if (selecting) return listOf(spoken("Toggle selection") { onEvent(EpisodeListEvent.SelectionToggled(key)) })
    return buildList {
        if (canUndo) add(spoken("Undo") { onEvent(EpisodeListEvent.UndoRequested) })
        if (episode.hasEnclosure) {
            listOf(SwipeDirection.RIGHT, SwipeDirection.LEFT)
                .distinctBy(mapping::actionFor)
                .filter { mapping.actionFor(it) != SwipeAction.NONE }
                .forEach { direction ->
                    add(
                        spoken(mapping.actionFor(direction).label) {
                            onEvent(EpisodeListEvent.SwipeCommitted(key, direction))
                        },
                    )
                }
        }
        add(spoken("Select") { onEvent(EpisodeListEvent.SelectionStarted(key)) })
    }
}

/** One word for the panel behind the row and for the spoken action. */
internal val SwipeAction.label: String get() = if (this == SwipeAction.DOWNLOAD) "Download" else "Mark as played"

private fun spoken(label: String, act: () -> Unit) = CustomAccessibilityAction(label) {
    act()
    true
}
