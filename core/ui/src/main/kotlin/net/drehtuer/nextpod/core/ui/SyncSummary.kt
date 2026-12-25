// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import java.time.Instant
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.SyncProblem

/**
 * When the last sync was, and what is still to send. "10 min ago" alone cannot tell "nothing to do" from
 * "three things stuck", which is what someone who looks at this wants to know (`UI.adoc` §7).
 *
 * One function for the start screen, the settings and the activity screen, so that they never say different things.
 */
data class SyncSummary(val title: String, val detail: String?)

fun syncSummary(lastSync: LastSync, outboxDepth: Int, now: Instant): SyncSummary {
    val ago = lastSync.succeededAt?.let { relativeTime(it, now) }
    val last = ago?.let { "Last synced $it" } ?: "Never synced"
    val problem =
        when (lastSync.problem) {
            SyncProblem.LOGIN_REJECTED -> "Nextcloud rejected the login"
            SyncProblem.FAILED -> "The last sync failed"
            null -> null
        }
    return when {
        problem != null && outboxDepth > 0 -> SyncSummary(problem, "${stillToSend(outboxDepth)} · $last")
        problem != null -> SyncSummary(problem, last)
        outboxDepth > 0 -> SyncSummary(stillToSend(outboxDepth), last)
        ago == null -> SyncSummary(last, null)
        else -> SyncSummary("Synced $ago", "Everything has been sent")
    }
}

fun stillToSend(count: Int) = if (count == 1) "1 decision still to send" else "$count decisions still to send"
