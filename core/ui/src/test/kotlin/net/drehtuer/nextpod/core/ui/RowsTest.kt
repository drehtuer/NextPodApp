// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a screen reader hears of the parts that say nothing in words (`UI.adoc` §12.12). */
@RunWith(RobolectricTestRunner::class)
class RowsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a number says what it counts`() {
        compose.setContent { CountPill(18, spoken = "18 undecided episodes") }

        compose.onNodeWithContentDescription("18 undecided episodes").assertExists()
    }

    @Test
    fun `placeholders are announced once, not once per row`() {
        compose.setContent { PlaceholderRows("Loading episodes") }

        compose.onAllNodesWithContentDescription("Loading episodes").assertCountEquals(1)
    }

    @Test
    fun `a download says its progress`() {
        compose.setContent { DownloadBar(percent = 62) }

        compose.onNodeWithContentDescription("downloading, 62 percent").assertExists()
    }

    @Test
    fun `a download without a known progress claims no number`() {
        compose.setContent { DownloadBar(percent = null) }

        compose.onNodeWithContentDescription("resuming").assertExists()
    }
}
