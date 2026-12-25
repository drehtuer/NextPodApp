// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import net.drehtuer.nextpod.core.ui.CountPill
import net.drehtuer.nextpod.core.ui.LogoGap
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodMark
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.PlaceholderRows
import net.drehtuer.nextpod.core.ui.listGutterPadding

/**
 * The start screen: the inbox and the podcasts as two tabs (`UI.adoc` §4).
 *
 * Both tabs are one destination, so the system's back closes the app from either. Which tab is open and
 * where each list stands are saved, so that the user comes back from a podcast to where they were.
 */
@Composable
fun StartScreen(
    start: StartUiState,
    inbox: InboxUiState,
    podcasts: PodcastListUiState,
    actions: StartActions,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
) {
    var tab by rememberSaveable { mutableStateOf(StartTab.INBOX) }
    val connected = start.stage != StartStage.NOT_CONNECTED
    // Nothing can be selected while another tab or the welcome is shown.
    val selection = inbox.selection.takeIf { connected && tab == StartTab.INBOX }
    Scaffold(
        modifier = modifier,
        topBar = {
            if (selection != null) {
                SelectionAppBar(selection.keys.size, actions.onInboxEvent)
            } else {
                Column {
                    StartAppBar(start, connected, actions.onOpen)
                    if (connected) StartTabs(tab, inbox.undecidedCount ?: 0) { tab = it }
                }
            }
        },
        bottomBar = { selection?.let { SelectionBottomBar(it, actions.onInboxEvent) } },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (connected) {
                val dates = DateContext(zone, now.atZone(zone).year)
                StartLists(tab, start, inbox, podcasts, actions, dates, now, onShowPodcasts = {
                    tab = StartTab.PODCASTS
                })
            } else {
                Welcome(onConnect = { actions.onOpen(StartTarget.CONNECT) }, Modifier.widthIn(max = MaxContentWidth))
            }
        }
    }
    inbox.confirmation?.let { InboxConfirmationDialog(it, actions.onInboxEvent) }
}

@Composable
private fun StartAppBar(state: StartUiState, connected: Boolean, onOpen: (StartTarget) -> Unit) {
    NextPodTopBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LogoGap)) {
                // null: the word "NextPod" is right there. Describing the mark too reads the name twice.
                NextPodMark(contentDescription = null)
                Text("NextPod")
            }
        },
    ) {
        if (connected) {
            NextPodIconButton(
                icon = NextPodIcons.Activity,
                label =
                when {
                    state.loginRejected -> "Activity, sync problem"
                    state.downloadsRunning -> "Activity, downloads running"
                    else -> "Activity"
                },
                onClick = { onOpen(StartTarget.ACTIVITY) },
                badge = state.loginRejected || state.downloadsRunning,
            )
        }
        NextPodIconButton(NextPodIcons.Settings, "Settings", onClick = { onOpen(StartTarget.SETTINGS) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartTabs(selected: StartTab, undecided: Int, onSelect: (StartTab) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = MaterialTheme.colorScheme.surface,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
    ) {
        StartTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(tab.title)
                        if (tab == StartTab.INBOX && undecided > 0) CountPill(undecided, episodesToDecide(undecided))
                    }
                },
            )
        }
    }
}

/** Both list states are kept here, outside the tab that is shown, so that switching does not lose a position. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartLists(
    tab: StartTab,
    start: StartUiState,
    inbox: InboxUiState,
    podcasts: PodcastListUiState,
    actions: StartActions,
    dates: DateContext,
    now: Instant,
    onShowPodcasts: () -> Unit,
) {
    val inboxPosition = rememberLazyListState()
    val podcastsPosition = rememberLazyListState()
    val notices: @Composable () -> Unit = { StartNotices(start, now, actions.onOpen) }
    PullToRefreshBox(
        isRefreshing = start.isRefreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxSize(),
    ) {
        val episodes = inbox.content as? InboxUiState.Content.Episodes
        val rows = podcasts.podcasts?.takeIf { it.isNotEmpty() }
        when {
            tab == StartTab.INBOX && episodes != null ->
                InboxRows(episodes, inbox, inboxPosition, dates, actions.onInboxEvent, notices)
            tab == StartTab.PODCASTS && rows != null ->
                PodcastRows(rows, podcastsPosition, now, actions.onOpenPodcast, notices)
            else ->
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(listGutterPadding())) { notices() }
                    val loading =
                        start.stage == StartStage.LOADING ||
                            if (tab == StartTab.INBOX) {
                                inbox.content == InboxUiState.Content.Loading
                            } else {
                                podcasts.podcasts == null
                            }
                    if (loading) {
                        PlaceholderRows("Loading ${tab.title}")
                    } else {
                        NothingListed(start.stage, actions.onRefresh, onShowPodcasts)
                    }
                }
        }
    }
}
