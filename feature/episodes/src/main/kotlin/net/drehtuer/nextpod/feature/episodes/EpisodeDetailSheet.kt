// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.ui.Banner
import net.drehtuer.nextpod.core.ui.DownloadBar
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.MinTouchTarget
import net.drehtuer.nextpod.core.ui.NextPodArtwork
import net.drehtuer.nextpod.core.ui.NextPodBottomBar
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.SideButton
import net.drehtuer.nextpod.core.ui.Tone

/**
 * S3 — one episode (`UI.adoc` §6), open for every episode in every state.
 *
 * A full screen, not a sheet: a sheet inside a destination of its own left an empty white page behind
 * when it was dragged down.
 *
 * Its actions are those of [EpisodeUi.actions] with the labels of the row, so that the two cannot offer
 * different things (`UI.adoc` §12.6). [barActions] decides which are buttons; the menu has the rest.
 */
@Composable
fun EpisodeDetailSheet(
    state: EpisodeDetailUiState,
    onEvent: (EpisodeDetailEvent) -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val episode = state.episode
    val decide: (EpisodeUiAction) -> Unit = { onEvent(EpisodeDetailEvent.Triage(it)) }
    Scaffold(
        modifier = modifier,
        topBar = {
            // No title: the header right below has it, in full.
            NextPodTopBar(title = "", onBack = { onEvent(EpisodeDetailEvent.Dismissed) }) {
                EpisodeMenu(episode, episode.actions - episode.barActions().toSet(), "More actions", decide)
            }
        },
        bottomBar = { DecisionBar(episode, decide) },
    ) { padding ->
        Box(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = MaxContentWidth).padding(horizontal = RowPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Header(episode, zone)
                StateCard(state, onEvent)
                Description(state.descriptionHtml, onEvent)
                state.episodePageUrl?.let { EpisodePageRow(onEvent) }
            }
        }
    }
}

@Composable
private fun Header(episode: EpisodeUi, zone: ZoneId) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NextPodArtwork(url = episode.artworkUrl, title = episode.title, size = HeaderArtwork)
        Column {
            Text(
                episode.feedTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            // Date, length and size, each left out when the feed does not have it (UI.adoc §5).
            val meta = episode.metaLine(zone)
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    Text(episode.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
}

private val HeaderArtwork = 72.dp

/** What happened to the episode so far. Nothing at all while it is undecided. */
@Composable
private fun StateCard(state: EpisodeDetailUiState, onEvent: (EpisodeDetailEvent) -> Unit) {
    val episode = state.episode
    when (episode.ledgerState) {
        LedgerState.DOWNLOADING ->
            Banner(
                Tone.NEUTRAL,
                NextPodIcons.Download,
                "Downloading",
                detail = progressLine(episode.progress),
                extra = { DownloadBar(episode.progress?.percent, Modifier.padding(vertical = 4.dp)) },
            )
        // What was written, never a look into the folder: the player owns the file and may have
        // deleted it (CLAUDE.md §11).
        LedgerState.DOWNLOADED ->
            Banner(Tone.OK, NextPodIcons.Downloaded, "Downloaded", detail = state.deliveredTo)
        LedgerState.ERROR ->
            Banner(
                Tone.ERROR,
                NextPodIcons.InputError,
                episode.lastError?.message ?: "The download failed",
                detail = episode.lastError?.let { "${triedLine(it.attempts)}." },
            ) { ink ->
                PlainButton("Open error log", { onEvent(EpisodeDetailEvent.ErrorDetailsClicked) }, color = ink)
            }
        else -> {
            val icon = episode.statusIcon() ?: return
            val waiting = episode.ledgerState == LedgerState.QUEUED
            Banner(if (waiting) Tone.OFFLINE else Tone.NEUTRAL, icon, episode.statusLine().orEmpty())
        }
    }
}

@Composable
private fun Description(raw: String, onEvent: (EpisodeDetailEvent) -> Unit) {
    // Sanitised at render, never at write (architecture §4). `remember` because parsing hostile
    // feed HTML on every recomposition of a scrolling sheet is the wasteful version of correct.
    val text = remember(raw) { sanitizeEpisodeHtml(raw) }
    if (text.isEmpty()) return

    // Overriding the handler rather than baking a listener into the AnnotatedString keeps
    // `sanitizeEpisodeHtml` a pure, table-testable function, and routes taps through the view model
    // so the host can open a Custom Tab. The URLs are http(s)-only — the sanitiser guarantees it.
    val handler =
        remember(onEvent) {
            object : UriHandler {
                override fun openUri(uri: String) = onEvent(EpisodeDetailEvent.LinkClicked(uri))
            }
        }
    CompositionLocalProvider(LocalUriHandler provides handler) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EpisodePageRow(onEvent: (EpisodeDetailEvent) -> Unit) {
    Column {
        RowDivider()
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .clickable { onEvent(EpisodeDetailEvent.OpenInBrowserClicked) }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(RowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NextPodIcon(NextPodIcons.OpenInBrowser, contentDescription = null)
            Text(
                "Open episode page in browser",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            NextPodIcon(NextPodIcons.LeavesApp, contentDescription = null)
        }
    }
}

/** At most two, the main one last and therefore at the right, where the thumb is. */
internal fun EpisodeUi.barActions(): List<EpisodeUiAction> {
    val main = MAIN_ACTIONS.firstOrNull { it in actions }
    val side = SIDE_ACTIONS.firstOrNull { it in actions }
    return listOfNotNull(side, main)
}

private val MAIN_ACTIONS =
    listOf(EpisodeUiAction.DOWNLOAD, EpisodeUiAction.RETRY, EpisodeUiAction.DOWNLOAD_AGAIN, EpisodeUiAction.CANCEL)
private val SIDE_ACTIONS = listOf(EpisodeUiAction.MARK_AS_PLAYED, EpisodeUiAction.MARK_AS_UNPLAYED)

/** Filled only for what the screen suggests. A second download and a cancel are not suggestions. */
private val FILLED = setOf(EpisodeUiAction.DOWNLOAD, EpisodeUiAction.RETRY)

@Composable
private fun DecisionBar(episode: EpisodeUi, onAction: (EpisodeUiAction) -> Unit) {
    val actions = episode.barActions()
    if (actions.isEmpty()) return
    NextPodBottomBar {
        actions.forEach { action ->
            val label = if (action == EpisodeUiAction.CANCEL) "Cancel download" else action.menuLabelFor(episode)
            val place = Modifier.weight(1f)
            if (action in FILLED) {
                MainButton(label, { onAction(action) }, place, action.icon)
            } else {
                SideButton(label, { onAction(action) }, place, action.icon)
            }
        }
    }
}
