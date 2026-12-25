// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import net.drehtuer.nextpod.core.ui.DialogAction
import net.drehtuer.nextpod.core.ui.DialogNote
import net.drehtuer.nextpod.core.ui.DialogText
import net.drehtuer.nextpod.core.ui.NextPodDialog
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.StateIconSize

/**
 * S5 (`UI.adoc` §8). One field, and **no password anywhere** — the whole point of Login Flow v2
 * is that the user signs in on their own Nextcloud, in a browser, and the app only ever holds the
 * app password that comes back.
 */
@Composable
fun ConnectDialog(state: ConnectUiState, onEvent: (ConnectEvent) -> Unit, modifier: Modifier = Modifier) {
    // The poll's on/off switch (`decisions/0020`). `ON_START`/`ON_STOP` rather than
    // resume/pause: the browser covering us is a stop, and a system dialog or the notification
    // shade is only a pause — pausing on those would drop the poll for a shade pull-down.
    //
    // The dialog is the right place for this. The view model must not observe a lifecycle, and the
    // activity does not know whether this dialog is on screen.
    LifecycleStartEffect(onEvent) {
        onEvent(ConnectEvent.ForegroundChanged(inForeground = true))
        onStopOrDispose { onEvent(ConnectEvent.ForegroundChanged(inForeground = false)) }
    }

    val confirming = state.confirming
    NextPodDialog(
        modifier = modifier,
        title =
        when {
            confirming != null -> "Connect as ${confirming.loginName}?"
            state.isChangingExisting -> "Change Nextcloud"
            else -> "Connect Nextcloud"
        },
        // Not dismissable from outside while a request is in flight (§8).
        onDismissRequest = { if (!state.isBusy) onEvent(ConnectEvent.Cancel) },
        dismiss =
        if (confirming != null) {
            DialogAction("Use another account") { onEvent(ConnectEvent.RejectAccount) }
        } else {
            // Stays enabled while busy — it is what aborts the poll.
            DialogAction("Cancel") { onEvent(ConnectEvent.Cancel) }
        },
        confirm = state.confirmAction(onEvent),
    ) {
        val waitingFor = state.busyLabel
        when {
            confirming != null -> AccountConfirmation()
            waitingFor != null -> Busy(waitingFor)
            else -> AddressForm(state, onEvent)
        }
    }
}

private fun ConnectUiState.confirmAction(onEvent: (ConnectEvent) -> Unit): DialogAction? = when (phase) {
    ConnectUiState.Phase.Editing -> DialogAction("Continue") { onEvent(ConnectEvent.Submit) }
    ConnectUiState.Phase.AwaitingAuthorization ->
        DialogAction("Open browser again") { onEvent(ConnectEvent.BrowserAgain) }
    is ConnectUiState.Phase.ConfirmingAccount -> DialogAction("Connect") { onEvent(ConnectEvent.ConfirmAccount) }
    // A request of a second or two. Cancel is all there is to do.
    ConnectUiState.Phase.RequestingFlow, ConnectUiState.Phase.VerifyingGpodderSync -> null
}

/**
 * Why an account the user never picked can turn up, and what to do about it.
 *
 * The name itself is in the dialog title, where it is the question being asked rather than a detail
 * inside a paragraph. What is left here is the part that is genuinely surprising: the account came
 * from the *browser's* session, so retrying without logging out returns the same one.
 */
@Composable
private fun AccountConfirmation() {
    DialogText(
        "This is the account your browser was signed in to. Nextcloud offers no choice here, so check the name.",
    )
    DialogNote("NextPod will mark episodes as downloaded and played in this account.")
}

@Composable
private fun Busy(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // The sentence beside it says what is awaited; "in progress" on its own says nothing.
        CircularProgressIndicator(Modifier.size(24.dp).clearAndSetSemantics {})
        DialogText(label)
    }
}

