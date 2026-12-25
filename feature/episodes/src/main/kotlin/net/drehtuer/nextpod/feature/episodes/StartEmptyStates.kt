// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.ui.EmptyState
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodMark
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.SideButton

private val WelcomeMarkSize = 88.dp

/** The one place where the app introduces itself (`UI.adoc` §4). It never comes back once connected. */
@Composable
internal fun Welcome(onConnect: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        NextPodMark(size = WelcomeMarkSize)
        Text(
            "Your podcasts from Nextcloud",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "NextPod follows the podcast subscriptions in your Nextcloud. You decide which episodes to download.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        MainButton("Connect Nextcloud", onClick = onConnect)
    }
}

/**
 * Why there is nothing to list. Never a way to add a podcast: that this happens in Nextcloud is the point
 * of the app, and here is where the user learns it.
 */
@Composable
internal fun NothingListed(stage: StartStage, onRefresh: () -> Unit, onShowPodcasts: () -> Unit) {
    val refreshButton: @Composable () -> Unit = { SideButton("Refresh", onRefresh, icon = NextPodIcons.Retry) }
    when (stage) {
        StartStage.NO_SUBSCRIPTIONS ->
            EmptyState(
                NextPodIcons.Feed,
                "No subscriptions found",
                detail = "Add feeds in Nextcloud, then refresh here.",
                action = refreshButton,
            )
        StartStage.SUBSCRIPTIONS_UNKNOWN ->
            EmptyState(
                NextPodIcons.SyncFailed,
                "Your subscriptions could not be loaded",
                detail = "They come from Nextcloud with the next sync.",
                action = refreshButton,
            )
        StartStage.NOTHING_FETCHED ->
            EmptyState(
                NextPodIcons.Feed,
                "No episodes loaded yet",
                detail = "Refresh to fetch the episodes of your podcasts.",
                action = refreshButton,
            )
        else ->
            EmptyState(
                NextPodIcons.AllDone,
                "All caught up",
                detail = "Pull down to look for new episodes.",
                action = { PlainButton("Show podcasts", onShowPodcasts) },
            )
    }
}
