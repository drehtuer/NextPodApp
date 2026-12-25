// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import net.drehtuer.nextpod.core.ui.Banner
import net.drehtuer.nextpod.core.ui.LocalSyncColors
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.StateLine
import net.drehtuer.nextpod.core.ui.Tone
import net.drehtuer.nextpod.core.ui.syncSummary

/**
 * Above both lists: what is wrong or left to set up, or else one line about the last sync (`UI.adoc` §4).
 *
 * It scrolls away with the list. It takes no room at the sides, which the gutter of the list provides.
 */
@Composable
internal fun StartNotices(state: StartUiState, now: Instant, onOpen: (StartTarget) -> Unit) {
    val quiet = state.setup == null && !state.isOffline && !state.loginRejected && state.paused == null
    if (quiet) {
        SyncLine(state, now)
        return
    }
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.isOffline) {
            Banner(
                tone = Tone.OFFLINE,
                icon = NextPodIcons.Offline,
                title = "No network connection",
                detail = state.unsent.takeIf { it > 0 }?.let { "${decisions(it)} will be sent to Nextcloud later." },
            )
        }
        if (state.loginRejected) {
            Banner(
                tone = Tone.ERROR,
                icon = NextPodIcons.SyncFailed,
                title = "Nextcloud rejected the login",
                detail =
                if (state.unsent > 0) {
                    "Connect again to send your ${decisions(state.unsent)}. Nothing is lost."
                } else {
                    "Connect again to go on syncing."
                },
            ) { PlainButton("Connect again", { onOpen(StartTarget.CONNECT) }, color = it) }
        }
        state.paused?.let { PausedNotice(it, state.waitingDownloads, onOpen) }
        state.setup?.let { SetupCard(it, onOpen) }
    }
}

private fun decisions(count: Int) = if (count == 1) "1 decision" else "$count decisions"

@Composable
private fun PausedNotice(cause: QueueStatus.PauseCause, waiting: Int, onOpen: (StartTarget) -> Unit) {
    val full = cause == QueueStatus.PauseCause.DISK_FULL
    val reason = if (full) "The download folder is full." else "The download folder is not available."
    val queue =
        when (waiting) {
            0 -> ""
            1 -> " 1 download is waiting."
            else -> " $waiting downloads are waiting."
        }
    Banner(Tone.ERROR, NextPodIcons.Warning, "Downloads paused", detail = reason + queue) {
        if (full) {
            // Only the user can make room. Where to try again is the activity screen.
            PlainButton("Show downloads", { onOpen(StartTarget.ACTIVITY) }, color = it)
        } else {
            PlainButton("Choose folder", { onOpen(StartTarget.DOWNLOAD_FOLDER) }, color = it)
        }
    }
}

@Composable
private fun SyncLine(state: StartUiState, now: Instant) {
    val colors = MaterialTheme.colorScheme
    val summary = syncSummary(state.lastSync, state.unsent, now).title
    val (icon, text, tint) =
        when {
            state.isRefreshing -> Triple(NextPodIcons.Syncing, "Syncing", colors.primary)
            state.lastSync.problem != null -> Triple(NextPodIcons.SyncFailed, summary, colors.error)
            state.unsent > 0 || state.lastSync.succeededAt == null ->
                Triple(NextPodIcons.Waiting, summary, colors.onSurfaceVariant)
            else -> Triple(NextPodIcons.HandledRemotely, summary, LocalSyncColors.current.ok)
        }
    StateLine(icon, text, tint, Modifier.padding(top = 12.dp))
}

/** What is left before the first download, with the step that was just done (`UI.adoc` §4). */
@Composable
private fun SetupCard(setup: SetupSteps, onOpen: (StartTarget) -> Unit) {
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(RowPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Finish setting up", style = MaterialTheme.typography.titleMedium)
        SetupStep(done = true, title = "Connect Nextcloud", detail = setup.instance)
        SetupStep(
            done = false,
            title = "Choose a download folder",
            detail = "Needed before anything can be downloaded.",
        ) {
            MainButton(
                "Choose folder",
                onClick = { onOpen(StartTarget.DOWNLOAD_FOLDER) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SetupStep(
            done = false,
            title = "Check file names (optional)",
            detail = setup.namingPreview,
            modifier = Modifier.clickable { onOpen(StartTarget.NAMING) },
            detailLines = 1,
        )
    }
}

@Composable
private fun SetupStep(
    done: Boolean,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    detailLines: Int = Int.MAX_VALUE,
    action: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), Alignment.Top) {
        if (done) {
            NextPodIcon(NextPodIcons.Downloaded, contentDescription = "Done", tint = LocalSyncColors.current.ok)
        } else {
            Box(
                Modifier
                    .padding(2.dp)
                    .size(20.dp)
                    .border(2.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                    .semantics { contentDescription = "To do" },
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = detailLines,
                overflow = TextOverflow.MiddleEllipsis,
            )
            action()
        }
    }
}
