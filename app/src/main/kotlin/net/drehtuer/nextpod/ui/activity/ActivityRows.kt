// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.ui.DownloadBar
import net.drehtuer.nextpod.core.ui.LocalSyncColors
import net.drehtuer.nextpod.core.ui.NextPodArtwork
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.StateLine
import net.drehtuer.nextpod.core.ui.TextButtonInset
import net.drehtuer.nextpod.feature.episodes.EpisodeUi
import net.drehtuer.nextpod.feature.episodes.FailureRemedy
import net.drehtuer.nextpod.feature.episodes.label
import net.drehtuer.nextpod.feature.episodes.progressLine
import net.drehtuer.nextpod.feature.episodes.triedLine

// The kinds of row of S7. The screen says which groups exist and in what order; this file says what a
// row of each one looks like.

@Composable
internal fun DownloadingRow(episode: EpisodeUi, onEvent: (ActivityEvent) -> Unit) {
    ActivityRow(
        episode.artworkUrl,
        episode.title,
        open = { onEvent(ActivityEvent.RowClicked(episode.feedUrl, episode.episodeKey)) },
        end = { CancelButton(episode.episodeKey, onEvent) },
    ) {
        Detail(episode.feedTitle)
        // Without an update of this process it says "Resuming", never a stale 0 % (§7).
        DownloadBar(episode.progress?.percent, Modifier.padding(vertical = 4.dp))
        Detail(progressLine(episode.progress))
    }
}

@Composable
internal fun QueuedRow(queued: QueuedUi, onEvent: (ActivityEvent) -> Unit) {
    val episode = queued.episode
    ActivityRow(
        episode.artworkUrl,
        episode.title,
        open = { onEvent(ActivityEvent.RowClicked(episode.feedUrl, episode.episodeKey)) },
        end = { CancelButton(episode.episodeKey, onEvent) },
    ) {
        Detail(episode.feedTitle)
        StateLine(NextPodIcons.Waiting, queued.reason.label, LocalSyncColors.current.offline)
    }
}

@Composable
private fun CancelButton(episodeKey: String, onEvent: (ActivityEvent) -> Unit) {
    NextPodIconButton(NextPodIcons.Close, "Cancel download", { onEvent(ActivityEvent.CancelClicked(episodeKey)) })
}

@Composable
internal fun FailedRow(episode: EpisodeUi, onEvent: (ActivityEvent) -> Unit) {
    ActivityRow(
        episode.artworkUrl,
        episode.title,
        open = { onEvent(ActivityEvent.RowClicked(episode.feedUrl, episode.episodeKey)) },
    ) {
        Detail(episode.feedTitle)
        episode.lastError?.let { failure ->
            // Verbatim: the message is the one string the UI does not re-word.
            StateLine(
                NextPodIcons.InputError,
                "${failure.message} · ${triedLine(failure.attempts).replaceFirstChar { it.lowercase() }}",
                MaterialTheme.colorScheme.error,
            )
        }
        Buttons {
            // architecture §11: a failure the user must fix offers the fix, never a Retry that cannot work.
            when (episode.lastError?.remedy) {
                FailureRemedy.CHOOSE_FOLDER ->
                    PlainButton("Choose folder", { onEvent(ActivityEvent.PausedBannerActionClicked) })
                FailureRemedy.FREE_UP_SPACE ->
                    PlainButton("Free up space", { onEvent(ActivityEvent.PausedBannerActionClicked) })
                null -> PlainButton("Retry", { onEvent(ActivityEvent.RetryClicked(episode.episodeKey)) })
            }
            PlainButton("Mark as played", { onEvent(ActivityEvent.MarkAsPlayedClicked(episode.episodeKey)) })
            PlainButton("Details", { onEvent(ActivityEvent.DetailsClicked(episode.episodeKey)) })
        }
    }
}

/** What was written and under which name, never a look into the folder (CLAUDE.md §11). */
@Composable
internal fun DeliveredRow(delivered: DeliveredUi, onEvent: (ActivityEvent) -> Unit) {
    ActivityRow(
        delivered.artworkUrl,
        delivered.episodeTitle ?: delivered.fileName,
        open = { onEvent(ActivityEvent.RowClicked(delivered.feedUrl, delivered.episodeKey)) },
    ) {
        delivered.feedTitle?.let { Detail(it) }
        if (delivered.episodeTitle != null) Detail(delivered.fileName)
    }
}

/**
 * One decision in S7's *recent decisions* group (issue #90).
 *
 * The verb is past tense and names what the user did, not the ledger constant — "Played" rather than
 * `SKIPPED`, matching the vocabulary rule the rest of the UI follows (`UI.adoc` §1). The action
 * below it withdraws that decision, which is the reason the group exists: the undo window closes
 * after five seconds and until now there was no way to find the row again.
 */
@Composable
internal fun ActionRow(action: ActionUi, now: Instant, onEvent: (ActivityEvent) -> Unit) {
    ActivityRow(
        action.artworkUrl,
        action.episodeTitle,
        open = { onEvent(ActivityEvent.RowClicked(action.feedUrl, action.episodeKey)) },
    ) {
        Detail("${action.state.pastTense()} · ${relative(action.actionedAt, now)} · ${action.feedTitle}")
        if (action.canMarkAsUnplayed) {
            Buttons {
                PlainButton("Mark as unplayed", { onEvent(ActivityEvent.MarkAsUnplayedClicked(action.episodeKey)) })
            }
        }
    }
}

/**
 * What the user did, in their words.
 *
 * `HANDLED_REMOTELY` says *another app* because that decision was not made on this device — presenting
 * it as "you played this" would be the app asserting something it does not know (`UI.adoc` §12.6).
 */
internal fun LedgerState.pastTense(): String = when (this) {
    LedgerState.SKIPPED -> "Played"
    LedgerState.DOWNLOADED -> "Downloaded"
    LedgerState.UNPLAYED -> "Marked as unplayed"
    LedgerState.HANDLED_REMOTELY -> "Handled in another app"
    LedgerState.QUEUED, LedgerState.DOWNLOADING, LedgerState.ERROR -> name
}

@Composable
private fun ActivityRow(
    artworkUrl: String?,
    title: String,
    open: () -> Unit,
    end: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier =
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = RowPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
        verticalAlignment = Alignment.Top,
    ) {
        NextPodArtwork(url = artworkUrl, title = title, size = RowArtwork)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            content()
        }
        end()
    }
}

private val RowArtwork = 40.dp

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Wraps, so that three buttons fit a narrow phone and a large font. Their labels start below the text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(Modifier.offset(x = -TextButtonInset), content = content)
}
