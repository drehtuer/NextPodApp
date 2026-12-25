// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.inboxOf
import net.drehtuer.nextpod.feature.episodes.StartScreenHarness.Companion.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** The focus of a screen reader stays in the list (`UI.adoc` §12.12). */
@RunWith(RobolectricTestRunner::class)
class RowFocusTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen = StartScreenHarness().apply { inbox = inboxOf(*Array(30) { row("e$it") }) }

    private lateinit var root: View
    private val told = mutableListOf<Int>()

    private fun show(screenReader: Boolean) {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(screenReader)
        shadowOf(manager).setTouchExplorationEnabled(screenReader)
        if (screenReader) shadowOf(manager).setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
        compose.setContent {
            root = LocalView.current
            screen.Content()
        }
        compose.runOnIdle { listen() }
    }

    private fun ask(key: String, serial: Int = 1) {
        screen.inbox = screen.inbox.copy(rowFocus = RowFocus(key, serial))
        compose.waitForIdle()
    }

    /**
     * Notes every row that Android is told about as the screen reader's new focus. Compose's own focus says nothing
     * here, because TalkBack does not follow it. The state afterwards does not either: without a real window,
     * Robolectric loses it again, while on the Pixel 10a it stays.
     */
    private fun listen() {
        (root.parent as ViewGroup).accessibilityDelegate =
            object : View.AccessibilityDelegate() {
                override fun onRequestSendAccessibilityEvent(host: ViewGroup, child: View, event: AccessibilityEvent) =
                    true.also {
                        if (event.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED) told += focusedRow()
                    }
            }
    }

    private fun focusedRow(): Int = (root as RootForTest)
        .semanticsOwner
        .getAllSemanticsNodes(mergingEnabled = true)
        .single { root.accessibilityNodeProvider.createAccessibilityNodeInfo(it.id)?.isAccessibilityFocused == true }
        .id

    private fun assertSpokenFocus(title: String) {
        assertEquals(compose.onNodeWithText(title).assertIsDisplayed().fetchSemanticsNode().id, told.last())
    }

    @Test
    fun `with a screen reader the named row is focused`() {
        show(screenReader = true)
        ask("e1")
        assertSpokenFocus("Title of e1")

        ask("e0", serial = 2)
        assertSpokenFocus("Title of e0")
    }

    @Test
    fun `a row that is out of view is brought into view first`() {
        show(screenReader = true)
        ask("e25")

        assertSpokenFocus("Title of e25")
    }

    @Test
    fun `a row that is not listed yet is focused when it comes back`() {
        val all = screen.inbox
        screen.inbox = inboxOf(row("e1"))
        show(screenReader = true)
        ask("e0")

        screen.inbox = all.copy(rowFocus = screen.inbox.rowFocus)
        compose.waitForIdle()

        assertSpokenFocus("Title of e0")
    }

    @Test
    fun `without a screen reader nothing lights up`() {
        show(screenReader = false)
        ask("e1")

        assertEquals(emptyList<Int>(), told)
    }

    @Test
    fun `the row to go on with is the next one that stays, or the one above`() {
        val rows = listOf(row("a"), row("b"), row("c"), row("d"))

        assertEquals("b", rows.rowAfter(setOf("a")))
        assertEquals("d", rows.rowAfter(setOf("b", "c")))
        assertEquals("c", rows.rowAfter(setOf("d")))
        assertNull(rows.rowAfter(setOf("a", "b", "c", "d")))
        assertNull(rows.rowAfter(setOf("gone")))
    }
}
