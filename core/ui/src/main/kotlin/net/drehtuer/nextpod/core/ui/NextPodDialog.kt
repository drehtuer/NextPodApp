// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A dialog (`UI.adoc` §17): the question as title, what it means, and the buttons at the bottom right.
 *
 * The text scrolls, so a large font never pushes the buttons off the screen.
 */
@Composable
fun NextPodDialog(
    title: String,
    dismiss: DialogAction,
    confirm: DialogAction?,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit = dismiss.onClick,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        },
        confirmButton = { confirm?.let { ActionButton(it) } },
        dismissButton = { ActionButton(dismiss) },
    )
}

@Composable
private fun ActionButton(action: DialogAction) {
    PlainButton(
        text = action.label,
        onClick = action.onClick,
        color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

/** What the user has to know before the buttons. */
@Composable
fun DialogText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

/** What is good to know as well. */
@Composable
fun DialogNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
