// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import net.drehtuer.nextpod.core.model.port.BulkScope
import net.drehtuer.nextpod.core.model.port.BulkScopeKind
import net.drehtuer.nextpod.core.model.port.OlderThan
import net.drehtuer.nextpod.core.model.port.SwipeAction
import net.drehtuer.nextpod.core.model.port.SwipeDirection
import net.drehtuer.nextpod.core.model.port.ThemePreference
import net.drehtuer.nextpod.core.ui.LocalSyncColors
import net.drehtuer.nextpod.core.ui.LogoGap
import net.drehtuer.nextpod.core.ui.MainButton
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.MinTouchTarget
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodLockup
import net.drehtuer.nextpod.core.ui.NextPodMenu
import net.drehtuer.nextpod.core.ui.NextPodMenuItem
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.SideButton
import net.drehtuer.nextpod.core.ui.syncSummary

/**
 * S4 — settings (`UI.adoc` §7). A plain scrolling list of grouped rows, reached from S1's gear.
 *
 * **No Save button**: every control commits on change, so this renders [state] and emits [onEvent]
 * with nothing held locally. The one thing that does not commit immediately is the bulk *mark as
 * played*, which opens a preview first — see [BulkPreviewDialog].
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NextPodTopBar(title = "Settings", onBack = onBack) {
                if (state.nextcloud.isConnected) AccountMenu(onEvent)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = RowPadding),
            ) {
                NextcloudGroup(state.nextcloud, now, state.directionalSyncBusy, onEvent)
                DownloadsGroup(state, onEvent)
                DecidingGroup(state, onEvent)
                AppearanceGroup(state.theme, onEvent)
                BackupGroup(state, onEvent)
                HelpGroup(state, onEvent)
            }
        }
    }

    state.pendingBulk?.let { BulkPreviewDialog(it, onEvent) }
    if (state.restoreConfirmationVisible) RestoreWarningDialog(onEvent)
    state.pendingDirectionalSync?.let { DirectionalSyncDialog(it, onEvent) }
}

/** Behind the menu, because it is rarely wanted and sits badly next to the button that changes the address. */
@Composable
private fun AccountMenu(onEvent: (SettingsEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    NextPodIconButton(NextPodIcons.Overflow, "More actions", onClick = { open = true })
    NextPodMenu(expanded = open, onDismiss = { open = false }) {
        NextPodMenuItem(
            "Disconnect",
            icon = null,
            onClick = {
                open = false
                onEvent(SettingsEvent.DisconnectClicked)
            },
        )
    }
}

@Composable
private fun NextcloudGroup(
    nextcloud: NextcloudUi,
    now: Instant,
    directionalSyncBusy: Boolean,
    onEvent: (SettingsEvent) -> Unit,
) {
    GroupHeader("Nextcloud", first = true)
    if (!nextcloud.isConnected) {
        SettingsRow("Not connected", "NextPod follows the podcasts in your Nextcloud.", onClick = null)
        MainButton("Connect Nextcloud", { onEvent(SettingsEvent.ConnectClicked) }, ButtonPlace)
        return
    }
    SettingsRow(nextcloud.instanceUrl.orEmpty().withoutScheme(), nextcloud.accountLine(), onClick = null)
    val sync = syncSummary(nextcloud.lastSync, nextcloud.outboxDepth, now)
    SettingsRow(sync.title, sync.detail, onClick = { onEvent(SettingsEvent.LastSyncClicked) }) {
        SyncIcon(nextcloud)
    }
    // The two directional passes sit under the last sync, which already answers "when did this
    // happen" — so "make it happen, in this direction" belongs beside it (`UI.adoc` §7).
    // Absent entirely when no account is connected, rather than disabled: there is nothing to
    // apply and nowhere to send.
    SettingsRow(
        title = "Apply Nextcloud's state here",
        detail = "Marks episodes as played here if they are played in Nextcloud. Nothing is unmarked.",
        enabled = !directionalSyncBusy,
        onClick = { onEvent(SettingsEvent.DirectionalSyncRequested(SyncDirection.PULL)) },
    )
    SettingsRow(
        title = "Send this device's state to Nextcloud",
        detail = "Sends every decision made here again.",
        enabled = !directionalSyncBusy,
        onClick = { onEvent(SettingsEvent.DirectionalSyncRequested(SyncDirection.PUSH)) },
    )
    SideButton("Change Nextcloud", { onEvent(SettingsEvent.ConnectClicked) }, ButtonPlace)
}

private val ButtonPlace = Modifier.padding(horizontal = RowPadding).padding(bottom = 8.dp)

@Composable
private fun SyncIcon(nextcloud: NextcloudUi) {
    when {
        nextcloud.lastSync.problem != null ->
            NextPodIcon(NextPodIcons.SyncFailed, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        nextcloud.outboxDepth > 0 ->
            NextPodIcon(NextPodIcons.Waiting, contentDescription = null, tint = LocalSyncColors.current.offline)
        nextcloud.lastSync.succeededAt != null ->
            NextPodIcon(NextPodIcons.HandledRemotely, contentDescription = null, tint = LocalSyncColors.current.ok)
    }
}

/** Without the day when it is not known. The app does not store it yet. */
internal fun NextcloudUi.accountLine(zone: ZoneId = ZoneId.systemDefault()): String? {
    val since = connectedAt?.let { "connected ${DAY.withZone(zone).format(it)}" }
    return listOfNotNull(loginName, since).joinToString(" · ").ifEmpty { null }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
private fun DownloadsGroup(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    GroupHeader("Downloads")
    SettingsRow(
        title = "Download folder",
        // A revoked grant says so in words: re-picking the folder that just failed is the mistake
        // this wording prevents (CLAUDE.md §11).
        detail =
        when (state.downloadFolder.state) {
            FolderState.NOT_CHOSEN -> "Not chosen"
            FolderState.REVOKED -> "Not available. Choose it again."
            FolderState.GRANTED -> state.downloadFolder.label
        },
        isWarning = state.downloadFolder.state == FolderState.REVOKED,
        onClick = { onEvent(SettingsEvent.ChooseFolderClicked) },
    )
    SettingsRow(
        title = "File names",
        detail = state.namingSummary,
        onClick = { onEvent(SettingsEvent.NamingClicked) },
    )
    SwitchRow(
        // Named as a constraint, not a rule, so it cannot be mistaken for auto-download (§7).
        title = "Download over mobile data",
        detail =
        if (state.allowMobileData) "On: downloads also use mobile data" else "Off: downloads wait for Wi-Fi",
        checked = state.allowMobileData,
        onChange = { onEvent(SettingsEvent.MobileDataChanged(it)) },
    )
}

@Composable
private fun DecidingGroup(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    GroupHeader("Deciding")
    SwipeRow("Swipe right", SwipeDirection.RIGHT, state.swipeMapping.right, onEvent)
    SwipeRow("Swipe left", SwipeDirection.LEFT, state.swipeMapping.left, onEvent)

    ChoiceRow(
        title = "Mark old episodes as played",
        detail = "Older than",
        options = OlderThan.entries,
        selected = state.markOldOlderThan,
        label = { it.label },
        onSelect = { onEvent(SettingsEvent.OlderThanChanged(it)) },
    )
    SideButton(
        "Preview",
        { onEvent(SettingsEvent.BulkPreviewRequested(BulkScope(kind = BulkScopeKind.OLDER_THAN))) },
        ButtonPlace,
        enabled = state.markOldOlderThan != OlderThan.OFF,
    )
    SettingsRow(
        title = "Mark all episodes as played",
        detail = "Every undecided episode of every podcast",
        onClick = null,
    )
    SideButton(
        "Preview all",
        { onEvent(SettingsEvent.BulkPreviewRequested(BulkScope(kind = BulkScopeKind.ALL_UNDECIDED))) },
        ButtonPlace,
    )
}

internal val OlderThan.label: String
    get() =
        when (this) {
            OlderThan.OFF -> "Off"
            OlderThan.MONTH_1 -> "1 month"
            OlderThan.MONTH_3 -> "3 months"
            OlderThan.MONTH_6 -> "6 months"
            OlderThan.YEAR_1 -> "1 year"
        }

@Composable
private fun SwipeRow(
    title: String,
    direction: SwipeDirection,
    selected: SwipeAction,
    onEvent: (SettingsEvent) -> Unit,
) {
    ChoiceRow(title, SwipeAction.entries, selected, { it.label }) {
        onEvent(SettingsEvent.SwipeChanged(direction, it))
    }
}

internal val SwipeAction.label: String
    get() =
        when (this) {
            SwipeAction.DOWNLOAD -> "Download"
            SwipeAction.MARK_AS_PLAYED -> "Mark as played"
            SwipeAction.NONE -> "Nothing"
        }

@Composable
private fun AppearanceGroup(theme: ThemePreference, onEvent: (SettingsEvent) -> Unit) {
    GroupHeader("Appearance")
    val options = ThemePreference.entries
    SingleChoiceSegmentedButtonRow(ButtonPlace.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == theme,
                onClick = { onEvent(SettingsEvent.ThemeChanged(option)) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors =
                SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    activeBorderColor = MaterialTheme.colorScheme.outline,
                    inactiveContainerColor = MaterialTheme.colorScheme.surface,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    inactiveBorderColor = MaterialTheme.colorScheme.outline,
                ),
                icon = {},
                label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) },
            )
        }
    }
}

