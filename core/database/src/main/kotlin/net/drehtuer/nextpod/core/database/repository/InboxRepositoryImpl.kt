// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.database.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import net.drehtuer.nextpod.core.database.dao.InboxDao
import net.drehtuer.nextpod.core.database.toDomain
import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.LedgerState
import net.drehtuer.nextpod.core.model.port.InboxRepository

class InboxRepositoryImpl(private val inboxDao: InboxDao) : InboxRepository {
    override suspend fun undecided(): List<Episode> = inboxDao.undecided().map { it.toDomain() }

    override fun observeDecisions(): Flow<Map<String, LedgerState?>> = inboxDao.observeDecisions().map { rows ->
        rows.associate { it.episodeKey to it.state?.let(LedgerState::valueOf) }
    }
}
