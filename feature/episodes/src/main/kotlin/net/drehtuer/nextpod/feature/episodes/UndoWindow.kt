// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * How long a decision made by a swipe is held before it is written (`UI.adoc` §12.3). The message with
 * *Undo* stays exactly as long. With a screen reader it is longer; the app says how long.
 */
const val UNDO_WINDOW_MS = 5_000L

/**
 * Holds one decision for a moment, usually [UNDO_WINDOW_MS], before [write] makes it durable (`UI.adoc` §12.3).
 *
 * The wait is the whole design. *Mark as played* becomes a `PLAY` action in a log that other apps act on
 * and that cannot be taken back, so the only state that can reliably be undone is one that was never
 * written. If Android ends the app within the window, the decision is lost and the episode is simply
 * undecided; the design accepts that.
 *
 * Only one decision is held at a time: the next one writes the one before it. Two would need two
 * messages, and an answer to "which one does *Undo* mean".
 *
 * @param scope ends with the screen.
 * @param commitScope outlives the screen. When a view model is cleared, its own scope is cancelled already,
 *   and a write launched there would never happen.
 */
internal class UndoWindow(
    private val scope: CoroutineScope,
    private val commitScope: CoroutineScope,
    private val write: suspend (PendingUndo) -> Unit,
) {
    private val held = MutableStateFlow<PendingUndo?>(null)
    val pending: StateFlow<PendingUndo?> = held.asStateFlow()
    private var timer: Job? = null

    /** Holds [decision] and then writes the one before it, so that two quick swipes cannot lose each other. */
    suspend fun hold(decision: PendingUndo, windowMs: Long = UNDO_WINDOW_MS) {
        timer?.cancel()
        val previous = held.getAndUpdate { decision }
        timer =
            scope.launch {
                delay(windowMs)
                commit()
            }
        previous?.let { finish(it) }
    }

    /** Drops the held decision and returns it. `null` if it has been written already. */
    fun undo(): PendingUndo? {
        timer?.cancel()
        return held.getAndUpdate { null }
    }

    private suspend fun commit() {
        held.getAndUpdate { null }?.let { finish(it) }
    }

    /**
     * Not cancellable, because a decision that is no longer held exists nowhere else: a screen that closes
     * now, or the next swipe, would otherwise stop it on its way to the database.
     */
    private suspend fun finish(decision: PendingUndo) = withContext(NonCancellable) { write(decision) }

    /**
     * Leaving the screen writes the decision. Dropping one that the user made and saw take effect would be
     * worse than keeping one they might have wanted back, because they can still change it.
     */
    fun commitOnLeaving() {
        val decision = held.getAndUpdate { null } ?: return
        commitScope.launch { write(decision) }
    }
}
