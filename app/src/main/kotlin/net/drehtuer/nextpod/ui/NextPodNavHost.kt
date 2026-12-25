// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.Flow
import net.drehtuer.nextpod.feature.episodes.EpisodeDetailEffect
import net.drehtuer.nextpod.feature.episodes.EpisodeDetailSheet
import net.drehtuer.nextpod.feature.episodes.EpisodeDetailViewModel
import net.drehtuer.nextpod.feature.episodes.EpisodeEffect
import net.drehtuer.nextpod.feature.episodes.EpisodeListEffect
import net.drehtuer.nextpod.feature.episodes.EpisodeListEvent
import net.drehtuer.nextpod.feature.episodes.EpisodeListScreen
import net.drehtuer.nextpod.feature.episodes.EpisodeListViewModel
import net.drehtuer.nextpod.feature.episodes.EpisodeUiAction
import net.drehtuer.nextpod.feature.episodes.InboxEvent
import net.drehtuer.nextpod.feature.episodes.InboxViewModel
import net.drehtuer.nextpod.feature.episodes.PodcastListViewModel
import net.drehtuer.nextpod.feature.episodes.SnackbarText
import net.drehtuer.nextpod.feature.episodes.StartActions
import net.drehtuer.nextpod.feature.episodes.StartScreen
import net.drehtuer.nextpod.feature.episodes.StartTarget
import net.drehtuer.nextpod.feature.episodes.StartViewModel

/**
 * All eight of `UI.adoc`'s screens, and every route between them.
 *
 */
@Composable
fun NextPodNavHost(
    factory: EpisodeViewModelFactory,
    actions: HostActions,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val host =
        remember(navController, snackbar, actions) { Host(navController, Messages(snackbar, scope), actions) }
    val returns = appReturns()

    Box(modifier = modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = Routes.START) {
            composable(Routes.START) { StartDestination(factory, host, returns) }
            composable(
                Routes.EPISODES,
                arguments = listOf(navArgument(Routes.ARG_FEED_URL) { type = NavType.StringType }),
            ) { entry ->
                val feedUrl = Uri.decode(entry.arguments?.getString(Routes.ARG_FEED_URL).orEmpty())
                EpisodesDestination(feedUrl, factory, host)
            }
            composable(Routes.SETTINGS) { SettingsDestination(factory, host) }
            // A dialog destination: S5 sits over S4 rather than replacing it (UI.adoc §B9).
            dialog(Routes.CONNECT) { ConnectDestination(factory, host) }
            composable(Routes.NAMING) { NamingDestination(factory, host) }
            composable(Routes.ACTIVITY) { ActivityDestination(factory, host) }
            composable(Routes.ERROR_LOG) { ErrorLogDestination(factory, host) }
            composable(
                Routes.EPISODE_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_EPISODE_KEY) { type = NavType.StringType }),
            ) { entry ->
                val key = Uri.decode(entry.arguments?.getString(Routes.ARG_EPISODE_KEY).orEmpty())
                DetailDestination(key, factory, host)
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = navController.bottomBarHeight()),
        )
    }
}

/**
 * How often the app came back to the front. Observed here, around all screens: the lifecycle of a single
 * destination also starts when the user comes back from another screen, and the inbox must not change then.
 */
@Composable
private fun appReturns(): Int {
    var returns by rememberSaveable { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var wasAway = false
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) wasAway = true
                if (event == Lifecycle.Event.ON_START && wasAway) {
                    wasAway = false
                    returns++
                }
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return returns
}

/** A message must not cover the two decisions of the episode screen, the one screen with a permanent bar. */
@Composable
private fun NavHostController.bottomBarHeight(): Dp {
    val entry by currentBackStackEntryAsState()
    if (entry?.destination?.route != Routes.EPISODE_DETAIL) return 0.dp
    return BOTTOM_BAR_PADDING + with(LocalDensity.current) { BOTTOM_BAR_LABEL.toDp() }
}

private val BOTTOM_BAR_PADDING = 32.dp

/** Two lines, which the labels of the buttons take up with a large font. */
private val BOTTOM_BAR_LABEL = 40.sp

/**
 * What a destination needs from the activity around it: where to go, where to say things, and the
 * two actions only an Activity can perform. Grouped rather than passed as four parameters each
 * time, because every destination takes the same set.
 */
