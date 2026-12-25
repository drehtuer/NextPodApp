// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.drehtuer.nextpod.core.ui.Banner
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.PlainButton
import net.drehtuer.nextpod.core.ui.RowPadding
import net.drehtuer.nextpod.core.ui.Tone

/** Where a banner sits between the bar and the list. */
val BannerPlace = Modifier.padding(horizontal = RowPadding, vertical = 8.dp)

/**
 * No download can start. One condition with three causes, always with the way out as a button
 * (`UI.adoc` §12.11). The words differ, because "choose a folder" and "the one you chose is gone" are
 * different problems.
 */
@Composable
fun PausedBanner(status: QueueStatus.Paused, onFix: () -> Unit) {
    val (message, fix) =
        when (status.cause) {
            QueueStatus.PauseCause.FOLDER_NOT_CHOSEN ->
                "Downloads paused — no download folder chosen" to "Choose folder"
            QueueStatus.PauseCause.FOLDER_REVOKED ->
                "Downloads paused — the download folder is no longer available" to "Choose folder"
            QueueStatus.PauseCause.DISK_FULL ->
                "Downloads paused — no space left" to "Free up space"
        }
    Banner(Tone.ERROR, NextPodIcons.Warning, message, BannerPlace) { PlainButton(fix, onFix, color = it) }
}

/** Being offline is a condition that passes, so it is grey and offers nothing to press. */
@Composable
fun OfflineBanner() {
    Banner(Tone.OFFLINE, NextPodIcons.Offline, "No network connection", BannerPlace)
}
