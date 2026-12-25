// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.model

import java.time.Instant

/**
 * How the sync with Nextcloud is doing, as the user should see it.
 *
 * Not to be confused with [SyncState], whose time is **Nextcloud's** clock and only the position for the
 * next request. [succeededAt] is this phone's clock, so it can be compared with "now".
 *
 * @property succeededAt `null` when no sync has succeeded yet.
 * @property problem what went wrong since then, `null` when nothing did.
 */
data class LastSync(val succeededAt: Instant? = null, val problem: SyncProblem? = null)

enum class SyncProblem {
    /** Only connecting again helps, so it stays until a sync succeeds or the account changes. */
    LOGIN_REJECTED,

    /** Anything else. The next sync may work. */
    FAILED,
}