/**
 * Backup and restore of the local database (`UI.adoc` §7).
 *
 * Most of the database can be rebuilt — feeds come from Nextcloud, episodes from the RSS — but the
 * ledger is the app's own memory of what has been handled, and the parts of it Nextcloud never sees
 * (`DOWNLOAD` actions, which the server discards, and anything still in the outbox) exist on this phone
 * and nowhere else.
 */
@Composable
private fun BackupGroup(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    GroupHeader("Backup")
    SettingsRow(
        title = "Export database",
        detail = "Podcasts, episodes and decisions as a zip file",
        enabled = !state.archiveBusy,
        onClick = { onEvent(SettingsEvent.ExportDatabaseClicked) },
    )
    // A restore is refused until Nextcloud is connected, by the author's rule. The reason is
    // sequencing: the archive deliberately carries no credentials, so restoring first leaves the
    // ledger sitting behind a "not configured" screen that shows none of it — which is exactly how
    // it read on the Pixel 5. Connecting first means the restored ledger lands somewhere that can
    // display it, and the very next sync reconciles it against the server.
    val restorable = state.nextcloud.isConnected
    SettingsRow(
        title = "Restore a backup",
        detail = if (restorable) "Also reads backups of Podsilo" else "Connect Nextcloud first",
        enabled = restorable && !state.archiveBusy,
        onClick = { onEvent(SettingsEvent.RestoreDatabaseClicked) },
    )
}

