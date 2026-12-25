// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import net.drehtuer.nextpod.feature.episodes.UNDO_WINDOW_MS

/**
 * The messages at the bottom of the screen. A new one replaces the one before it.
 *
 * Material queues them instead. After three quick swipes, *Undo* would then belong to an episode that was
 * decided ten seconds ago. It also makes the caller wait, which held up opening an episode while a message
 * was shown.
 */
internal class Messages(private val snackbar: SnackbarHostState, private val scope: CoroutineScope) {
    private var current: Job? = null

    fun show(text: String) = replace { snackbar.showSnackbar(text) }

    /** Stays exactly as long as the decision can be undone. */
    fun offerUndo(text: String, onUndo: () -> Unit) = replace {
        val answer =
            withTimeoutOrNull(UNDO_WINDOW_MS) {
                snackbar.showSnackbar(text, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
            }
        if (answer == SnackbarResult.ActionPerformed) onUndo()
    }

    private fun replace(show: suspend () -> Unit) {
        current?.cancel()
        current = scope.launch { show() }
    }
}
