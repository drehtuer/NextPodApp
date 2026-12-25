// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The brand mark's rules from `UI.adoc` Part C, checked rather than trusted.
 *
 * The ones worth asserting are those a reasonable change breaks silently: the mark must not be
 * announced twice when a wordmark is beside it, and the 16 dp floor must be a failure rather than an
 * unreadable smudge nobody notices in review.
 */
@RunWith(RobolectricTestRunner::class)
class NextPodLogoTest {
    @get:Rule
    val compose = createComposeRule()

    private fun render(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                Surface { Box { content() } }
            }
        }
    }

    @Test
    fun `the lockup announces the product name once, not once per part`() {
        // §6 asks for a "NextPod" description on the empty-state lockup because it expected a
        // text-free image. Built from live type it is not text-free — the wordmark is the
        // announcement, and a description on top of it is the "NextPod NextPod" §6 was avoiding.
        render { NextPodLockup(orientation = LockupOrientation.STACKED) }

        compose.onNodeWithText("NextPod").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("NextPod").assertCountEquals(0)
    }

    @Test
    fun `the mark beside its own wordmark is not announced at all`() {
        // §6: `null` in S1's app bar, where the title says it. The lockup is the only text-free
        // instance and therefore the only one that describes itself.
        render { NextPodMark(contentDescription = null) }

        compose.onAllNodesWithContentDescription("NextPod").assertCountEquals(0)
    }

    @Test
    fun `the standalone mark can still describe itself when nothing else does`() {
        render { NextPodMark(contentDescription = "NextPod") }

        compose.onNodeWithContentDescription("NextPod").assertIsDisplayed()
    }

    @Test
    fun `below the 16dp floor the mark refuses rather than smudging`() {
        // §1: below 16 dp the figure runs together — "use nothing rather than a smaller mark". A
        // silent render at 12 dp is a logo nobody can read and everybody ships.
        assertThrows(IllegalArgumentException::class.java) { requireLegibleMarkSize(12.dp) }
    }

    @Test
    fun `every size the design actually uses is above the floor`() {
        listOf(MarkSizeAppBar, MarkSizeLockupHorizontal, MarkSizeLockupStacked)
            .forEach { requireLegibleMarkSize(it) }
    }

    @Test
    fun `the mark renders on a dark scheme as well as a light one`() {
        render(dark = true) { NextPodMark(contentDescription = "NextPod") }

        compose.onNodeWithContentDescription("NextPod").assertIsDisplayed()
    }
}
