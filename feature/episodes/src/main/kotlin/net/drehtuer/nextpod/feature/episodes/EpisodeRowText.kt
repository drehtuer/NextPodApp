// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.ui.LocalSyncColors
import net.drehtuer.nextpod.core.ui.NextPodIcons

internal const val MINUTES_PER_HOUR = 60

// How an episode reads as words and signs, split from what the row draws. The row, the episode screen
// and the activity screen share these, so that one episode never has two descriptions.

/**
 * A failure that needs the user replaces *Retry* with the action that can clear it (`UI.adoc` §12.11,
 * `architecture.adoc` §11). A Retry there is a button that cannot work.
 */
internal fun EpisodeUiAction.labelFor(episode: EpisodeUi): String? = when (this) {
    EpisodeUiAction.DOWNLOAD -> "Download"
    EpisodeUiAction.DOWNLOAD_AGAIN -> "Download again"
    EpisodeUiAction.MARK_AS_PLAYED -> "Mark as played"
    EpisodeUiAction.MARK_AS_UNPLAYED -> "Mark as unplayed"
    EpisodeUiAction.CANCEL -> "Cancel"
    EpisodeUiAction.RETRY ->
        when (episode.lastError?.remedy) {
            FailureRemedy.CHOOSE_FOLDER -> "Choose folder"
            FailureRemedy.FREE_UP_SPACE -> "Free up space"
            null -> "Retry"
        }
    // Only in menus, never a button.
    EpisodeUiAction.OPEN_IN_BROWSER, EpisodeUiAction.COPY_LINK -> null
}

/**
 * The label in a menu. Unlike [labelFor] it is never `null`, because a menu that drops an item
 * silently is how *Copy episode link* once stayed out of reach.
 */
internal fun EpisodeUiAction.menuLabelFor(episode: EpisodeUi): String = when (this) {
    EpisodeUiAction.OPEN_IN_BROWSER -> "Open in browser"
    EpisodeUiAction.COPY_LINK -> "Copy episode link"
    else -> labelFor(episode) ?: name
}

internal val EpisodeUiAction.icon: Int
    get() =
        when (this) {
            EpisodeUiAction.DOWNLOAD -> NextPodIcons.Download
            EpisodeUiAction.DOWNLOAD_AGAIN -> NextPodIcons.DownloadAgain
            // Back to where undecided episodes are.
            EpisodeUiAction.MARK_AS_UNPLAYED -> NextPodIcons.Empty
            EpisodeUiAction.MARK_AS_PLAYED -> NextPodIcons.Played
            EpisodeUiAction.RETRY -> NextPodIcons.Retry
            EpisodeUiAction.CANCEL -> NextPodIcons.Close
            EpisodeUiAction.OPEN_IN_BROWSER -> NextPodIcons.OpenInBrowser
            EpisodeUiAction.COPY_LINK -> NextPodIcons.Copy
        }

/** @param currentYear left out of dates of that year. `null` always names the year. */
internal fun EpisodeUi.metaLine(zone: ZoneId, currentYear: Int? = null): String =
    listOfNotNull(publishedAt?.dayAndMonth(zone, currentYear), duration?.formatDuration(), sizeBytes?.formatSize())
        .joinToString(" · ")

/** `null` for an episode that is still to be decided, and for one that shows its progress instead. */
internal fun EpisodeUi.statusLine(): String? = when (ledgerState) {
    // UNPLAYED withdraws a decision, so the row reads exactly like an undecided one
    // (`decisions/0024`).
    null, LedgerState.UNPLAYED -> if (hasEnclosure) null else "No audio in this episode"
    LedgerState.QUEUED -> waitReason.label
    LedgerState.DOWNLOADING -> null
    LedgerState.DOWNLOADED -> "Downloaded"
    LedgerState.SKIPPED -> "Played"
    // Not "Played": the decision was not made on this phone.
    LedgerState.HANDLED_REMOTELY -> "Handled in another app"
    // The message is passed through as it is. It is the one text the UI does not reword.
    LedgerState.ERROR ->
        lastError?.let { "Failed: ${it.message} (${triedLine(it.attempts).lowercase()})" } ?: "Failed"
}

/** The icon beside [statusLine]. There is one exactly when there is a line. */
internal fun EpisodeUi.statusIcon(): Int? = when (ledgerState) {
    null, LedgerState.UNPLAYED -> if (hasEnclosure) null else NextPodIcons.NoEnclosure
    LedgerState.DOWNLOADING -> null
    LedgerState.QUEUED -> NextPodIcons.Waiting
    LedgerState.DOWNLOADED -> NextPodIcons.Downloaded
    LedgerState.SKIPPED -> NextPodIcons.Played
    LedgerState.HANDLED_REMOTELY -> NextPodIcons.HandledRemotely
    LedgerState.ERROR -> NextPodIcons.InputError
}

/** Colour of the icon only. The word carries the meaning (`UI.adoc` §12.7). */
@Composable
internal fun EpisodeUi.statusTint(): Color = when (ledgerState) {
    LedgerState.DOWNLOADING -> MaterialTheme.colorScheme.primary
    LedgerState.QUEUED -> LocalSyncColors.current.offline
    LedgerState.DOWNLOADED -> LocalSyncColors.current.ok
    LedgerState.ERROR -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Shared with the activity screen, so that one waiting download has one wording. */
val WaitReason.label: String
    get() =
        when (this) {
            WaitReason.WIFI -> "Waiting for Wi-Fi"
            WaitReason.NETWORK -> "Waiting for a network"
            WaitReason.FOLDER -> "Waiting for a download folder"
            WaitReason.START -> "Waiting to start"
        }

fun triedLine(attempts: Int): String = if (attempts == 1) "Tried once" else "Tried $attempts times"

/**
 * How far a running download is. A percentage comes only from an update that this process has seen, so
 * without one it says that it resumes (`UI.adoc` §B7).
 */
fun progressLine(progress: DownloadProgress?): String {
    if (progress == null) return "Resuming"
    val done = progress.bytesDownloaded.formatSize()
    val percent = progress.percent ?: return done
    return "$percent % · ${done.removeSuffix(" MB")} of ${progress.totalBytes?.formatSize()}"
}

/** "22 Dec", or "22 Dec 2025" outside [currentYear]. */
internal fun Instant.dayAndMonth(zone: ZoneId, currentYear: Int?): String {
    val date = atZone(zone)
    val pattern = if (date.year == currentYear) "d MMM" else "d MMM yyyy"
    return DateTimeFormatter.ofPattern(pattern).format(date)
}

/** Never made up: without a duration the line simply has no such part (`UI.adoc` §5). */
private fun Duration.formatDuration(): String {
    val minutes = toMinutes()
    return if (minutes >= MINUTES_PER_HOUR) {
        "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    } else {
        "$minutes min"
    }
}