/** `null` while editing. Each phase says what it is waiting for rather than showing a bare spinner. */
internal val ConnectUiState.busyLabel: String?
    get() =
        when (phase) {
            ConnectUiState.Phase.Editing -> null
            ConnectUiState.Phase.RequestingFlow -> "Contacting the server…"
            ConnectUiState.Phase.AwaitingAuthorization -> "Grant access in your browser, then come back here."
            ConnectUiState.Phase.VerifyingGpodderSync -> "Checking for GPodder Sync…"
            // Not busy — it is waiting for the user, and the dialog shows the account instead.
            is ConnectUiState.Phase.ConfirmingAccount -> null
        }

/** Plain language, one sentence, never a stack trace — the table in `UI.adoc` §8. */
internal val ConnectError.message: String
    get() =
        when (this) {
            // Names the character, and shows the shape it should have. A generic "invalid address"
            // would be true and useless: the whole point is that a space is invisible in a URL.
            ConnectError.ADDRESS_HAS_SPACE ->
                "Addresses can't contain spaces. Try cloud.example.org."
            ConnectError.ADDRESS_INVALID ->
                "That doesn't look like a server address. It should read like cloud.example.org."
            ConnectError.UNREACHABLE -> "Can't reach that address. Check the spelling and your network."
            // Names the likeliest cause, because it is one the user can act on by waiting. Nextcloud
            // slows repeated authorization attempts down deliberately, and the old wording sent
            // people to re-check an address that was never wrong.
            // Names the *server's* configuration, because that is where the fix is. The address the
            // user typed is https and works; it is the URL Nextcloud reports for itself that is
            // http, and no amount of retyping here changes it.
            ConnectError.CLEARTEXT_BLOCKED ->
                "This Nextcloud reports its own address as unencrypted http://, which Android " +
                    "blocks. Set 'overwriteprotocol' => 'https' in the server's config.php."
            ConnectError.TIMED_OUT ->
                "The server didn't answer in time. Nextcloud slows down repeated login attempts — " +
                    "wait a minute and try again."
            ConnectError.TLS -> "The server's certificate isn't trusted."
            ConnectError.NOT_NEXTCLOUD -> "This doesn't look like a Nextcloud server."
            ConnectError.NO_GPODDERSYNC -> "This Nextcloud doesn't have the GPodder Sync app installed."
            ConnectError.UNAUTHORIZED -> "Authorization was refused. Try again."
            ConnectError.ABANDONED -> "Authorization wasn't completed."
        }

/** The field and everything under it. */
@Composable
private fun AddressForm(state: ConnectUiState, onEvent: (ConnectEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.host,
            onValueChange = { onEvent(ConnectEvent.HostChanged(it)) },
            label = { Text("Nextcloud address") },
            // The prefix is rendered, not typed: a pasted scheme is stripped on submit.
            prefix = { Text("https://") },
            singleLine = true,
            isError = state.inlineError != null,
            keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onEvent(ConnectEvent.Submit) }),
            modifier = Modifier.fillMaxWidth(),
        )
        state.inlineError?.let { AddressError(it.message) }
    }
    if (state.showSwitchAccountHint) {
        // Shown after *Use another account*, next to the address the user is about to send again —
        // because the useful instruction is what to do in the browser tab that just opened, and
        // repeating the request without logging out returns the same account (`UI.adoc` §8).
        DialogText(
            "Log out of Nextcloud in the browser that just opened, then continue here to sign in as someone else.",
        )
    }
    DialogNote("You sign in on your Nextcloud in the next step. NextPod never sees your password.")
    if (state.isChangingExisting) {
        DialogNote("Your download history is kept, so episodes you already handled stay handled.")
    }
}

/**
 * Input the user can fix, not a condition the app is in — swapping the two icons makes a typo look like a
 * system fault (UI.adoc §18).
 */
@Composable
private fun AddressError(message: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NextPodIcon(
            NextPodIcons.InputError,
            contentDescription = null,
            modifier = Modifier.size(StateIconSize),
            tint = MaterialTheme.colorScheme.error,
        )
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}
