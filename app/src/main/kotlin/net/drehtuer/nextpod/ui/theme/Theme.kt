// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import net.drehtuer.nextpod.core.model.port.ThemePreference
import net.drehtuer.nextpod.core.ui.CloudsyncTheme

/** Cloudsync's look, light or dark by the user's setting (`UI.adoc` §12.7). */
@Composable
fun NextPodTheme(preference: ThemePreference = ThemePreference.SYSTEM, content: @Composable () -> Unit) {
    val dark =
        when (preference) {
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
        }
    CloudsyncTheme(dark = dark, content = content)
}
