// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import net.drehtuer.nextpod.core.download.DownloadFolderAccess
import net.drehtuer.nextpod.core.download.DownloadFolderState
import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.EpochTime
import net.drehtuer.nextpod.core.model.LastSync
import net.drehtuer.nextpod.core.model.port.EpisodeLedgerRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.LedgerFilter
import net.drehtuer.nextpod.core.model.port.LedgerFilterState
import net.drehtuer.nextpod.core.model.port.LogRepository
import net.drehtuer.nextpod.core.model.port.SyncRecordRepository
import net.drehtuer.nextpod.core.model.port.SyncStateRepository
import net.drehtuer.nextpod.feature.settings.FolderState
import net.drehtuer.nextpod.feature.settings.FolderUi
import net.drehtuer.nextpod.feature.settings.NamingSampleSource
import net.drehtuer.nextpod.feature.settings.SettingsCounts
import net.drehtuer.nextpod.feature.settings.SettingsFolderStatus
import net.drehtuer.nextpod.feature.settings.SyncStatus

/**
 * S4's ports, over the adapters `:app` already owns — the same arrangement as `EpisodeAdapters`, so
 * `:feature:settings` sees neither WorkManager nor `:core:download`.
 */
@Singleton
class SettingsFolderStatusAdapter
@Inject
constructor(
    private val access: DownloadFolderAccess,
    private val label: DocumentFolderLabel,
) : SettingsFolderStatus {
    override fun observe(): Flow<FolderUi> = access.observe().map { state ->
        FolderUi(
            // Only resolve the name when there is a grant to resolve it through; a revoked
            // tree URI cannot be queried, and a stale name would be worse than none.
            label = if (state is DownloadFolderState.Granted) label.current() else null,
            state =
            when (state) {
                DownloadFolderState.NotChosen -> FolderState.NOT_CHOSEN
                is DownloadFolderState.Granted -> FolderState.GRANTED
                is DownloadFolderState.Revoked -> FolderState.REVOKED
            },
        )
    }
}

/**
 * The two integers S4 shows as row subtitles.
 *
 * The outbox depth is the *whole* unsynced set, not one feed's: it answers "is anything stuck",
 * which is what a user checking the last-sync row wants to know.
 */
@Singleton
class SettingsCountsAdapter
@Inject
constructor(
    private val logRepository: LogRepository,
    private val ledgerRepository: EpisodeLedgerRepository,
) : SettingsCounts {
    override fun observeErrorLogCount(): Flow<Int> = logRepository.observe(category = null).map { it.size }

    override fun observeOutboxDepth(): Flow<Int> = ledgerRepository
        .observe(LedgerFilter(state = LedgerFilterState.ALL))
        .map { rows -> rows.count { !it.syncedToServer } }
}

/**
 * How the last sync went.
 *
 * Versions before 0.9.0 did not record it. Until the first sync after the update, the time comes from
 * [SyncState][net.drehtuer.nextpod.core.model.SyncState] instead, which is Nextcloud's clock, so that the app
 * does not claim that it never synced. That value is Unix **seconds**, unlike every other one in the app; read
 * as milliseconds it once showed "20647 d ago" on a phone (`decisions/0016`).
 */
@Singleton
class SyncStatusAdapter
@Inject
constructor(
    private val syncRecord: SyncRecordRepository,
    private val syncStateRepository: SyncStateRepository,
) : SyncStatus {
    override fun observe(): Flow<LastSync> = syncRecord.observeLastSync().map { last ->
        if (last.succeededAt != null) last else last.copy(succeededAt = serverTime())
    }

    private suspend fun serverTime(): Instant? =
        syncStateRepository.get().lastEpisodeActionSyncTs.takeIf { it > 0 }?.let(EpochTime::ofServerSeconds)
}

/**
 * A real episode for S6's first preview line, so the author sees their own feed rather than only a
 * made-up one. `null` before the first refresh, which is normal.
 */
@Singleton
class NamingSampleSourceAdapter
@Inject
constructor(
    private val feedRepository: FeedRepository,
    private val episodeRepository: net.drehtuer.nextpod.core.model.port.EpisodeRepository,
) : NamingSampleSource {
    override suspend fun mostRecent(): Episode? {
        // The feed with the newest episode, then that feed's head — the DAO already returns
        // its episodes newest first.
        val newest = episodeRepository.latestPublicationByFeed().maxByOrNull { it.value } ?: return null
        val feed = feedRepository.get(newest.key) ?: return null
        return episodeRepository.observeForFeed(feed.url).first().firstOrNull()
    }
}
