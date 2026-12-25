// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.drehtuer.nextpod.feature.episodes.UNDO_WINDOW_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** *Undo* must always belong to the message that is shown, and to the decision that can still be undone. */
@OptIn(ExperimentalCoroutinesApi::class)
class MessagesTest {
    private val snackbar = SnackbarHostState()
    private val undone = mutableListOf<String>()

    private fun shown() = snackbar.currentSnackbarData?.visuals?.message

    @Test
    fun `a new message replaces the one before it instead of waiting for it`() = runTest {
        val messages = Messages(snackbar, backgroundScope)

        messages.offerUndo("first", UNDO_WINDOW_MS) { undone += "first" }
        runCurrent()
        messages.show("second")
        runCurrent()

        assertEquals("second", shown())
        assertNull(snackbar.currentSnackbarData?.visuals?.actionLabel)
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun `after several swipes, undo belongs to the last one`() = runTest {
        val messages = Messages(snackbar, backgroundScope)

        listOf("first", "second", "third").forEach { name ->
            messages.offerUndo(name, UNDO_WINDOW_MS) { undone += name }
            runCurrent()
        }
        snackbar.currentSnackbarData?.performAction()
        runCurrent()

        assertEquals(listOf("third"), undone)
        assertNull(shown())
    }

    @Test
    fun `undo is offered exactly as long as the decision is held`() = runTest {
        val messages = Messages(snackbar, backgroundScope)

        messages.offerUndo("swiped", UNDO_WINDOW_MS) { undone += "swiped" }
        advanceTimeBy(UNDO_WINDOW_MS - 1)
        runCurrent()
        assertEquals("swiped", shown())

        advanceTimeBy(1)
        runCurrent()
        assertNull(shown())
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun `the message goes when the decision was undone elsewhere`() = runTest {
        val messages = Messages(snackbar, backgroundScope)

        messages.offerUndo("swiped", UNDO_WINDOW_MS) { undone += "swiped" }
        runCurrent()
        messages.hide()
        runCurrent()

        assertNull(shown())
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun `dismissing the message does not undo`() = runTest {
        val messages = Messages(snackbar, backgroundScope)

        messages.offerUndo("swiped", UNDO_WINDOW_MS) { undone += "swiped" }
        runCurrent()
        snackbar.currentSnackbarData?.dismiss()
        runCurrent()

        assertNull(shown())
        assertEquals(emptyList<String>(), undone)
    }
}
