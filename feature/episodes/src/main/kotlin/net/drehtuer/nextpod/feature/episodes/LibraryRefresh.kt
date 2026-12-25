// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The refresh of the start screen: a sync, then every feed (`UI.adoc` §4).
 *
 * One object for both tabs, because pulling on either refreshes both, and both lists may only change when
 * it is done.
 */
class LibraryRefresh(private val scheduler: EpisodeScheduler) {
    private val active = MutableStateFlow(false)
    private val finished = MutableStateFlow(0)

    val running: StateFlow<Boolean> = active.asStateFlow()

    /** How many refreshes have finished. Its first value lets a list load itself the same way as later. */
    val completed: StateFlow<Int> = finished.asStateFlow()

    suspend fun run() {
        if (!active.compareAndSet(expect = false, update = true)) return
        try {
            // In this order, because the sync brings the subscriptions whose feeds are fetched then.
            scheduler.syncAndAwait()
            scheduler.requestFeedRefresh(null)
        } finally {
            active.value = false
        }
        finished.update { it + 1 }
    }
}
