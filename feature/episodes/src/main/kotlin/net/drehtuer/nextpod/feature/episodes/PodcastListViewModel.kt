// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.drehtuer.nextpod.core.model.EpochTime
import net.drehtuer.nextpod.core.model.Feed
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository

/** Matches S2's grace period, so navigating into a feed and back does not restart S1's queries. */
private const val SUBSCRIPTION_TIMEOUT_MS = 5_000L

/**
 * The tab *Podcasts* (`UI.adoc` §4). All podcasts, because the inbox is the list of what is new.
 *
 * **The order is frozen**, and that is the one rule in this class worth reading twice: it is computed when
 * the app starts and after each refresh by the user, then held as a list of feed URLs into which updated
 * rows are put. Computing it inside the `combine` is the bug that the rule exists to prevent: a background
 * sync would then reorder the list under the user's finger.
 */
class PodcastListViewModel(
    private val feedRepository: FeedRepository,
    private val episodeRepository: EpisodeRepository,
    listRepository: EpisodeListRepository,
    refresh: LibraryRefresh,
    /** Not the main thread: this runs once per ledger write (issue #91). */
    projectionContext: CoroutineContext = Dispatchers.Default,
) : ViewModel() {
    /** Feed URLs in display order. */
    private val order = MutableStateFlow<List<String>>(emptyList())

    init {
        // Also emits at once, which is the order for the start of the app.
        viewModelScope.launch { refresh.completed.collect { freezeOrder() } }
    }

    val state: StateFlow<PodcastListUiState> =
        combine(
            feedRepository.observeAll(),
            listRepository.observeUndecidedCounts(),
            listRepository.observeInFlight(),
            order,
        ) { feeds, counts, inFlight, frozen ->
            val undecided = counts.associate { it.feedUrl to it.count }
            val downloading =
                inFlight
                    .filter { it.ledger?.state in ACTIVE_STATES }
                    .groupingBy { it.episode.feedUrl }
                    .eachCount()
            PodcastListUiState(feeds.map { it.toUi(undecided[it.url], downloading[it.url] ?: 0) }.inFrozenOrder(frozen))
        }.flowOn(projectionContext)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), PodcastListUiState())

    private suspend fun freezeOrder() {
        val feeds = feedRepository.getAll()
        val latest = episodeRepository.latestPublicationByFeed()
        order.value =
            feeds
                .sortedWith(
                    // Newest publication first; never-fetched last, then title A–Z. `compareByDescending`
                    // on a nullable puts nulls last, which is exactly the rule (UI.adoc §4).
                    compareByDescending<Feed> { latest[it.url] }
                        .thenBy { it.title.lowercase() },
                ).map { it.url }
    }
}

/**
 * Re-projects rows into the frozen order.
 *
 * Feeds absent from [frozen] — subscribed on the server since the last freeze — are **appended**
 * rather than sorted in. They have to appear (the app is a follower, and a new subscription is not
 * ours to hide), but inserting one mid-list would shift every row below it, which is the movement
 * the freeze exists to prevent.
 */
internal fun List<FeedUi>.inFrozenOrder(frozen: List<String>): List<FeedUi> {
    if (frozen.isEmpty()) return this
    val byUrl = associateBy { it.url }
    val known = frozen.mapNotNull { byUrl[it] }
    val added = filterNot { it.url in frozen.toSet() }
    return known + added
}

private fun Feed.toUi(undecidedCount: Int?, activeDownloads: Int) = FeedUi(
    url = url,
    title = title.takeIf { it.isNotBlank() },
    artworkUrl = imageUrl,
    lastRefreshedAt = EpochTime.ofMillisOrNull(lastRefreshedAt),
    // A feed that has never been fetched has no episode rows, so SQL contributes no count for
    // it — and "no count" must render as "–", not as 0 (UI.adoc §12.5).
    undecidedCount = if (lastRefreshedAt == null) null else undecidedCount ?: 0,
    activeDownloads = activeDownloads,
)
