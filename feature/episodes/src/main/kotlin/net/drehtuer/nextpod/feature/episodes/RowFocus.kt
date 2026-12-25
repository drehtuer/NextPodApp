// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * The row a screen reader goes on with after a decision (`UI.adoc` §12.12).
 *
 * The decided row is gone, and TalkBack then starts again at the top of the screen, so the user would have to
 * find their place in the list after every single episode.
 *
 * @property serial tells two requests for the same row apart.
 */
data class RowFocus(val episodeKey: String, val serial: Int)

internal class RowFocusHolder {
    private val asked = MutableStateFlow<RowFocus?>(null)
    val current: StateFlow<RowFocus?> = asked.asStateFlow()

    /** @param episodeKey `null` when no row is left. */
    fun moveTo(episodeKey: String?) {
        if (episodeKey != null) asked.update { RowFocus(episodeKey, (it?.serial ?: 0) + 1) }
    }
}

/** The row below the first one that is [leaving], or the one above if there is none. */
internal fun List<EpisodeUi>.rowAfter(leaving: Collection<String>): String? {
    val first = indexOfFirst { it.episodeKey in leaving }
    if (first < 0) return null
    val next = drop(first).firstOrNull { it.episodeKey !in leaving } ?: getOrNull(first - 1)
    return next?.episodeKey
}

/**
 * Moves the focus of the screen reader to the row that [request] names, once, and only while one is on.
 * The row itself has to be marked with [rowFocus].
 *
 * @param itemsBefore how many items the list has above its first row.
 */
@Composable
internal fun FollowRowFocus(
    request: RowFocus?,
    items: List<EpisodeUi>,
    listState: LazyListState,
    itemsBefore: Int = 0,
) {
    // Saved, or coming back from an episode would move the focus again.
    var followed by rememberSaveable { mutableIntStateOf(0) }
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val window = LocalWindowInfo.current
    val root = LocalView.current
    LaunchedEffect(request, items) {
        if (request == null || request.serial == followed) return@LaunchedEffect
        val index = items.indexOfFirst { it.episodeKey == request.episodeKey }
        // After Undo the row comes back with the next items.
        if (index < 0) return@LaunchedEffect
        if (accessibility.isTouchExplorationEnabled) {
            // The menu or the dialog that the decision was made in is a window of its own.
            snapshotFlow { window.isWindowFocused }.first { it }
            val place = index + itemsBefore
            if (listState.layoutInfo.visibleItemsInfo.none { it.index == place }) listState.scrollToItem(place)
            // A row that has only just appeared is not known to Android in the next frame yet.
            var frames = 0
            do withFrameNanos { } while (!focusMarkedRow(root) && ++frames < MAX_FRAMES)
        }
        followed = request.serial
    }
}

/**
 * Compose can only move the input focus, and TalkBack does not follow that one after a menu has closed: it
 * starts at the top all the same. So this asks Android for the screen reader's own focus. Android knows the row
 * by its semantics id, and [RootForTest] is the only public way to that id, in spite of its name.
 *
 * @return whether the focus has moved.
 */
private fun focusMarkedRow(root: View): Boolean {
    val rows = (root as? RootForTest)?.semanticsOwner?.getAllSemanticsNodes(mergingEnabled = true)
    val row = rows?.firstOrNull { ScreenReaderGoesOnHere in it.config } ?: return false
    val nodes = root.accessibilityNodeProvider ?: return false
    return nodes.performAction(row.id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
}

private const val MAX_FRAMES = 30

private val ScreenReaderGoesOnHere = SemanticsPropertyKey<Unit>("ScreenReaderGoesOnHere")

/** Marks the row that [FollowRowFocus] is to go to. */
internal fun Modifier.rowFocus(goesOnHere: Boolean): Modifier =
    if (goesOnHere) semantics { this[ScreenReaderGoesOnHere] = Unit } else this
