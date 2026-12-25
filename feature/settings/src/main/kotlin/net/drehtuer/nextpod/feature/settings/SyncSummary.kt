// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import java.time.Instant

/**
 * When the last sync was, and what is still to send. "10 min ago" alone cannot tell "nothing to do" from
 * "three things stuck", which is what someone who looks at this wants to know (`UI.adoc` §7).
 *
 * One function for the settings and the activity screen, so that the two never say different things.
 */
data class SyncSummary(val title: String, val detail: String?)

fun syncSummary(lastSyncAt: Instant?, outboxDepth: Int, now: Instant): SyncSummary {
    val ago = lastSyncAt?.let { relativeTime(it, now) }
    val last = ago?.let { "Last synced $it" } ?: "Never synced"
    return when {
        outboxDepth > 0 -> SyncSummary(stillToSend(outboxDepth), last)
        ago == null -> SyncSummary(last, null)
        else -> SyncSummary("Synced $ago", "Everything has been sent")
    }
}

private fun stillToSend(count: Int) = if (count == 1) "1 decision still to send" else "$count decisions still to send"
