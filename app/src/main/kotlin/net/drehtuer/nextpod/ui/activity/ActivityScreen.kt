// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.Instant
import net.drehtuer.nextpod.core.ui.EmptyState
import net.drehtuer.nextpod.core.ui.GroupHeading
import net.drehtuer.nextpod.core.ui.LocalSyncColors
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.feature.episodes.PausedBanner
import net.drehtuer.nextpod.feature.episodes.QueueStatus
import net.drehtuer.nextpod.feature.settings.SyncSummary
import net.drehtuer.nextpod.feature.settings.syncSummary

/**
 * S7 — activity (`UI.adoc` §10). *What is the app doing, and what is stuck?*
 *
 * Explicitly **not** a file manager: the *recently downloaded* group shows what was written and
 * offers no delete, no open-file and no existence check (README, CLAUDE.md §11).
 */
@Composable
fun ActivityScreen(
    state: ActivityUiState,
    onEvent: (ActivityEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NextPodTopBar(title = "Activity", onBack = onBack) {
                NextPodIconButton(NextPodIcons.ErrorLog, "Error log", { onEvent(ActivityEvent.ErrorLogClicked) })
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = MaxContentWidth)) {
                (state.queueStatus as? QueueStatus.Paused)?.let {
                    PausedBanner(it, onFix = { onEvent(ActivityEvent.PausedBannerActionClicked) })
                }
                SyncCard(state.sync, now, onEvent)
                if (state.isIdle) NothingHappening() else Groups(state, now, onEvent)
            }
        }
    }
}

@Composable
private fun SyncCard(sync: SyncUi, now: Instant, onEvent: (ActivityEvent) -> Unit) {
    val (title, detail) = sync.summary(now)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RowPadding, vertical = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(start = RowPadding, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SyncIcon(sync)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // Disabled with the reason beside it, rather than a button that times out (UI.adoc §12.10).
            PlainButton("Sync now", { onEvent(ActivityEvent.SyncNowClicked) }, enabled = sync.canSyncNow)
        }
    }
}

@Composable
private fun SyncIcon(sync: SyncUi) {
    val colors = LocalSyncColors.current
    val allSent = sync.lastSync.succeededAt != null && sync.outboxDepth == 0
    when {
        sync.blockedReason != null -> NextPodIcon(NextPodIcons.Offline, null, tint = colors.offline)
        sync.lastSync.problem != null ->
            NextPodIcon(NextPodIcons.SyncFailed, null, tint = MaterialTheme.colorScheme.error)
        allSent -> NextPodIcon(NextPodIcons.HandledRemotely, null, tint = colors.ok)
        else -> NextPodIcon(NextPodIcons.Waiting, null, tint = colors.offline)
    }
}

/** The settings say the same. Here the reason comes first when a sync is not possible at all. */
internal fun SyncUi.summary(now: Instant): SyncSummary {
    val summary = syncSummary(lastSync, outboxDepth, now)
    val blocked =
        when (blockedReason) {
            BlockedReason.OFFLINE -> "No network connection"
            BlockedReason.NOT_CONFIGURED -> "No Nextcloud connected"
            null -> return summary
        }
    // "Everything has been sent" would be odd below "No network connection".
    val rest = if (outboxDepth > 0) "${summary.title} · ${summary.detail}" else summary.title
    return SyncSummary(blocked, rest)
}

@Composable
private fun NothingHappening() {
    EmptyState(
        NextPodIcons.Download,
        "Nothing is downloading",
        detail = "Episodes you choose to download show up here.",
    )
}

@Composable
private fun Groups(state: ActivityUiState, now: Instant, onEvent: (ActivityEvent) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        group("Downloading", state.downloading, { it.episodeKey }) { DownloadingRow(it, onEvent) }
        group("Waiting", state.queued, { it.episode.episodeKey }) { QueuedRow(it, onEvent) }
        group("Failed", state.failed, { it.episodeKey }) { FailedRow(it, onEvent) }
        group("Recently downloaded", state.recent, { it.episodeKey }, after = {
            // "Clear" empties the LIST, not the folder and not the ledger. NextPod never deletes a
            // downloaded file (CLAUDE.md §1), and the ledger row is what stops the episode being
            // fetched again (§11) — so the label says "list".
            PlainButton(
                "Clear list",
                { onEvent(ActivityEvent.ClearDeliveredClicked) },
                Modifier.padding(start = 4.dp),
            )
        }) { DeliveredRow(it, onEvent) }
        // Last, because it is the group you go looking for rather than the one you are watching
        // (issue #90). Every other group is about work in progress; this one is about a decision
        // already taken and possibly regretted.
        group("Recent decisions", state.history, { it.episodeKey }) { ActionRow(it, now, onEvent) }
    }
}

/** A group with no rows renders nothing at all — an empty heading is worse than no heading. */
private fun <T> LazyListScope.group(
    title: String,
    rows: List<T>,
    key: (T) -> Any,
    after: @Composable () -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "header-$title") { GroupHeading(title) }
    items(rows, key = { "$title-${key(it)}" }) { row(it) }
    item(key = "end-$title") {
        after()
        RowDivider(Modifier.padding(horizontal = RowPadding))
    }
}

/** Coarse on purpose, and the same wording S1 and S4 use. */
internal fun relative(then: Instant, now: Instant): String {
    val minutes = Duration.between(then, now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < MINUTES_PER_HOUR -> "$minutes min ago"
        minutes < MINUTES_PER_DAY -> "${minutes / MINUTES_PER_HOUR} h ago"
        else -> "${minutes / MINUTES_PER_DAY} d ago"
    }
}

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 60 * 24
