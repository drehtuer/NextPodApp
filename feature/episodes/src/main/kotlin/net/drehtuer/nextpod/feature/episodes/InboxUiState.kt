// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import net.drehtuer.nextpod.core.model.port.SwipeMapping

/**
 * The inbox: the undecided episodes of all podcasts (`UI.adoc` §B2).
 *
 * @property undecidedCount for the tab. Always current, also while new episodes are not listed yet. `null`
 *   until it is known.
 * @property confirmation `null` unless the user is being asked about the ticked episodes. Nothing is
 *   written until they confirm.
 * @property canUndo a swiped decision is still held.
 * @property rowFocus where a screen reader goes on after the last decision.
 */
data class InboxUiState(
    val content: Content = Content.Loading,
    val undecidedCount: Int? = null,
    val selection: Selection? = null,
    val confirmation: InboxConfirmation? = null,
    val swipeMapping: SwipeMapping = SwipeMapping(),
    val canUndo: Boolean = false,
    val rowFocus: RowFocus? = null,
) {
    sealed interface Content {
        data object Loading : Content

        /** No undecided episode in any podcast. */
        data object AllDecided : Content

        data class Episodes(val items: List<EpisodeUi>, val sections: List<MonthSection>) : Content
    }
}

/** @property podcasts the titles of the podcasts in [preview], those with most episodes first. */
data class InboxConfirmation(val action: EpisodeUiAction, val preview: BulkPreview, val podcasts: List<String>)

/**
 * What the inbox can ask for beyond [EpisodeEvent].
 *
 * There is deliberately nothing here for all episodes at once: together with *Download* it would be the
 * download of everything that the project rules out (`decisions/0034`).
 */
sealed interface InboxEvent {
    /** The app came back to the front, which lists new episodes like opening it does. */
    data object Reopened : InboxEvent
}
