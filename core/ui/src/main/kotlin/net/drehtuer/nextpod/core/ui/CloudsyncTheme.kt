// SPDX-License-Identifier: GPL-3.0-or-later

// Colour literals throughout: extracting each value to a named constant would put a layer between
// the palette and the reader without making any of it clearer.
@file:Suppress("MagicNumber")

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Cloudsync, the design system the author's Next apps share (`UI.adoc` §12.7, `decisions/0035`).
//
// One fixed set of colours for light and one for dark. No colour comes from the wallpaper: the sync
// and download colours carry a meaning, and their contrast could not be tested otherwise.
//
// EVERY Material role is set, including the ones no screen names. A component picks its roles itself,
// so a role left out shows up as Material's violet in a place nobody looked at — which is what
// `secondaryContainer` did on the selected rows. `CloudsyncThemeTest` fails when a role is missing,
// also for a role that a later Material version adds.
//
// Cloudsync has no third accent and no "fixed" colours. `tertiary` repeats its warm accent, and the
// fixed roles, which are the same in light and dark, take the matching values of both schemes.

internal val CloudsyncLightScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF00639B),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFCFE5FF),
        onPrimaryContainer = Color(0xFF001D33),
        inversePrimary = Color(0xFF99CBFF),
        secondary = Color(0xFF8A5100),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDCBE),
        onSecondaryContainer = Color(0xFF2C1600),
        tertiary = Color(0xFF8A5100),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDCBE),
        onTertiaryContainer = Color(0xFF2C1600),
        background = Color(0xFFF8F8F8),
        onBackground = Color(0xFF1B1B1B),
        surface = Color(0xFFF8F8F8),
        onSurface = Color(0xFF1B1B1B),
        surfaceVariant = Color(0xFFE2E2E2),
        onSurfaceVariant = Color(0xFF474747),
        surfaceTint = Color(0xFF00639B),
        inverseSurface = Color(0xFF303030),
        inverseOnSurface = Color(0xFFF1F1F1),
        error = Color(0xFFA3161A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF767676),
        outlineVariant = Color(0xFFC6C6C6),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF8F8F8),
        surfaceDim = Color(0xFFE2E2E2),
        surfaceContainerLowest = Color(0xFFF8F8F8),
        surfaceContainerLow = Color(0xFFEDEDED),
        surfaceContainer = Color(0xFFEDEDED),
        surfaceContainerHigh = Color(0xFFE4E4E4),
        surfaceContainerHighest = Color(0xFFE4E4E4),
        primaryFixed = Color(0xFFCFE5FF),
        primaryFixedDim = Color(0xFF99CBFF),
        onPrimaryFixed = Color(0xFF001D33),
        onPrimaryFixedVariant = Color(0xFF004A76),
        secondaryFixed = Color(0xFFFFDCBE),
        secondaryFixedDim = Color(0xFFFFB870),
        onSecondaryFixed = Color(0xFF2C1600),
        onSecondaryFixedVariant = Color(0xFF693C00),
        tertiaryFixed = Color(0xFFFFDCBE),
        tertiaryFixedDim = Color(0xFFFFB870),
        onTertiaryFixed = Color(0xFF2C1600),
        onTertiaryFixedVariant = Color(0xFF693C00),
    )

internal val CloudsyncDarkScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF99CBFF),
        onPrimary = Color(0xFF003354),
        primaryContainer = Color(0xFF004A76),
        onPrimaryContainer = Color(0xFFCFE5FF),
        inversePrimary = Color(0xFF00639B),
        secondary = Color(0xFFFFB870),
        onSecondary = Color(0xFF4A2800),
        secondaryContainer = Color(0xFF693C00),
        onSecondaryContainer = Color(0xFFFFDCBE),
        tertiary = Color(0xFFFFB870),
        onTertiary = Color(0xFF4A2800),
        tertiaryContainer = Color(0xFF693C00),
        onTertiaryContainer = Color(0xFFFFDCBE),
        background = Color(0xFF121212),
        onBackground = Color(0xFFE6E6E6),
        surface = Color(0xFF121212),
        onSurface = Color(0xFFE6E6E6),
        surfaceVariant = Color(0xFF303030),
        onSurfaceVariant = Color(0xFFC6C6C6),
        surfaceTint = Color(0xFF99CBFF),
        inverseSurface = Color(0xFFE6E6E6),
        inverseOnSurface = Color(0xFF303030),
        error = Color(0xFFFF8E84),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF929292),
        outlineVariant = Color(0xFF474747),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF303030),
        surfaceDim = Color(0xFF121212),
        surfaceContainerLowest = Color(0xFF121212),
        surfaceContainerLow = Color(0xFF1E1E1E),
        surfaceContainer = Color(0xFF1E1E1E),
        surfaceContainerHigh = Color(0xFF2A2A2A),
        surfaceContainerHighest = Color(0xFF2A2A2A),
        primaryFixed = Color(0xFFCFE5FF),
        primaryFixedDim = Color(0xFF99CBFF),
        onPrimaryFixed = Color(0xFF001D33),
        onPrimaryFixedVariant = Color(0xFF004A76),
        secondaryFixed = Color(0xFFFFDCBE),
        secondaryFixedDim = Color(0xFFFFB870),
        onSecondaryFixed = Color(0xFF2C1600),
        onSecondaryFixedVariant = Color(0xFF693C00),
        tertiaryFixed = Color(0xFFFFDCBE),
        tertiaryFixedDim = Color(0xFFFFB870),
        onTertiaryFixed = Color(0xFF2C1600),
        onTertiaryFixedVariant = Color(0xFF693C00),
    )