internal data class Host(val navController: NavHostController, val messages: Messages, val actions: HostActions) {
    val onOpenUrl: (String) -> Unit get() = actions.openUrl
    val onChooseFolder: () -> Unit get() = actions.chooseFolder
    val onCreateBackupFile: (String, (String) -> Unit) -> Unit get() = actions.createBackupFile
    val onOpenBackupFile: ((String) -> Unit) -> Unit get() = actions.openBackupFile
}

/**
 * Everything only an `Activity` can do: launch the SAF picker, open a link, reach the clipboard and
 * the share sheet. Grouped because every one of them is the same kind of thing and they always
 * travel together.
 */
data class HostActions(
    val openUrl: (String) -> Unit,
    val chooseFolder: () -> Unit,
    val copy: (String) -> Unit,
    val share: (String) -> Unit,
    /**
     * `CreateDocument`, then the chosen URI back to the caller. A callback rather than a plain
     * launch because, unlike the download folder, the result belongs to a view model rather than to
     * the activity — S4 has to report what happened to the file the user picked.
     */
    val createBackupFile: (suggestedName: String, onPicked: (String) -> Unit) -> Unit,
    val openBackupFile: (onPicked: (String) -> Unit) -> Unit,
)

@Composable
private fun StartDestination(factory: EpisodeViewModelFactory, host: Host, returns: Int) {
    val start = viewModel<StartViewModel>(factory = factory.start())
    val inbox = viewModel<InboxViewModel>(factory = factory.inbox())
    val podcasts = viewModel<PodcastListViewModel>(factory = factory.podcastList())
    val startState by start.state.collectAsStateWithLifecycle()
    val inboxState by inbox.state.collectAsStateWithLifecycle()
    val podcastsState by podcasts.state.collectAsStateWithLifecycle()

    var seenReturns by rememberSaveable { mutableIntStateOf(returns) }
    LaunchedEffect(returns) {
        if (returns != seenReturns) inbox.onEvent(InboxEvent.Reopened)
        seenReturns = returns
    }
    OnEffect(start.messages) { host.messages.show(it.render()) }
    OnEffect(inbox.effect) { effect ->
        host.handle(effect, onUndo = { inbox.onEvent(EpisodeListEvent.UndoRequested) })
    }
    val actions =
        remember(start, inbox, host) {
            StartActions(
                onRefresh = start::refresh,
                onOpen = host::open,
                onOpenPodcast = { host.navController.navigate(Routes.episodes(it)) },
                onInboxEvent = inbox::onEvent,
            )
        }
    StartScreen(startState, inboxState, podcastsState, actions)
}

private fun Host.open(target: StartTarget) = when (target) {
    StartTarget.SETTINGS -> navController.navigate(Routes.SETTINGS)
    StartTarget.CONNECT -> navController.navigate(Routes.CONNECT)
    StartTarget.NAMING -> navController.navigate(Routes.NAMING)
    StartTarget.ACTIVITY -> navController.navigate(Routes.ACTIVITY)
    StartTarget.DOWNLOAD_FOLDER -> onChooseFolder()
}

/** What an episode's row asks for, in the inbox and in a podcast alike. */
private fun Host.handle(effect: EpisodeEffect, onUndo: () -> Unit) = when (effect) {
    is EpisodeListEffect.OpenDetail -> navController.navigate(Routes.episodeDetail(effect.episodeKey))
    is EpisodeListEffect.OpenUrl -> onOpenUrl(effect.url)
    is EpisodeListEffect.CopyLink -> actions.copy(effect.url)
    is EpisodeListEffect.ShowMessage -> messages.show(effect.text.render())
    // The view model still owns the window (UI.adoc §12.3). This only reports a tap, and a tap that
    // arrives after the write finds nothing to undo.
    is EpisodeListEffect.ShowUndo -> messages.offerUndo(effect.undoMessage(), effect.windowMs, onUndo)
    EpisodeListEffect.HideUndo -> messages.hide()
}

