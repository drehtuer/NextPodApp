// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import net.drehtuer.nextpod.core.model.port.SwipeAction
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.core.model.port.SwipeMapping
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.row
import org.junit.Assert.assertEquals
import org.junit.Test

/** Everything a gesture does on a row must be reachable without it (`UI.adoc` §12.12). */
class SpokenActionsTest {
    private val events = mutableListOf<EpisodeEvent>()
    private val usual = SwipeMapping(right = SwipeAction.DOWNLOAD, left = SwipeAction.MARK_AS_PLAYED)

    private fun actions(
        episode: EpisodeUi = row("a"),
        selecting: Boolean = false,
        mapping: SwipeMapping = usual,
        canUndo: Boolean = false,
    ) = spokenActions(episode, selecting, mapping, canUndo) { events += it }

    private fun labels(vararg expected: String, of: List<androidx.compose.ui.semantics.CustomAccessibilityAction>) =
        assertEquals(expected.toList(), of.map { it.label })

    @Test
    fun `a row offers both swipes and selecting, and they do what they say`() {
        val actions = actions()

        labels("Download", "Mark as played", "Select", of = actions)
        actions.forEach { it.action() }
        assertEquals(
            listOf(
                EpisodeListEvent.SwipeCommitted("a", SwipeDirection.RIGHT),
                EpisodeListEvent.SwipeCommitted("a", SwipeDirection.LEFT),
                EpisodeListEvent.SelectionStarted("a"),
            ),
            events,
        )
    }

    @Test
    fun `the words follow the setting for the swipes`() {
        val swapped = SwipeMapping(right = SwipeAction.MARK_AS_PLAYED, left = SwipeAction.NONE)
        val actions = actions(mapping = swapped)

        labels("Mark as played", "Select", of = actions)
        actions.first().action()
        assertEquals(listOf<EpisodeEvent>(EpisodeListEvent.SwipeCommitted("a", SwipeDirection.RIGHT)), events)
    }

    @Test
    fun `two swipes that do the same are offered once`() {
        labels("Download", "Select", of = actions(mapping = SwipeMapping(SwipeAction.DOWNLOAD, SwipeAction.DOWNLOAD)))
    }

    @Test
    fun `undo comes first while a decision can be undone`() {
        val actions = actions(canUndo = true)

        labels("Undo", "Download", "Mark as played", "Select", of = actions)
        actions.first().action()
        assertEquals(listOf<EpisodeEvent>(EpisodeListEvent.UndoRequested), events)
    }

    @Test
    fun `an episode without audio cannot be swiped, so it offers no swipe`() {
        labels("Select", of = actions(row("a").copy(hasEnclosure = false)))
    }

    @Test
    fun `while selecting a row can only be ticked`() {
        val actions = actions(selecting = true, canUndo = true)

        labels("Toggle selection", of = actions)
        actions.single().action()
        assertEquals(listOf<EpisodeEvent>(EpisodeListEvent.SelectionToggled("a")), events)
    }
}
