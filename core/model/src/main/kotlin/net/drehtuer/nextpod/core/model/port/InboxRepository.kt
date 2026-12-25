// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.model.port

import kotlinx.coroutines.flow.Flow
import net.drehtuer.nextpod.core.model.Episode
import net.drehtuer.nextpod.core.model.LedgerState

/**
 * What the inbox reads: the undecided episodes of all podcasts (`UI.adoc` §4).
 *
 * The list and what happens to it are separate, because the inbox takes the list once and then leaves its
 * rows where they are, while decisions keep arriving.
 */
interface InboxRepository {
    /**
     * Every undecided episode, newest first, those without a date last. "Undecided" means the same as in
     * [EpisodeListRepository].
     *
     * [Episode.description] is always `null`. The rows don't show it, and across a whole library the texts are
     * most of what would have to be read.
     */
    suspend fun undecided(): List<Episode>

    /**
     * The decision on every known episode, live. `null` when there is none, and an episode that is missing
     * here no longer exists. The list and the number on the tab come from this one source, so that they
     * cannot disagree.
     */
    fun observeDecisions(): Flow<Map<String, LedgerState?>>
}
