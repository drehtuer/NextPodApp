// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

/**
 * The icon allow-list from `UI.adoc` §18, as code.
 *
 * **An icon not named here has no call site.** That is the rule the doc states, and putting the
 * mapping in one object is what makes it enforceable: adding an affordance means adding a property
 * here — and a row in §18 — rather than reaching for a glyph at the point of use.
 *
 * Material Symbols Rounded only, weight 400, 24 dp (`decisions/0035`). The drawables in `res/drawable`
 * are Google's own files and carry Google's names. Screens name a meaning
 * from this object and never a glyph, so that changing a glyph is a change in one place.
 */
object NextPodIcons {
    /** Up navigation on S2, S4, S6, S7, S8. */
    @DrawableRes val Back: Int = R.drawable.arrow_back_24px

    /** S1 app bar → S4. */
    @DrawableRes val Settings: Int = R.drawable.settings_24px

    /** S1/S2 app bar → S7. The glyph of [Download], because that screen is where downloads are. */
    @DrawableRes val Activity: Int = R.drawable.download_24px

    /** Row overflow, app-bar overflow. */
    @DrawableRes val Overflow: Int = R.drawable.more_vert_24px

    /** Row navigation affordance; also S8's collapsed *show technical detail*. */
    @DrawableRes val ChevronRight: Int = R.drawable.chevron_right_24px

    /** The swipe-mapping and *older than* dropdowns on S4. */
    @DrawableRes val ChevronDown: Int = R.drawable.arrow_drop_down_24px

    /** The Download action, and the swipe-right background. */
    @DrawableRes val Download: Int = R.drawable.download_24px

    /**
     * The **played** state badge and the mark-as-played swipe background.
     *
     * Two ticks, not a play symbol: NextPod does not play audio (README).
     */
    @DrawableRes val Played: Int = R.drawable.done_all_24px

    /** The selected chip, and a finished step of the setup. */
    @DrawableRes val Check: Int = R.drawable.check_24px

    /** "All caught up" and "nothing has failed" empty states. */
    @DrawableRes val AllDone: Int = R.drawable.task_alt_24px

    /**
     * **Handled elsewhere** — the state the user did not create here.
     *
     * Deliberately not [Check]: rendering it as the same ✓ as a download this device performed would
     * claim a decision the user did not make, and the affordances differ (`UI.adoc` §12.6).
     */
    @DrawableRes val HandledRemotely: Int = R.drawable.cloud_done_24px

    /** Leave selection mode. */
    @DrawableRes val Close: Int = R.drawable.close_24px

    @DrawableRes val Unchecked: Int = R.drawable.check_box_outline_blank_24px

    @DrawableRes val Checked: Int = R.drawable.check_box_24px

    /**
     * **A condition the queue is in** — paused, failed, will not fit.
     *
     * Not interchangeable with [InputError]: swapping them makes a typo look like a system fault.
     */
    @DrawableRes val Warning: Int = R.drawable.warning_24px

    /** **Input the user can fix** — a bad server address, an invalid template, a feed that did not respond. */
    @DrawableRes val InputError: Int = R.drawable.error_24px

    /** Sync in progress on S1. */
    @DrawableRes val Syncing: Int = R.drawable.sync_24px

    /** Something that waits: a download for Wi-Fi, a decision that is not sent yet. */
    @DrawableRes val Waiting: Int = R.drawable.schedule_24px

    /** Offline banner and status line. */
    @DrawableRes val Offline: Int = R.drawable.cloud_off_24px

    // `server` was here, for S1's not-configured empty state. That state now leads with the brand
    // lockup instead (`UI.adoc` §C4.2), leaving the glyph with no call site — and this object is
    // an allow-list, not an inventory, so an entry nobody renders is an invitation to find it a job.
    // The brand mark is deliberately *not* added in its place: it is not a glyph. See NextPodLogo.kt.

    /** Filter-empty states. */
    @DrawableRes val Empty: Int = R.drawable.inbox_24px

    /** S7 app bar → S8. */
    @DrawableRes val ErrorLog: Int = R.drawable.description_24px

    @DrawableRes val Copy: Int = R.drawable.content_copy_24px

    @DrawableRes val Share: Int = R.drawable.share_24px

    @DrawableRes val Clear: Int = R.drawable.delete_24px

    /** *Open episode page in browser* (S3, and the S2 row overflow). */
    @DrawableRes val OpenInBrowser: Int = R.drawable.open_in_browser_24px

    /** The **no audio** badge on an episode with no enclosure. */
    @DrawableRes val NoEnclosure: Int = R.drawable.music_off_24px

    /** The state after a successful download. */
    @DrawableRes val Downloaded: Int = R.drawable.check_circle_24px

    /** Something could not be reached or was refused: a feed, or the login to Nextcloud. */
    @DrawableRes val SyncFailed: Int = R.drawable.sync_problem_24px

    /** Everything the current filter shows. Only in a podcast, never across podcasts. */
    @DrawableRes val SelectAll: Int = R.drawable.select_all_24px

    /** A second download of an episode that was already downloaded. */
    @DrawableRes val DownloadAgain: Int = R.drawable.replay_24px

    /** Another attempt after a failure. */
    @DrawableRes val Retry: Int = R.drawable.refresh_24px

    /** At the end of a row that opens another app. */
    @DrawableRes val LeavesApp: Int = R.drawable.open_in_new_24px

    /** Entries of the error log that belong to a feed. */
    @DrawableRes val Feed: Int = R.drawable.rss_feed_24px

    /** An episode with audio, in the preview of file names. */
    @DrawableRes val Audio: Int = R.drawable.headphones_24px
}

/**
 * The one way an icon reaches the screen.
 *
 * [contentDescription] is **required and nullable on purpose**: `null` is the correct answer for an
 * icon beside its own label, and stating it at every call site is what stops a decorative icon from
 * being announced twice and an icon-only control from being announced not at all
 * (`UI.adoc` §12.12).
 */
@Composable
fun NextPodIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = if (tint == Color.Unspecified) androidx.compose.material3.LocalContentColor.current else tint,
    )
}