/** The error log, the source, and which build this is. */
@Composable
private fun HelpGroup(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    GroupHeader("Help")
    SettingsRow(
        title = "Error log",
        detail = if (state.errorLogCount == 1) "1 entry" else "${state.errorLogCount} entries",
        onClick = { onEvent(SettingsEvent.ErrorLogClicked) },
    )
    // The source is the licence in practice: GPL-3.0 means little without somewhere to get the code.
    SettingsRow(
        title = "Source code",
        detail = NEXTPOD_REPOSITORY_URL.withoutScheme(),
        opens = NextPodIcons.LeavesApp,
        onClick = { onEvent(SettingsEvent.SourceCodeClicked) },
    )
    // `UI.adoc` §C4.3: the horizontal lockup, flush left on the surface ground, no card and no frame.
    NextPodLockup(modifier = Modifier.padding(horizontal = RowPadding, vertical = LogoGap))
    SettingsRow(title = "Version ${state.version}", detail = "GPL-3.0-or-later", onClick = null)
    // Build number, timestamp and commit. `versionName` alone cannot answer "is this the build I
    // just installed?", which is the question actually being asked of this screen during testing —
    // 0.1.0 stays 0.1.0 across every sideload of the day.
    SettingsRow(title = "Build", detail = state.build, onClick = null)
}