/**
 * The colours of the sync states, for which Material has no role.
 *
 * "Syncing" and "failed" are missing on purpose: they are `primary` and `error`. Always next to an
 * icon and a word, never on their own (`UI.adoc` §12.7).
 *
 * @property ok synced, or downloaded.
 * @property offline no connection, or waiting. Neutral, because both are normal on a phone.
 */
@Immutable
data class SyncColors(val ok: Color, val okContainer: Color, val offline: Color, val offlineContainer: Color)

internal val CloudsyncLightSyncColors =
    SyncColors(
        ok = Color(0xFF1E6E3C),
        okContainer = Color(0xFFC8EFD2),
        offline = Color(0xFF5E5E5E),
        offlineContainer = Color(0xFFE4E4E4),
    )

internal val CloudsyncDarkSyncColors =
    SyncColors(
        ok = Color(0xFF7FD99A),
        okContainer = Color(0xFF0B3D1E),
        offline = Color(0xFFABABAB),
        offlineContainer = Color(0xFF303030),
    )

/** Set by [CloudsyncTheme]. Light outside of it, like Material's own default scheme. */
val LocalSyncColors = staticCompositionLocalOf { CloudsyncLightSyncColors }

/**
 * Cloudsync's six styles on Material's fifteen roles, in the system font.
 *
 * Two weights of its body sizes are added for titles in rows and for buttons, as in the approved
 * mock-ups. Nothing is smaller than 12 sp.
 */
internal val CloudsyncTypography: Typography =
    Typography().run {
        val display = displaySmall.scaled(36, 44, FontWeight.Normal)
        val headline = headlineSmall.scaled(24, 32, FontWeight.Normal)
        val body = bodyMedium.scaled(14, 20, FontWeight.Normal)
        val label = labelMedium.scaled(12, 16, FontWeight.Medium)
        copy(
            displayLarge = display,
            displayMedium = display,
            displaySmall = display,
            headlineLarge = headline,
            headlineMedium = headline,
            headlineSmall = headline,
            titleLarge = titleLarge.scaled(18, 24, FontWeight.Medium),
            titleMedium = titleMedium.scaled(16, 24, FontWeight.Medium),
            titleSmall = titleSmall.scaled(14, 20, FontWeight.Medium),
            bodyLarge = bodyLarge.scaled(16, 24, FontWeight.Normal),
            bodyMedium = body,
            bodySmall = body,
            labelLarge = labelLarge.scaled(14, 20, FontWeight.Medium),
            labelMedium = label,
            labelSmall = label,
        )
    }

private fun TextStyle.scaled(size: Int, line: Int, weight: FontWeight): TextStyle =
    copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)

/** Artwork, chips and fields 8 dp, banners, cards and menus 12 dp, dialogs 28 dp. Buttons are round. */
internal val CloudsyncShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** The look of every screen. [dark] is the caller's decision, because it is a setting of the app. */
@Composable
fun CloudsyncTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSyncColors provides if (dark) CloudsyncDarkSyncColors else CloudsyncLightSyncColors,
    ) {
        MaterialTheme(
            colorScheme = if (dark) CloudsyncDarkScheme else CloudsyncLightScheme,
            typography = CloudsyncTypography,
            shapes = CloudsyncShapes,
            content = content,
        )
    }
}
