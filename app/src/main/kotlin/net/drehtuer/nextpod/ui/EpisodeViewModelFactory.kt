// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.time.Clock
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import net.drehtuer.nextpod.core.model.port.ConnectivityMonitor
import net.drehtuer.nextpod.core.model.port.DatabaseArchive
import net.drehtuer.nextpod.core.model.port.EpisodeLedgerRepository
import net.drehtuer.nextpod.core.model.port.EpisodeListRepository
import net.drehtuer.nextpod.core.model.port.EpisodeRepository
import net.drehtuer.nextpod.core.model.port.FeedRepository
import net.drehtuer.nextpod.core.model.port.InboxRepository
import net.drehtuer.nextpod.core.model.port.NextcloudLoginFlowClient
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SyncTrigger
import net.drehtuer.nextpod.feature.episodes.EpisodeDetailViewModel
import net.drehtuer.nextpod.feature.episodes.EpisodeListViewModel
import net.drehtuer.nextpod.feature.episodes.InboxViewModel
import net.drehtuer.nextpod.feature.episodes.LibraryRefresh
import net.drehtuer.nextpod.feature.episodes.PodcastListViewModel
import net.drehtuer.nextpod.feature.episodes.StartViewModel
import net.drehtuer.nextpod.feature.episodes.TriageWriter
import net.drehtuer.nextpod.feature.settings.ConnectViewModel
import net.drehtuer.nextpod.feature.settings.DirectionalSync
import net.drehtuer.nextpod.feature.settings.NamingViewModel
import net.drehtuer.nextpod.feature.settings.SettingsViewModel
import net.drehtuer.nextpod.system.UndoTime
import net.drehtuer.nextpod.ui.activity.ActivityViewModel
import net.drehtuer.nextpod.ui.errorlog.ErrorLogViewModel

/**
 * Builds the view models.
 *
 * They are not `@HiltViewModel` on purpose: two of them take a feed URL or an episode key as a
 * construction parameter, and keeping all three plain classes means `:feature:episodes` needs no
 * Hilt dependency and every one of them is testable with fakes and no test runner
 * (`architecture.adoc` §2).
 */
@Suppress("LongParameterList") // A composition root's parameter list is its graph; see FeedRefresher.
@Singleton
class EpisodeViewModelFactory
@Inject
constructor(
    private val feedRepository: FeedRepository,
    private val episodeRepository: EpisodeRepository,
    private val ledgerRepository: EpisodeLedgerRepository,
    private val listRepository: EpisodeListRepository,
    private val inboxRepository: InboxRepository,
    private val settingsRepository: SettingsRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val scheduler: WorkEpisodeScheduler,
    private val spaceProbe: TargetSpaceProbe,
    private val folderStatus: AccessDownloadFolderStatus,
    private val workMonitor: WorkManagerDownloadMonitor,
    private val folderLabel: DocumentFolderLabel,
    private val namingPreview: TemplateNamingPreview,
    private val clock: Clock,
    private val settingsFolderStatus: SettingsFolderStatusAdapter,
    private val settingsCounts: SettingsCountsAdapter,
    private val syncStatus: SyncStatusAdapter,
    private val databaseArchive: DatabaseArchive,
    private val namingSample: NamingSampleSourceAdapter,
    private val loginFlowClient: NextcloudLoginFlowClient,
    private val syncTrigger: SyncTrigger,
    private val directionalSync: DirectionalSync,
    private val undoTime: UndoTime,
    private val logRepository: net.drehtuer.nextpod.core.model.port.LogRepository,
    @Named("appVersion") private val appVersion: String,
    @Named("appBuild") private val appBuild: String,
) {
    /** One for all, because every screen must write the same ledger row for the same decision. */
    private val triageWriter = TriageWriter(ledgerRepository, clock, syncTrigger)

    /** One for both tabs of the start screen: pulling on either refreshes both. */
    private val libraryRefresh = LibraryRefresh(scheduler)

    fun start(): ViewModelProvider.Factory = factory {
        StartViewModel(
            feedRepository = feedRepository,
            listRepository = listRepository,
            settingsRepository = settingsRepository,
            connectivityMonitor = connectivityMonitor,
            folderStatus = folderStatus,
            namingPreview = namingPreview,
            syncStatus = syncStatus,
            refresh = libraryRefresh,
        )
    }

    fun inbox(): ViewModelProvider.Factory = factory {
        InboxViewModel(
            inboxRepository = inboxRepository,
            feedRepository = feedRepository,
            episodeRepository = episodeRepository,
            ledgerRepository = ledgerRepository,
            settingsRepository = settingsRepository,
            triageWriter = triageWriter,
            scheduler = scheduler,
            spaceProbe = spaceProbe,
            refresh = libraryRefresh,
            undoWindowMs = undoTime::millis,
        )
    }

    fun podcastList(): ViewModelProvider.Factory =
        factory { PodcastListViewModel(feedRepository, episodeRepository, listRepository, libraryRefresh) }

    fun episodeList(feedUrl: String): ViewModelProvider.Factory = factory {
        EpisodeListViewModel(
            feedUrl = feedUrl,
            feedRepository = feedRepository,
            episodeRepository = episodeRepository,
            listRepository = listRepository,
            settingsRepository = settingsRepository,
            connectivityMonitor = connectivityMonitor,
            triageWriter = triageWriter,
            scheduler = scheduler,
            spaceProbe = spaceProbe,
            folderStatus = folderStatus,
            workMonitor = workMonitor,
            logRepository = logRepository,
            undoWindowMs = undoTime::millis,
        )
    }

    fun episodeDetail(episodeKey: String): ViewModelProvider.Factory = factory {
        EpisodeDetailViewModel(
            episodeKey = episodeKey,
            episodeRepository = episodeRepository,
            ledgerRepository = ledgerRepository,
            feedRepository = feedRepository,
            triageWriter = triageWriter,
            scheduler = scheduler,
            folderLabel = folderLabel,
            workMonitor = workMonitor,
        )
    }

    fun settings(): ViewModelProvider.Factory = factory {
        SettingsViewModel(
            settingsRepository = settingsRepository,
            ledgerRepository = ledgerRepository,
            syncTrigger = syncTrigger,
            directionalSync = directionalSync,
            listRepository = listRepository,
            feedRepository = feedRepository,
            folderStatus = settingsFolderStatus,
            counts = settingsCounts,
            namingSummary = { namingPreview.render(it) },
            syncStatus = syncStatus,
            archive = databaseArchive,
            clock = clock,
            version = appVersion,
            build = appBuild,
        )
    }

    fun connect(): ViewModelProvider.Factory =
        factory { ConnectViewModel(loginFlowClient, settingsRepository, syncTrigger, logRepository) }

    fun naming(): ViewModelProvider.Factory = factory { NamingViewModel(settingsRepository, namingSample) }

    fun activity(): ViewModelProvider.Factory = factory {
        ActivityViewModel(
            episodeRepository = episodeRepository,
            listRepository = listRepository,
            feedRepository = feedRepository,
            settingsRepository = settingsRepository,
            connectivityMonitor = connectivityMonitor,
            folderStatus = folderStatus,
            workMonitor = workMonitor,
            syncStatus = syncStatus,
            scheduler = scheduler,
            triageWriter = triageWriter,
            syncNow = { syncTrigger.requestSyncNow() },
        )
    }

    fun errorLog(): ViewModelProvider.Factory = factory {
        ErrorLogViewModel(logRepository, episodeRepository, feedRepository)
    }
}

private inline fun factory(crossinline create: () -> ViewModel): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
