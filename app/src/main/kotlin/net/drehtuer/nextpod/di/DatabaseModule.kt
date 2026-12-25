// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import net.drehtuer.nextpod.core.database.DatabaseArchiveStore
import net.drehtuer.nextpod.core.database.NEXTPOD_MIGRATIONS
import net.drehtuer.nextpod.core.database.NextPodDatabase
import net.drehtuer.nextpod.core.database.repository.EpisodeLedgerRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.EpisodeListRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.EpisodeRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.FeedRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.InboxRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.LogRepositoryImpl
import net.drehtuer.nextpod.core.database.repository.SyncStateRepositoryImpl
import net.drehtuer.nextpod.core.model.port.DatabaseArchive
import net.drehtuer.nextpod.core.model.port.EpisodeLedgerRepository
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.InboxRepository
import net.drehtuer.nextpod.core.model.port.LogRepository
import net.drehtuer.nextpod.core.model.port.SyncStateRepository

/**
 * Binds the four persistence ports from `:core:model` to their Room adapters — one of the few
 * places in the app that knows Room exists at all (`architecture.adoc` §2).
 *
 * `@Provides` rather than `@Binds` because the adapters are plain constructor-injectable classes
 * with no Hilt annotations of their own, which is what keeps `:core:database` free of DI plumbing.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NextPodDatabase = Room
        .databaseBuilder(context, NextPodDatabase::class.java, NextPodDatabase.DATABASE_NAME)
        // No fallbackToDestructiveMigration, deliberately: it would drop episode_ledger, and
        // every episode the author had already handled would come back as new — here and, after
        // the next sync, on every other client (CLAUDE.md section 5).
        .apply { NEXTPOD_MIGRATIONS.forEach { addMigrations(it) } }
        .build()

    @Provides
    @Singleton
    fun provideFeedRepository(database: NextPodDatabase): FeedRepository = FeedRepositoryImpl(database.feedDao())

    @Provides
    @Singleton
    fun provideEpisodeRepository(database: NextPodDatabase): EpisodeRepository =
        EpisodeRepositoryImpl(database.episodeDao())

    @Provides
    @Singleton
    fun provideEpisodeLedgerRepository(database: NextPodDatabase): EpisodeLedgerRepository =
        EpisodeLedgerRepositoryImpl(database.episodeLedgerDao())

    @Provides
    @Singleton
    fun provideEpisodeListRepository(database: NextPodDatabase): EpisodeListRepository =
        EpisodeListRepositoryImpl(database.episodeListDao())

    @Provides
    @Singleton
    fun provideInboxRepository(database: NextPodDatabase): InboxRepository = InboxRepositoryImpl(database.inboxDao())

    @Provides
    @Singleton
    fun provideSyncStateRepository(database: NextPodDatabase): SyncStateRepository =
        SyncStateRepositoryImpl(database.syncStateDao())

    /** The zip backup of the whole database (`UI.adoc` §7). */
    @Provides
    @Singleton
    fun provideDatabaseArchive(@ApplicationContext context: Context, database: NextPodDatabase): DatabaseArchive =
        DatabaseArchiveStore(context, database)

    @Provides
    @Singleton
    fun provideLogRepository(database: NextPodDatabase, clock: Clock): LogRepository =
        LogRepositoryImpl(database.logDao(), clock)
}
