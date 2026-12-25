// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.system

import android.content.Context
import android.view.accessibility.AccessibilityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import net.drehtuer.nextpod.feature.episodes.UNDO_WINDOW_MS

/** The message is read aloud first, and then the user still has to get to *Undo*. */
private const val WITH_SCREEN_READER_MS = 20_000L

/**
 * How long a swipe can be undone (`UI.adoc` §12.3): longer with a screen reader, and never shorter than the
 * "time to take action" in Android's accessibility settings.
 */
class UndoTime
@Inject
constructor(@ApplicationContext context: Context) {
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)

    fun millis(): Long {
        val usual = if (accessibility.isTouchExplorationEnabled) WITH_SCREEN_READER_MS else UNDO_WINDOW_MS
        val content = AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
        return accessibility.getRecommendedTimeoutMillis(usual.toInt(), content).toLong()
    }
}
