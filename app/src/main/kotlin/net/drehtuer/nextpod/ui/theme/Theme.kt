// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import net.drehtuer.nextpod.core.model.port.ThemePreference
import net.drehtuer.nextpod.core.ui.CloudsyncTheme

/** Whether the user's setting means dark right now. */
@Composable
fun ThemePreference.isDark(): Boolean = when (this) {
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
    ThemePreference.SYSTEM -> isSystemInDarkTheme()
}

/** Cloudsync's look, light or dark by the user's setting (`UI.adoc` §12.7). */
@Composable
fun NextPodTheme(preference: ThemePreference = ThemePreference.SYSTEM, content: @Composable () -> Unit) {
    CloudsyncTheme(dark = preference.isDark(), content = content)
}
