// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** A menu that opens from a button. */
@Composable
fun NextPodMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        content = content,
    )
}

/** @param unavailable why the item cannot be used right now. A grey item that does not say so is a dead end. */
@Composable
fun NextPodMenuItem(text: String, @DrawableRes icon: Int?, onClick: () -> Unit, unavailable: String? = null) {
    DropdownMenuItem(
        text = {
            Column {
                Text(text, style = MaterialTheme.typography.bodyLarge)
                unavailable?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        leadingIcon = icon?.let { { NextPodIcon(it, contentDescription = null) } },
        enabled = unavailable == null,
        onClick = onClick,
    )
}
