// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The shared components keep the promises of `UI.adoc` §17: size of the target, labels, large fonts. */
@RunWith(RobolectricTestRunner::class)
class ComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun render(fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                CloudsyncTheme(dark = false) { Column { content() } }
            }
        }
    }

    private fun SemanticsNodeInteraction.assertTargetHeight() {
        val touch = fetchSemanticsNode().touchBoundsInRoot
        val density = fetchSemanticsNode().layoutInfo.density
        assertTrue("only ${touch.height / density.density} dp", touch.height / density.density >= MINIMUM - ROUNDING)
    }

    @Test
    fun `every kind of button is at least 48 dp high`() {
        render {
            MainButton("Main", onClick = {})
            SideButton("Side", onClick = {})
            PlainButton("Plain", onClick = {})
            NextPodIconButton(NextPodIcons.Overflow, "More", onClick = {})
        }

        listOf("Main", "Side", "Plain").forEach {
            compose.onNode(hasText(it) and hasClickAction()).assertTargetHeight()
        }
        compose.onNodeWithContentDescription("More").assertTargetHeight()
    }

    @Test
    fun `a filter chip is low and can still be hit on 48 dp`() {
        render { FilterRow(listOf("A", "B"), selected = "A", label = { it }, onSelect = {}) }

        assertTrue(compose.onNodeWithText("A").getUnclippedBoundsInRoot().height.value < MINIMUM)
        compose.onNodeWithText("A").assertTouchHeightIsEqualTo(MINIMUM.dp).assertIsSelected()
    }

    @Test
    fun `the last chip can be reached with a large font`() {
        var chosen = ""
        val options = listOf("To decide", "Downloaded", "Played", "All")
        render(fontScale = 2f) { FilterRow(options, "To decide", label = { it }, onSelect = { chosen = it }) }

        compose.onNodeWithText("All").performScrollTo().performClick()

        assertEquals("All", chosen)
    }

    @Test
    fun `a banner says its text and offers its action`() {
        var clicks = 0
        render {
            Banner(Tone.ERROR, NextPodIcons.SyncFailed, "No answer", detail = "Shown is the last state") {
                PlainButton("Try again", onClick = { clicks++ }, color = it)
            }
        }

        compose.onNodeWithText("No answer").assertIsDisplayed()
        compose.onNodeWithText("Shown is the last state").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `the buttons of a dialog stay on the screen with a long text and a large font`() {
        var confirmed = false
        render(fontScale = 2f) {
            NextPodDialog(
                title = "Mark as played?",
                dismiss = DialogAction("Cancel") {},
                confirm = DialogAction("Mark") { confirmed = true },
            ) { DialogText("A long explanation. ".repeat(LONG)) }
        }

        compose.onNodeWithText("Mark").assertIsDisplayed().performClick()
        assertTrue(confirmed)
    }

    @Test
    fun `a menu item that cannot be used says why`() {
        render {
            NextPodMenu(expanded = true, onDismiss = {}) {
                NextPodMenuItem("Download all", NextPodIcons.Download, onClick = {}, unavailable = "no folder chosen")
            }
        }

        compose.onNodeWithText("no folder chosen", substring = true).assertIsDisplayed()
        compose.onNode(hasText("Download all") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun `placeholders are read once`() {
        render { PlaceholderRows("Loading episodes") }

        compose.onNodeWithContentDescription("Loading episodes").assertExists()
    }

    @Test
    fun `an empty state shows its explanation and its action`() {
        render {
            EmptyState(NextPodIcons.Empty, "Nothing here", detail = "Because") { Text("Do something") }
        }

        listOf("Nothing here", "Because", "Do something").forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `the bar of a download says how far it is, or that it resumes`() {
        render {
            DownloadBar(percent = 62)
            DownloadBar(percent = null)
        }

        compose.onNodeWithContentDescription("downloading, 62 percent").assertExists()
        compose.onNodeWithContentDescription("resuming").assertExists()
    }

    private companion object {
        const val MINIMUM = 48f
        const val ROUNDING = 0.6f
        const val LONG = 100
    }
}
