// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import net.drehtuer.nextpod.core.ui.CountPill
import net.drehtuer.nextpod.core.ui.MinRowHeight
import net.drehtuer.nextpod.core.ui.NextPodArtwork
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.StateLine
import net.drehtuer.nextpod.core.ui.listGutterPadding
import net.drehtuer.nextpod.core.ui.relativeTime

/** The tab *Podcasts* (`UI.adoc` §4). It can never add one: that happens in Nextcloud. */
@Composable
internal fun PodcastRows(
    podcasts: List<FeedUi>,
    listState: LazyListState,
    now: Instant,
    onOpen: (feedUrl: String) -> Unit,
    header: @Composable () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = listGutterPadding()) {
        item(key = HEADER_KEY) { header() }
        items(podcasts, key = { it.url }) { podcast ->
            PodcastRow(podcast, now) { onOpen(podcast.url) }
            RowDivider()
        }
        item {
            Text(
                text = summaryLine(podcasts),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = RowPadding),
            )
        }
    }
}

/** Counts what is known. A podcast that was never fetched adds nothing, because its number is unknown. */
internal fun summaryLine(podcasts: List<FeedUi>): String {
    val withEpisodes = podcasts.count { (it.undecidedCount ?: 0) > 0 }
    if (withEpisodes == 0) return "No episodes to decide"
    val where = if (withEpisodes == 1) "1 podcast" else "$withEpisodes podcasts"
    return "${episodesToDecide(podcasts.sumOf { it.undecidedCount ?: 0 })} in $where"
}

internal fun episodesToDecide(count: Int) = if (count == 1) "1 episode to decide" else "$count episodes to decide"

@Composable
private fun PodcastRow(podcast: FeedUi, now: Instant, onOpen: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(
            min = MinRowHeight,
        ).clickable(onClick = onOpen).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
    ) {
        NextPodArtwork(url = podcast.artworkUrl, title = podcast.displayTitle)
        Column(Modifier.weight(1f)) {
            Text(
                // The URL until the first fetch supplies a title — never "Unknown podcast".
                text = podcast.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (podcast.activeDownloads > 0) {
                StateLine(
                    NextPodIcons.Download,
                    "${podcast.activeDownloads} downloading",
                    MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(podcast.refreshedLine(now), style = MaterialTheme.typography.bodyMedium, color = secondary)
            }
        }
        when (val count = podcast.undecidedCount) {
            // "–", not "0": a feed nobody has fetched has an unknown count, not none (§12.5).
            null ->
                Text(
                    "–",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondary,
                    modifier = Modifier.padding(horizontal = 8.dp).semantics { contentDescription = "number unknown" },
                )
            0 -> Unit
            else -> CountPill(count, episodesToDecide(count))
        }
        // The whole row is the tap target; this is the affordance, not a control (§18).
        NextPodIcon(NextPodIcons.ChevronRight, contentDescription = null, tint = secondary)
    }
}

/** "Never refreshed" is worth saying, because it explains the "–". */
internal fun FeedUi.refreshedLine(now: Instant): String =
    lastRefreshedAt?.let { "Refreshed ${relativeTime(it, now)}" } ?: "Never refreshed"
