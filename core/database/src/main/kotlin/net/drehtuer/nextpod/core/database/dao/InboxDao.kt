// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import net.drehtuer.nextpod.core.database.entity.EpisodeEntity

/** The queries of the inbox. Both cover the whole library, so they read only the columns it needs. */
@Dao
interface InboxDao {
    /**
     * The same condition as in [EpisodeListDao], so that the inbox and a podcast agree on what is undecided.
     * SQLite sorts missing dates last here. The key makes the order the same each time.
     */
    @Query(
        "SELECT e.episodeKey, e.feedUrl, e.guid, e.enclosureUrl, e.title, NULL AS description, " +
            "e.pubDate, e.durationMs, e.link, e.imageUrl, e.sizeBytes " +
            "FROM episodes e " +
            "WHERE e.episodeKey NOT IN (SELECT episodeKey FROM episode_ledger WHERE state != 'UNPLAYED') " +
            "ORDER BY e.pubDate DESC, e.episodeKey",
    )
    suspend fun undecided(): List<EpisodeEntity>

    @Query(
        "SELECT e.episodeKey AS episodeKey, l.state AS state " +
            "FROM episodes e LEFT JOIN episode_ledger l ON e.episodeKey = l.episodeKey",
    )
    fun observeDecisions(): Flow<List<EpisodeDecisionRow>>
}

/** @property state `null` when nobody has decided on the episode. */
data class EpisodeDecisionRow(val episodeKey: String, val state: String?)
