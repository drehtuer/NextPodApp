// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.errorlog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import net.drehtuer.nextpod.core.model.port.LogCategory
import net.drehtuer.nextpod.core.model.port.LogEntry
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.EmptyState
import net.drehtuer.nextpod.core.ui.FilterRow
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIconButton
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.TextButtonInset

/**
 * S8 — the error log (`UI.adoc` §11).
 *
 * Read-only and device-local. Every entry leads with a **plain-language sentence**; the technical
 * half is collapsed behind *Details* and is what gets pasted into a bug report.
 */
@Composable
fun ErrorLogScreen(
    state: ErrorLogUiState,
    onEvent: (ErrorLogEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NextPodTopBar(title = "Error log", onBack = onBack) {
                // Disabled, not hidden, when the log is empty — the affordance stays where the
                // user learned it (UI.adoc §11).
                val any = state.canClear
                NextPodIconButton(
                    NextPodIcons.Copy,
                    "Copy all",
                    { onEvent(ErrorLogEvent.CopyAllClicked) },
                    enabled = any,
                )
                NextPodIconButton(NextPodIcons.Share, "Share", { onEvent(ErrorLogEvent.ShareClicked) }, enabled = any)
                NextPodIconButton(NextPodIcons.Clear, "Clear", { onEvent(ErrorLogEvent.ClearRequested) }, enabled = any)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = MaxContentWidth)) {
                FilterRow(FILTERS, state.filter, { it?.label ?: "All" }) { onEvent(ErrorLogEvent.FilterChanged(it)) }
                if (state.entries.isEmpty()) {
                    EmptyState(NextPodIcons.AllDone, "Nothing has failed.", detail = KEPT)
                } else {
                    Entries(state, onEvent, EntryTime(zone, now))
                }
            }
        }
    }

    if (state.pendingClear) ClearConfirmationDialog(state.entries.size, onEvent)
}

/** `null` is *All*. */
private val FILTERS: List<LogCategory?> = listOf<LogCategory?>(null) + LogCategory.entries

private const val KEPT = "The last 200 entries. Nothing leaves this phone."

internal val LogCategory.label: String
    get() =
        when (this) {
            LogCategory.AUTH -> "Account"
            else -> name.lowercase().replaceFirstChar { it.uppercase() }
        }

@Composable
private fun Entries(state: ErrorLogUiState, onEvent: (ErrorLogEvent) -> Unit, time: EntryTime) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(state.entries, key = { it.id }) { entry ->
            EntryRow(entry, state.sources[entry.id], entry.id in state.expanded, onEvent, time)
            RowDivider(Modifier.padding(horizontal = RowPadding))
        }
        item {
            Text(
                KEPT,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(RowPadding),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryRow(
    entry: LogEntry,
    source: String?,
    isExpanded: Boolean,
    onEvent: (ErrorLogEvent) -> Unit,
    time: EntryTime,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable { onEvent(ErrorLogEvent.EntryClicked(entry.id)) }
            .padding(horizontal = RowPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
    ) {
        // The icon is the only place that names the category, so it needs its word for a screen reader.
        NextPodIcon(entry.category.icon, contentDescription = entry.category.label)
        Column(Modifier.weight(1f)) {
            // The plain sentence first: it is what the user reads (UI.adoc §11).
            Text(entry.message, style = MaterialTheme.typography.titleMedium)
            Detail(listOfNotNull(time.last(entry), source).joinToString(" · "))
            time.repeated(entry)?.let { Detail(it) }
            if (isExpanded) entry.detail?.let { TechnicalDetail(it) }
            FlowRow(Modifier.offset(x = -TextButtonInset)) {
                if (entry.detail != null) {
                    PlainButton(
                        if (isExpanded) "Hide details" else "Details",
                        { onEvent(ErrorLogEvent.DetailToggled(entry.id)) },
                    )
                }
                if (entry.category == LogCategory.AUTH) {
                    PlainButton("Open settings", { onEvent(ErrorLogEvent.SettingsClicked) })
                }
            }
        }
    }
}

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TechnicalDetail(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(12.dp),
        )
    }
}

internal val LogCategory.icon: Int
    get() =
        when (this) {
            LogCategory.DOWNLOAD -> NextPodIcons.Download
            LogCategory.FEED -> NextPodIcons.Feed
            LogCategory.SYNC, LogCategory.AUTH -> NextPodIcons.SyncFailed
            LogCategory.STORAGE -> NextPodIcons.Warning
        }

/** Absolute and local: a relative time is useless when correlating with a server log. */
internal class EntryTime(private val zone: ZoneId, now: Instant) {
    private val today = now.atZone(zone).toLocalDate()

    /** When it happened last. The day is left out for today. */
    fun last(entry: LogEntry): String {
        val at = Instant.ofEpochMilli(entry.at).atZone(zone)
        return (if (at.toLocalDate() == today) TIME else DAY_AND_TIME).format(at)
    }

    /** Only when it did happen more than once — a single occurrence has no range worth printing. */
    fun repeated(entry: LogEntry): String? {
        if (entry.occurrences <= 1) return null
        val first = Instant.ofEpochMilli(entry.firstSeenAt).atZone(zone)
        return "${entry.occurrences} times since ${DAY_AND_TIME.format(first)}"
    }

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val DAY_AND_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH:mm")
    }
}

/**
 * Clearing always confirms (`UI.adoc` §11): the dialog names the count and says the log is
 * device-local, because there is no copy anywhere else and this is not undoable.
 */
@Composable
private fun ClearConfirmationDialog(count: Int, onEvent: (ErrorLogEvent) -> Unit) {
    NextPodDialog(
        title = if (count == 1) "Clear 1 log entry?" else "Clear all $count log entries?",
        dismiss = DialogAction("Cancel") { onEvent(ErrorLogEvent.ClearCancelled) },
        confirm = DialogAction("Clear", destructive = true) { onEvent(ErrorLogEvent.ClearConfirmed) },
    ) {
        DialogText("The log is only on this phone. There is no copy anywhere else, and this can't be undone.")
    }
}
