// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.port.EpisodeRepository

/**
 * Carries out what the user chose for one or more episodes, the same way in the inbox and in a podcast.
 */
internal class EpisodeActions(
    private val episodeRepository: EpisodeRepository,
    private val triageWriter: TriageWriter,
    private val scheduler: EpisodeScheduler,
    private val emit: (EpisodeEffect) -> Unit,
) {
    /** @param notify off for a swipe, whose message with *Undo* has said it already. */
    suspend fun perform(episodeKeys: List<String>, action: EpisodeUiAction, notify: Boolean = true) {
        val episodes = episodeKeys.mapNotNull { episodeRepository.get(it) }
        if (episodes.isEmpty()) return

        // Split along the line that matters: the first group *writes a decision* and therefore has
        // durability rules, the second only moves the user around. detekt asked for the split when
        // `MARK_AS_UNPLAYED` arrived, and it is a real seam rather than a threshold to suppress.
        when (action) {
            EpisodeUiAction.MARK_AS_PLAYED,
            EpisodeUiAction.MARK_AS_UNPLAYED,
            EpisodeUiAction.DOWNLOAD,
            EpisodeUiAction.DOWNLOAD_AGAIN,
            EpisodeUiAction.RETRY,
            -> decide(episodes, action, notify)

            EpisodeUiAction.CANCEL,
            EpisodeUiAction.OPEN_IN_BROWSER,
            EpisodeUiAction.COPY_LINK,
            -> navigate(episodes, action)
        }
    }

    /** The half that writes a ledger row, and therefore the half with rules about it. */
    private suspend fun decide(episodes: List<Episode>, action: EpisodeUiAction, notify: Boolean) {
        when (action) {
            EpisodeUiAction.MARK_AS_PLAYED -> {
                triageWriter.markAsPlayed(episodes)
                if (notify) emit(EpisodeListEffect.ShowMessage(SnackbarText.BulkApplied(episodes.size)))
            }
            EpisodeUiAction.MARK_AS_UNPLAYED -> {
                triageWriter.markAsUnplayed(episodes)
                if (notify) emit(EpisodeListEffect.ShowMessage(SnackbarText.MarkedUnplayed(episodes.size)))
            }
            else -> {
                triageWriter.queue(episodes)
                // userRequested only for a re-decision: it is the sole way past DownloadWorker's
                // terminal-row refusal, and setting it unconditionally would erase that guarantee
                // (decisions/0012).
                val userRequested = action == EpisodeUiAction.DOWNLOAD_AGAIN
                episodes.forEach { scheduler.enqueueDownload(it.episodeKey, userRequested) }
                if (notify) emit(EpisodeListEffect.ShowMessage(SnackbarText.Queued(episodes.size)))
            }
        }
    }

    /** The half that writes nothing: cancelling work, or leaving the screen with a link. */
    private suspend fun navigate(episodes: List<Episode>, action: EpisodeUiAction) {
        when (action) {
            EpisodeUiAction.CANCEL -> episodes.forEach { scheduler.cancelDownload(it.episodeKey) }
            EpisodeUiAction.OPEN_IN_BROWSER ->
                episodes.firstOrNull()?.link?.let { emit(EpisodeListEffect.OpenUrl(it)) }
            // Copying is not opening. Both used to emit OpenUrl, so *Copy episode link* launched a
            // browser and the "Link copied" snackbar was unreachable.
            else ->
                episodes.firstOrNull()?.link?.let {
                    emit(EpisodeListEffect.CopyLink(it))
                    emit(EpisodeListEffect.ShowMessage(SnackbarText.LinkCopied))
                }
        }
    }
}

/** The user is done with the episode. */
internal val EpisodeUiAction.decides: Boolean
    get() =
        when (this) {
            EpisodeUiAction.DOWNLOAD,
            EpisodeUiAction.DOWNLOAD_AGAIN,
            EpisodeUiAction.MARK_AS_PLAYED,
            EpisodeUiAction.RETRY,
            -> true
            EpisodeUiAction.CANCEL,
            EpisodeUiAction.OPEN_IN_BROWSER,
            EpisodeUiAction.COPY_LINK,
            EpisodeUiAction.MARK_AS_UNPLAYED,
            -> false
        }

/** The episode moves to another filter. */
internal val EpisodeUiAction.changesState: Boolean get() = decides || this == EpisodeUiAction.MARK_AS_UNPLAYED
