// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.Instant

/** @property podcasts every subscribed podcast, or `null` until they are loaded. */
data class PodcastListUiState(val podcasts: List<FeedUi>? = null)

/**
 * One podcast row.
 *
 * @property title `null` renders the [url] instead. A feed has no title until the first successful
 *   fetch, and "Unknown podcast" would be a worse answer than the URL the user recognises
 *   (architecture §4).
 * @property undecidedCount `null` renders "–". **Never fetched is not zero** (`UI.adoc` §12.5):
 *   a feed that has not been read yet has an unknown number of new episodes, not none.
 */
data class FeedUi(
    val url: String,
    val title: String?,
    val artworkUrl: String? = null,
    val lastRefreshedAt: Instant? = null,
    val undecidedCount: Int? = null,
    val activeDownloads: Int = 0,
) {
    val displayTitle: String get() = title?.takeIf { it.isNotBlank() } ?: url
}
