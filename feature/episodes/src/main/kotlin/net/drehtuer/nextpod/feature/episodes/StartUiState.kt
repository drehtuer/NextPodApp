// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import net.drehtuer.nextpod.core.model.LastSync

/**
 * What the start screen shows around its two lists (`UI.adoc` §B2).
 *
 * @property setup the steps that are left, or `null` once a download folder was chosen.
 * @property paused why no download can start. `null` while [setup] is shown, which says it better.
 * @property waitingDownloads how many downloads [paused] holds up.
 * @property unsent decisions that Nextcloud does not know yet.
 */
data class StartUiState(
    val stage: StartStage = StartStage.LOADING,
    val setup: SetupSteps? = null,
    val isOffline: Boolean = false,
    val loginRejected: Boolean = false,
    val paused: QueueStatus.PauseCause? = null,
    val waitingDownloads: Int = 0,
    val unsent: Int = 0,
    val lastSync: LastSync = LastSync(),
    val isRefreshing: Boolean = false,
    val downloadsRunning: Boolean = false,
)

/** How far the app is. Each stage before [READY] has its own reason for an empty screen. */
enum class StartStage {
    /** The database was not read yet, or the first sync is still running. */
    LOADING,
    NOT_CONNECTED,

    /** No sync has got through yet, so the app does not know whether there are subscriptions. */
    SUBSCRIPTIONS_UNKNOWN,
    NO_SUBSCRIPTIONS,

    /** There are podcasts, but no feed was fetched yet. "All caught up" would be wrong. */
    NOTHING_FETCHED,
    READY,
}

/** @property instance the connected Nextcloud, without `https://`. */
data class SetupSteps(val instance: String, val namingPreview: String)

/** Where the start screen leads besides an episode and a podcast. */
enum class StartTarget { SETTINGS, CONNECT, NAMING, ACTIVITY, DOWNLOAD_FOLDER }

/** What the user can do on the start screen. The host turns a target into a route or a system dialog. */
class StartActions(
    val onRefresh: () -> Unit,
    val onOpen: (StartTarget) -> Unit,
    val onOpenPodcast: (feedUrl: String) -> Unit,
    val onInboxEvent: (InboxEvent) -> Unit,
)

internal enum class StartTab(val title: String) { INBOX("Inbox"), PODCASTS("Podcasts") }
