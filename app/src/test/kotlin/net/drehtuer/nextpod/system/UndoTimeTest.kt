// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.system

import android.view.accessibility.AccessibilityManager
import net.drehtuer.nextpod.feature.episodes.UNDO_WINDOW_MS
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** `UI.adoc` §12.3: five seconds, unless someone needs longer. */
@RunWith(RobolectricTestRunner::class)
class UndoTimeTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = shadowOf(app.getSystemService(AccessibilityManager::class.java))
    private val undoTime = UndoTime(app)

    @Test
    fun `usually it is five seconds`() {
        assertEquals(UNDO_WINDOW_MS, undoTime.millis())
    }

    @Test
    fun `it is longer as soon as a screen reader is switched on`() {
        manager.setTouchExplorationEnabled(true)

        assertEquals(20_000L, undoTime.millis())
    }
}
