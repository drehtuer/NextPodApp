// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.ZoneId
import net.drehtuer.nextpod.core.model.LedgerState

/**
 * The rows of the inbox and what has happened to them since (`UI.adoc` §4).
 *
 * The rows are taken when the inbox opens and after a refresh by the user. In between, none is added and
 * none moves, because an episode that appears above the finger makes the user decide on the wrong one. A
 * row leaves only by a decision made in this app.
 *
 * Everything is in one value, so that a decision never shows up in one part of it before the other: a row
 * that comes back for a moment, or a number that is off by one, would look like a mistake.
 *
 * @property rows `null` until they are loaded.
 * @property decisions the decision on every known episode. `null` until it is known.
 * @property leaving decided on here, but not yet written to the ledger.
 */
internal data class InboxList(
    val rows: List<EpisodeUi>? = null,
    val decisions: Map<String, LedgerState?>? = null,
    val leaving: Set<String> = emptySet(),
) {
    /** How many episodes are undecided, including new ones that are not listed yet. */
    val undecidedCount: Int?
        get() = decisions?.count { (key, state) -> state.isUndecided && key !in leaving }

    /** The rows as they are shown. */
    val listed: List<EpisodeUi> get() = rows.orEmpty().mapNotNull(::visible)

    /** New episodes may appear at once only while there is no row that they could move. */
    val shouldTakeNewEpisodes: Boolean
        get() = rows != null && (undecidedCount ?: 0) > 0 && rows.none { visible(it) != null }

    fun withDecisions(update: Map<String, LedgerState?>) = copy(
        decisions = update,
        // From here on the ledger says it, and withdrawing the decision brings the row back.
        leaving = leaving.filterNotTo(mutableSetOf()) { update[it].isDecidedHere },
    )

    fun leave(keys: Collection<String>) = copy(leaving = leaving + keys)

    fun stay(key: String) = copy(leaving = leaving - key)

    fun toContent(zone: ZoneId): InboxUiState.Content {
        val visible = listed
        return when {
            rows == null -> InboxUiState.Content.Loading
            visible.isEmpty() -> InboxUiState.Content.AllDecided
            else -> InboxUiState.Content.Episodes(visible, monthSectionsFor(visible, zone))
        }
    }

    private fun visible(row: EpisodeUi): EpisodeUi? {
        val state = decisions?.get(row.episodeKey)
        return when {
            row.episodeKey in leaving || state.isDecidedHere -> null
            state == LedgerState.HANDLED_REMOTELY -> row.copy(ledgerState = state)
            else -> row
        }
    }
}

/** No decision, or one that was withdrawn (`decisions/0024`). */
internal val LedgerState?.isUndecided: Boolean get() = this == null || this == LedgerState.UNPLAYED

private val LedgerState?.isDecidedHere: Boolean get() = !isUndecided && this != LedgerState.HANDLED_REMOTELY
