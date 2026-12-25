// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import java.time.Duration
import java.time.Instant

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 60 * 24

/** Coarse on purpose: nobody needs to know that a sync was 7 minutes and 12 seconds ago. */
fun relativeTime(then: Instant, now: Instant): String {
    val minutes = Duration.between(then, now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < MINUTES_PER_HOUR -> "$minutes min ago"
        minutes < MINUTES_PER_DAY -> "${minutes / MINUTES_PER_HOUR} h ago"
        else -> "${minutes / MINUTES_PER_DAY} d ago"
    }
}
