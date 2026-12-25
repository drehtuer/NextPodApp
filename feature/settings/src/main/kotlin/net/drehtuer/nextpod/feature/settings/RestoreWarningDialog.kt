// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.runtime.Composable
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogNote
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.NextPodDialog

/**
 * Shown **before** the file picker, not after: the warning is about what a restore does at all, and
 * nothing in it depends on which file gets chosen.
 *
 * This follows the same principle as [BulkPreviewDialog] (`decisions/0013`) — a destructive,
 * non-undoable operation says in words what it will do before it does it. What is at stake here is
 * the ledger: everything else on the device can be rebuilt from Nextcloud and the feeds, but "which
 * episodes have I already handled" is the app's own memory.
 *
 * The last line is the genuinely reassuring part and is true rather than soothing: the action log on
 * the server is untouched by a restore, and because the restored `SyncState` carries the archive's
 * older `since` cursor, the next sync pulls everything that happened after the backup and folds it
 * back in.
 */
@Composable
internal fun RestoreWarningDialog(onEvent: (SettingsEvent) -> Unit) {
    NextPodDialog(
        title = "Replace everything with a backup?",
        dismiss = DialogAction("Cancel") { onEvent(SettingsEvent.RestoreCancelled) },
        confirm =
        DialogAction("Choose backup", destructive = true) { onEvent(SettingsEvent.RestoreConfirmed) },
    ) {
        DialogText(
            "The podcasts, episodes and decisions on this phone are replaced by those in the backup. " +
                "This can't be undone.",
        )
        DialogNote("Nextcloud is not changed. The next sync brings back what happened after the backup.")
    }
}
