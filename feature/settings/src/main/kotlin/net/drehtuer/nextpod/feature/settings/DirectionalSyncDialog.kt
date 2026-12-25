// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.runtime.Composable
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.NextPodDialog

/**
 * The confirmation both directional passes go through (`decisions/0025`).
 *
 * **The push names its count**, because it writes to a shared, append-only log that other clients act
 * on and that the API cannot retract — the same safeguard every bulk write in this app carries
 * (`decisions/0013`).
 *
 * **The pull names none**, and that is a deliberate limitation rather than an oversight. The number
 * worth showing would be *how many of these change anything here*, which is only knowable after
 * fetching the log — and a view model does not touch the network (`UI.adoc` §B0.3). Saying what
 * the operation can and cannot do is the honest substitute, and it is a shorter promise than the
 * push's: the pull only ever marks episodes handled.
 */
@Composable
internal fun DirectionalSyncDialog(confirmation: DirectionalSyncConfirmation, onEvent: (SettingsEvent) -> Unit) {
    val pull = confirmation.direction == SyncDirection.PULL
    val decisions = if (confirmation.pushableCount == 1) "1 decision" else "${confirmation.pushableCount} decisions"
    NextPodDialog(
        title = if (pull) "Apply Nextcloud's state here?" else "Send $decisions to Nextcloud?",
        dismiss = DialogAction("Cancel") { onEvent(SettingsEvent.DirectionalSyncCancelled) },
        confirm =
        DialogAction(if (pull) "Apply" else "Send") { onEvent(SettingsEvent.DirectionalSyncConfirmed) },
    ) {
        if (pull) {
            DialogText("Episodes that are played in Nextcloud are marked as played here.")
            DialogText(
                "Nothing is unmarked, nothing is downloaded, and the decisions you made on this phone stay.",
            )
        } else {
            DialogText("Every decision made on this phone is sent again, also those Nextcloud already has.")
            DialogText("Your other apps will see them. This can't be undone.")
        }
    }
}
