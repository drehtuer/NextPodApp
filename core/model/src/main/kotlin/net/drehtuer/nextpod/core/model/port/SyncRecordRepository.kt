// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.model.port

import java.time.Instant
import kotlinx.coroutines.flow.Flow
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.SyncProblem

/**
 * Remembers how the last sync went. Kept with the settings, but a port of its own, because most readers of
 * the settings have nothing to do with it.
 */
interface SyncRecordRepository {
    fun observeLastSync(): Flow<LastSync>

    /** Clears any problem, whatever the clocks of the phone and Nextcloud say. */
    suspend fun recordSyncSucceeded(at: Instant)

    /**
     * [SyncProblem.FAILED] never replaces [SyncProblem.LOGIN_REJECTED]: a lost network after a rejected login
     * does not make the login valid again.
     */
    suspend fun recordSyncProblem(problem: SyncProblem)
}
