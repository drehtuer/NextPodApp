// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import java.time.Duration
import java.time.Instant
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.SyncProblem
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the start screen, the settings and the activity screen say about the last sync (`UI.adoc` §7). */
class SyncSummaryTest {
    private val now = Instant.parse("2026-12-25T12:00:00Z")
    private val tenMinutesAgo = now.minus(Duration.ofMinutes(10))

    private fun assertSummary(title: String, detail: String?, lastSync: LastSync, toSend: Int = 0) =
        assertEquals(SyncSummary(title, detail), syncSummary(lastSync, toSend, now))

    @Test
    fun `without a problem it says when the last sync was and that nothing is left`() {
        assertSummary("Synced 10 min ago", "Everything has been sent", LastSync(tenMinutesAgo))
    }

    @Test
    fun `before the first sync it claims nothing about what was sent`() {
        assertSummary("Never synced", null, LastSync())
    }

    @Test
    fun `decisions that are still to send come first`() {
        assertSummary("1 decision still to send", "Last synced 10 min ago", LastSync(tenMinutesAgo), toSend = 1)
        assertSummary("3 decisions still to send", "Never synced", LastSync(), toSend = 3)
    }

    @Test
    fun `a problem comes before everything else, and a rejected login is named`() {
        assertSummary("The last sync failed", "Never synced", LastSync(problem = SyncProblem.FAILED))
        assertSummary(
            "Nextcloud rejected the login",
            "2 decisions still to send · Last synced 10 min ago",
            LastSync(tenMinutesAgo, SyncProblem.LOGIN_REJECTED),
            toSend = 2,
        )
    }

    @Test
    fun `times are coarse and change their unit at the hour and the day`() {
        val expected =
            mapOf(
                Duration.ofSeconds(59) to "just now",
                Duration.ofMinutes(1) to "1 min ago",
                Duration.ofMinutes(59) to "59 min ago",
                Duration.ofMinutes(60) to "1 h ago",
                Duration.ofMinutes(24 * 60 - 1) to "23 h ago",
                Duration.ofDays(1) to "1 d ago",
                Duration.ofDays(40) to "40 d ago",
            )

        expected.forEach { (age, text) -> assertEquals(text, relativeTime(now.minus(age), now)) }
    }

    @Test
    fun `a clock that was set back does not show a negative time`() {
        assertEquals("just now", relativeTime(now.plus(Duration.ofHours(3)), now))
    }
}