@Composable
private fun EpisodesDestination(feedUrl: String, factory: EpisodeViewModelFactory, host: Host) {
    val viewModel = viewModel<EpisodeListViewModel>(factory = factory.episodeList(feedUrl))
    val state by viewModel.state.collectAsStateWithLifecycle()

    OnEffect(viewModel.effect) { effect ->
        when (effect) {
            EpisodeListEffect.NavigateUp -> host.navController.popBackStack()
            EpisodeListEffect.OpenActivity -> host.navController.navigate(Routes.ACTIVITY)
            EpisodeListEffect.OpenErrorLog -> host.navController.navigate(Routes.ERROR_LOG)
            EpisodeListEffect.ResolvePausedQueue -> host.onChooseFolder()
            is EpisodeEffect ->
                host.handle(effect, onUndo = { viewModel.onEvent(EpisodeListEvent.UndoRequested) })
        }
    }
    EpisodeListScreen(state = state, onEvent = viewModel::onEvent)
}

@Composable
private fun DetailDestination(episodeKey: String, factory: EpisodeViewModelFactory, host: Host) {
    val viewModel = viewModel<EpisodeDetailViewModel>(factory = factory.episodeDetail(episodeKey))
    val state by viewModel.state.collectAsStateWithLifecycle()

    OnEffect(viewModel.effect) { effect ->
        when (effect) {
            EpisodeDetailEffect.Close -> host.navController.popBackStack()
            // Not navigation: the sheet stays open behind the browser (UI.adoc §6).
            is EpisodeDetailEffect.OpenUrl -> host.onOpenUrl(effect.url)
            is EpisodeDetailEffect.CopyLink -> host.actions.copy(effect.url)
            EpisodeDetailEffect.OpenErrorLog -> host.navController.navigate(Routes.ERROR_LOG)
            is EpisodeDetailEffect.ShowMessage -> host.messages.show(effect.text.render())
        }
    }
    // An episode pruned while its sheet is open resolves to null — unsubscribing a feed deletes its
    // cached episodes (CLAUDE.md §5). Closing beats rendering a sheet with nothing in it.
    state?.let { EpisodeDetailSheet(state = it, onEvent = viewModel::onEvent) }
}

/**
 * Collects a view model's one-shot effects for as long as the destination is composed.
 *
 * Keyed on the flow rather than on `Unit`: a destination that is popped and re-entered gets a new
 * view model, and re-collecting the old one's channel would deliver its effects to the new screen.
 */
@Composable
internal fun <T> OnEffect(effects: Flow<T>, handle: suspend (T) -> Unit) {
    LaunchedEffect(effects) { effects.collect { handle(it) } }
}

/**
 * What was swiped, and, where the row has left the list, which episode it was.
 *
 * That the write is still five seconds away is the app's business, not the user's (UI.adoc §12.3).
 */
private fun EpisodeListEffect.ShowUndo.undoMessage(): String {
    val name = episodeTitle?.let { if (it.length > MAX_TITLE) it.take(MAX_TITLE).trimEnd() + "…" else it }
    val played = action == EpisodeUiAction.MARK_AS_PLAYED
    return when {
        name == null -> if (played) "Marked as played" else "Queued for download"
        played -> "Marked “$name” as played"
        else -> "Downloading “$name”"
    }
}

/** A message with a long title at a large font would cover the list. */
private const val MAX_TITLE = 60

/**
 * The one place a [SnackbarText] becomes words. Kept out of `:feature:episodes` because the module
 * has no resources of its own; when strings move to `strings.xml`, this is the function that changes.
 */
private fun SnackbarText.render(): String = when (this) {
    is SnackbarText.Queued -> if (count == 1) "Queued 1 episode" else "Queued $count episodes"
    is SnackbarText.BulkApplied -> if (count == 1) "Marked 1 episode as played" else "Marked $count as played"
    is SnackbarText.MarkedUnplayed ->
        if (count == 1) "Marked 1 episode as unplayed" else "Marked $count as unplayed"
    is SnackbarText.AlreadyInFolder -> "Already in your folder: $fileName"
    is SnackbarText.DownloadFailed -> "Download failed: ${cause.name.lowercase().replace('_', ' ')}"
    SnackbarText.LinkCopied -> "Link copied"
    SnackbarText.AlreadyHandled -> "Already handled in another app"
    SnackbarText.Offline -> "No network connection"
    SnackbarText.AlreadyUpToDate -> "Already up to date"
}
