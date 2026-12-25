// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogNote
import net.drehtuer.nextpod.core.ui.NextPodDialog

/** More than this and the dialog becomes a list rather than a summary. */
private const val MAX_LISTED_FEEDS = 5

/**
 * The safeguard that replaced the old rule against writing backlog rows at all
 * (`decisions/0013`) — **mandatory, not decoration**.
 *
 * A bulk *mark as played* is not undoable: the `PLAY` actions reach the shared log and the author's
 * other clients act on them. So this names the exact count and the per-feed breakdown, and says in
 * words that the state goes to Nextcloud, **before** anything is written. Do not weaken it.
 */
@Composable
internal fun BulkPreviewDialog(confirmation: BulkConfirmation, onEvent: (SettingsEvent) -> Unit) {
    val episodes = if (confirmation.count == 1) "1 episode" else "${confirmation.count} episodes"
    NextPodDialog(
        title = "Mark $episodes as played?",
        dismiss = DialogAction("Cancel") { onEvent(SettingsEvent.BulkCancelled) },
        confirm = DialogAction("Mark as played") { onEvent(SettingsEvent.BulkConfirmed) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            confirmation.perFeed.take(MAX_LISTED_FEEDS).forEach { CountRow(it) }
            remainder(confirmation)?.let { CountRow(it) }
        }
        DialogNote("They stay listed under \"Played\" and can still be downloaded one by one.")
        // Stated plainly rather than as a warning: sharing decisions across apps is the point of
        // this one, not a side effect (UI.adoc §7).
        DialogNote("This is sent to Nextcloud, so your other apps see it too. It can't be undone all at once.")
    }
}

@Composable
private fun CountRow(row: FeedCount) {
    Row(
        // One podcast and its number belong together for a screen reader.
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(row.feedTitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("${row.count}", style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * `null` when everything fits. The remainder is summarised rather than truncated silently, so the
 * listed numbers always add up to the count in the title.
 */
internal fun remainder(confirmation: BulkConfirmation): FeedCount? {
    val hidden = confirmation.perFeed.drop(MAX_LISTED_FEEDS)
    if (hidden.isEmpty()) return null
    val podcasts = if (hidden.size == 1) "1 more podcast" else "${hidden.size} more podcasts"
    return FeedCount("… $podcasts", hidden.sumOf { it.count })
}
