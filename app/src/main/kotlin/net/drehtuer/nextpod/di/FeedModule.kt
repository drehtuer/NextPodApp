// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import net.drehtuer.nextpod.core.feed.FeedFetcher
import net.drehtuer.nextpod.core.feed.FeedRefresher
import net.drehtuer.nextpod.core.feed.FeedXmlParser
import net.drehtuer.nextpod.core.feed.MarkOldEpisodesRule
import net.drehtuer.nextpod.core.model.port.EpisodeLedgerRepository
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.LogRepository
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SyncTrigger
import okhttp3.OkHttpClient

/** Feed fetching and parsing. Note there is no GPodder dependency here — refreshing never syncs. */
@Module
@InstallIn(SingletonComponent::class)
object FeedModule {
    @Provides
    @Singleton
    fun provideFeedFetcher(okHttpClient: OkHttpClient): FeedFetcher = FeedFetcher(okHttpClient)

    @Provides
    @Singleton
    fun provideFeedXmlParser(): FeedXmlParser = FeedXmlParser()

    @Provides
    @Singleton
    fun provideMarkOldEpisodesRule(
        ledgerRepository: EpisodeLedgerRepository,
        listRepository: EpisodeListRepository,
        settingsRepository: SettingsRepository,
        syncTrigger: SyncTrigger,
        clock: Clock,
    ): MarkOldEpisodesRule =
        MarkOldEpisodesRule(ledgerRepository, listRepository, settingsRepository, syncTrigger, clock)

    // A @Provides method for a composition root mirrors that root's dependency list; see
    // FeedRefresher's own KDoc for why that list is what it is.
    @Suppress("LongParameterList")
    @Provides
    @Singleton
    fun provideFeedRefresher(
        feedRepository: FeedRepository,
        episodeRepository: EpisodeRepository,
        feedFetcher: FeedFetcher,
        feedXmlParser: FeedXmlParser,
        clock: Clock,
        logRepository: LogRepository,
        markOldEpisodesRule: MarkOldEpisodesRule,
    ): FeedRefresher = FeedRefresher(
        feedRepository = feedRepository,
        episodeRepository = episodeRepository,
        feedFetcher = feedFetcher,
        feedXmlParser = feedXmlParser,
        clock = clock,
        logRepository = logRepository,
        markOldEpisodesRule = markOldEpisodesRule,
    )
}
