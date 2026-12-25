// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.ui.MaxContentWidth
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodTopBar
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowPadding

/**
 * S6 (`UI.adoc` §9). Two fields, the placeholder chips the engine actually knows, and a live
 * preview that calls the same `resolve()` a download does.
 *
 * Existing files are never renamed, and the screen says so — a template change applies to what
 * arrives next, not retroactively.
 */
@Composable
fun NamingScreen(
    state: NamingUiState,
    onEvent: (NamingEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NextPodTopBar(title = "File names", onBack = onBack) {
                PlainButton("Reset", { onEvent(NamingEvent.ResetToDefault) })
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
                    .padding(RowPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TemplateFields(state, onEvent)
                PreviewCard(state.previews)
                Note("New names apply to new downloads. Files you already have are never renamed.")
                // Its absence from the placeholders is deliberate but was reported as confusing: the
                // preview grows a ".mp3" from nowhere. Say where it comes from (CLAUDE.md §6).
                Note("The file extension, such as .mp3 or .opus, is added automatically.")
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun NamingUiState.errorFor(field: NamingField): String? =
    (validation as? NamingUiState.Validation.Invalid)?.takeIf { it.field == field }?.reason

internal val PreviewCase.label: String
    get() =
        when (this) {
            PreviewCase.RECENT_EPISODE -> "Newest episode"
            PreviewCase.MISSING_DATE -> "Episode without a date"
            PreviewCase.OVERLONG_TITLE -> "A very long title"
            PreviewCase.ILLEGAL_CHARACTERS -> "A title with special characters"
        }

/**
 * The two fields, and the chips that insert into whichever one has focus.
 *
 * The caret lives here, in [TextFieldValue] state, rather than being reconstructed from the view
 * model's `String` on every keystroke — that reconstruction is what used to throw it to position 0.
 * See [insertAtCursor] and [syncedFromState].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateFields(state: NamingUiState, onEvent: (NamingEvent) -> Unit) {
    var folder by remember { mutableStateOf(TextFieldValue(state.folderTemplate)) }
    var file by remember { mutableStateOf(TextFieldValue(state.fileTemplate)) }
    // Which field a chip lands in. Defaults to the file template, which is the one people edit.
    var focused by remember { mutableStateOf(NamingField.FILE) }

    folder = syncedFromState(folder, state.folderTemplate)
    file = syncedFromState(file, state.fileTemplate)

    OutlinedTextField(
        value = folder,
        onValueChange = {
            folder = it
            onEvent(NamingEvent.FolderTemplateChanged(it.text))
        },
        label = { Text("Folder") },
        singleLine = true,
        isError = state.errorFor(NamingField.FOLDER) != null,
        supportingText = state.errorFor(NamingField.FOLDER)?.let { { Text(it) } },
        modifier =
        Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) focused = NamingField.FOLDER },
    )
    OutlinedTextField(
        value = file,
        onValueChange = {
            file = it
            onEvent(NamingEvent.FileTemplateChanged(it.text))
        },
        label = { Text("File") },
        singleLine = true,
        isError = state.errorFor(NamingField.FILE) != null,
        supportingText = state.errorFor(NamingField.FILE)?.let { { Text(it) } },
        modifier =
        Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) focused = NamingField.FILE },
    )

    PlaceholderChips(state.placeholders) { placeholder ->
        // Into the field the user is actually editing, at the caret — not appended to the end of
        // the file template regardless of focus, as it used to be.
        when (focused) {
            NamingField.FOLDER -> {
                folder = insertAtCursor(folder, placeholder)
                onEvent(NamingEvent.FolderTemplateChanged(folder.text))
            }
            NamingField.FILE -> {
                file = insertAtCursor(file, placeholder)
                onEvent(NamingEvent.FileTemplateChanged(file.text))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceholderChips(placeholders: List<String>, onInsert: (String) -> Unit) {
    Column {
        Text(
            "Tap to insert",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            placeholders.forEach { placeholder ->
                AssistChip(
                    onClick = { onInsert(placeholder) },
                    label = { Text(placeholder) },
                    colors =
                    AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    border =
                    AssistChipDefaults.assistChipBorder(
                        enabled = true,
                        borderColor = MaterialTheme.colorScheme.outline,
                    ),
                )
            }
        }
    }
}

/** One real episode and three synthetic worst cases, all resolved by the engine (`UI.adoc` §9). */
@Composable
private fun PreviewCard(previews: List<NamingPreviewLine>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(RowPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            previews.forEach { PreviewRow(it) }
        }
    }
}

@Composable
private fun PreviewRow(line: NamingPreviewLine) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NextPodIcon(
            if (line.case == PreviewCase.MISSING_DATE) NextPodIcons.Waiting else NextPodIcons.Audio,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            Text(line.resolved, style = MaterialTheme.typography.bodyMedium)
            Text(
                line.case.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
