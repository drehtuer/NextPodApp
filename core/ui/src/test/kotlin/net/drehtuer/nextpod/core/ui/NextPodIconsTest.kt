// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The allow-list in `UI.adoc` §18, checked rather than trusted.
 *
 * Every icon can be drawn, which a wrong name or a file with an unknown attribute would prevent.
 * And the three distinctions §18 says "make the UI lie if used interchangeably" are asserted to be
 * genuinely different glyphs.
 */
@RunWith(RobolectricTestRunner::class)
class NextPodIconsTest {
    @get:Rule
    val compose = createComposeRule()

    private val all =
        mapOf(
            "Back" to NextPodIcons.Back,
            "Settings" to NextPodIcons.Settings,
            "Activity" to NextPodIcons.Activity,
            "Overflow" to NextPodIcons.Overflow,
            "ChevronRight" to NextPodIcons.ChevronRight,
            "ChevronDown" to NextPodIcons.ChevronDown,
            "Download" to NextPodIcons.Download,
            "Played" to NextPodIcons.Played,
            "Check" to NextPodIcons.Check,
            "AllDone" to NextPodIcons.AllDone,
            "HandledRemotely" to NextPodIcons.HandledRemotely,
            "Close" to NextPodIcons.Close,
            "Unchecked" to NextPodIcons.Unchecked,
            "Checked" to NextPodIcons.Checked,
            "Warning" to NextPodIcons.Warning,
            "InputError" to NextPodIcons.InputError,
            "Syncing" to NextPodIcons.Syncing,
            "Waiting" to NextPodIcons.Waiting,
            "Offline" to NextPodIcons.Offline,
            "Empty" to NextPodIcons.Empty,
            "ErrorLog" to NextPodIcons.ErrorLog,
            "Copy" to NextPodIcons.Copy,
            "Share" to NextPodIcons.Share,
            "Clear" to NextPodIcons.Clear,
            "OpenInBrowser" to NextPodIcons.OpenInBrowser,
            "NoEnclosure" to NextPodIcons.NoEnclosure,
        )

    @Test
    fun `every icon in the allow-list can be drawn`() {
        compose.setContent {
            Column { all.forEach { (name, id) -> NextPodIcon(id, contentDescription = name) } }
        }

        all.keys.forEach { compose.onNodeWithContentDescription(it).assertExists() }
    }

    @Test
    fun `the allow-list has exactly the icons §18 names`() {
        // 26 rows in the table. A new affordance means adding a row there before adding a glyph.
        // Was 27 until `server` lost its only call site to the brand lockup (`UI.adoc` §C4.2).
        assertEquals(26, all.size)
    }

    /**
     * `UI.adoc` §18 names pairs that "make the UI lie if used interchangeably" — `HandledRemotely`
     * against `Check` (the user did not make that decision here, §12.6) and `Warning` against
     * `InputError` (a queue condition against input the user can fix). Distinctness across the
     * whole list covers both pairs and every pair nobody has named yet.
     *
     * One pair shares its glyph on purpose, as in the approved mock-ups: the activity screen is the
     * place of the downloads, so its button carries their icon.
     */
    @Test
    fun `every icon is distinct, except activity and download`() {
        assertEquals(NextPodIcons.Download, NextPodIcons.Activity)
        assertEquals("two names share one glyph", all.size - 1, all.values.toSet().size)
    }

    /**
     * The one way an icon reaches the screen, and its contract is the nullable description: `null`
     * beside its own label must not be announced, an icon-only control must be (`UI.adoc` §12.12).
     */
    @Test
    fun `an icon is announced exactly when it is given a description`() {
        compose.setContent {
            Row {
                NextPodIcon(NextPodIcons.Settings, contentDescription = "Settings")
                NextPodIcon(NextPodIcons.Back, contentDescription = null)
            }
        }

        compose.onNodeWithContentDescription("Settings").assertIsDisplayed()
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .assertCountEquals(1)
    }
}
