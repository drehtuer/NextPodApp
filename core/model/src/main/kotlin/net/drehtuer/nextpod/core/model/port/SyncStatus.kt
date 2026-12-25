// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.model.port

import kotlinx.coroutines.flow.Flow
import net.drehtuer.nextpod.core.model.LastSync

/** How the last sync went. A flow, so that an open screen follows a sync that finishes meanwhile. */
fun interface SyncStatus {
    fun observe(): Flow<LastSync>
}
