// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which episodes are ticked, and what the user is being asked about them (`UI.adoc` §5).
 *
 * Asking writes nothing. Only the confirmation does, and it names the number first (`decisions/0014`).
 */
internal class SelectionHolder {
    private val ticked = MutableStateFlow<Selection?>(null)
    private val asked = MutableStateFlow<EpisodeUiAction?>(null)

    /** `null` while the user is not selecting. */
    val selection: StateFlow<Selection?> = ticked.asStateFlow()

    /** What to do with the selection once the user confirms it. */
    val pendingAction: StateFlow<EpisodeUiAction?> = asked.asStateFlow()

    /** @param keys the first episode, or none if selecting was started from the menu. */
    fun start(keys: Set<String>, rowCount: Int) {
        ticked.value = Selection(keys, rowCount)
    }

    fun toggle(episodeKey: String, rowCount: Int) {
        val current = ticked.value ?: Selection(emptySet(), rowCount)
        val keys = if (episodeKey in current.keys) current.keys - episodeKey else current.keys + episodeKey
        // Without an episode, selecting ends: a bar that says "0 selected" is a dead end.
        ticked.value = if (keys.isEmpty()) null else current.copy(keys = keys)
    }

    fun ask(action: EpisodeUiAction) {
        asked.value = action
    }

    fun stopAsking() {
        asked.value = null
    }

    /** The question goes with the selection: a dialog about episodes that are not ticked must not stay. */
    fun clear() {
        ticked.value = null
        asked.value = null
    }
}
