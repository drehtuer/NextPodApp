// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.runtime.Composable
import net.drehtuer.nextpod.core.ui.EmptyState
import net.drehtuer.nextpod.core.ui.LockupOrientation
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodLockup

/**
 * The one place where the app introduces itself (`UI.adoc` §C4.2), and therefore the one empty state
 * with the lockup instead of an icon. It never comes back once an account is connected.
 */
@Composable
internal fun NotConfiguredState(onEvent: (PodcastListEvent) -> Unit) {
    EmptyState(
        leading = { NextPodLockup(orientation = LockupOrientation.STACKED) },
        title = "NextPod follows the podcast subscriptions in your Nextcloud.",
    ) {
        MainButton("Connect Nextcloud", onClick = { onEvent(PodcastListEvent.ConnectNextcloudClicked) })
    }
}

/**
 * The wording matters more than it looks: this is where the read-only design becomes visible. It points
 * at Nextcloud and offers a refresh, never a way to add a feed (CLAUDE.md §10).
 */
@Composable
internal fun NoSubscriptionsState(onEvent: (PodcastListEvent) -> Unit) {
    EmptyState(NextPodIcons.Empty, "No subscriptions found — add feeds in Nextcloud.") {
        MainButton("Refresh", onClick = { onEvent(PodcastListEvent.PullToRefresh) }, icon = NextPodIcons.Retry)
    }
}
