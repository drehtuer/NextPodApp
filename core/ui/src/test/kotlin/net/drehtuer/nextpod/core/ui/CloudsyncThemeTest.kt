// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The theme against the values of the Cloudsync design system.
 *
 * The token table is copied from the design system's `tokens.json`, not from the theme, so a typo in
 * the theme does not pass. The roles are read from [ColorScheme] itself: one that is not in [roles]
 * fails the test, which is how a colour that silently keeps Material's default is found.
 */
class CloudsyncThemeTest {
    /** Token to its light and dark value. */
    private val tokens =
        mapOf(
            "primary" to ("#00639B" to "#99CBFF"),
            "on-primary" to ("#FFFFFF" to "#003354"),
            "primary-container" to ("#CFE5FF" to "#004A76"),
            "on-primary-container" to ("#001D33" to "#CFE5FF"),
            "secondary" to ("#8A5100" to "#FFB870"),
            "on-secondary" to ("#FFFFFF" to "#4A2800"),
            "secondary-container" to ("#FFDCBE" to "#693C00"),
            "on-secondary-container" to ("#2C1600" to "#FFDCBE"),
            "surface" to ("#F8F8F8" to "#121212"),
            "surface-container" to ("#EDEDED" to "#1E1E1E"),
            "surface-container-high" to ("#E4E4E4" to "#2A2A2A"),
            "surface-variant" to ("#E2E2E2" to "#303030"),
            "on-surface" to ("#1B1B1B" to "#E6E6E6"),
            "on-surface-variant" to ("#474747" to "#C6C6C6"),
            "outline" to ("#767676" to "#929292"),
            "outline-variant" to ("#C6C6C6" to "#474747"),
            "inverse-surface" to ("#303030" to "#E6E6E6"),
            "inverse-on-surface" to ("#F1F1F1" to "#303030"),
            "inverse-primary" to ("#99CBFF" to "#00639B"),
            "scrim" to ("#000000" to "#000000"),
            "sync-ok" to ("#1E6E3C" to "#7FD99A"),
            "sync-ok-container" to ("#C8EFD2" to "#0B3D1E"),
            "sync-offline" to ("#5E5E5E" to "#ABABAB"),
            "sync-offline-container" to ("#E4E4E4" to "#303030"),
            "error" to ("#A3161A" to "#FF8E84"),
            "on-error" to ("#FFFFFF" to "#690005"),
            "error-container" to ("#FFDAD6" to "#93000A"),
            "on-error-container" to ("#410002" to "#FFDAD6"),
        )

    /** Material's role to the token it takes in light and in dark. */
    private val roles: Map<String, Pair<String, String>> =
        mapOf(
            "Primary" to both("primary"),
            "OnPrimary" to both("on-primary"),
            "PrimaryContainer" to both("primary-container"),
            "OnPrimaryContainer" to both("on-primary-container"),
            "InversePrimary" to both("inverse-primary"),
            "Secondary" to both("secondary"),
            "OnSecondary" to both("on-secondary"),
            "SecondaryContainer" to both("secondary-container"),
            "OnSecondaryContainer" to both("on-secondary-container"),
            // Cloudsync has no third accent.
            "Tertiary" to both("secondary"),
            "OnTertiary" to both("on-secondary"),
            "TertiaryContainer" to both("secondary-container"),
            "OnTertiaryContainer" to both("on-secondary-container"),
            "Background" to both("surface"),
            "OnBackground" to both("on-surface"),
            "Surface" to both("surface"),
            "OnSurface" to both("on-surface"),
            "SurfaceVariant" to both("surface-variant"),
            "OnSurfaceVariant" to both("on-surface-variant"),
            "SurfaceTint" to both("primary"),
            "InverseSurface" to both("inverse-surface"),
            "InverseOnSurface" to both("inverse-on-surface"),
            "Error" to both("error"),
            "OnError" to both("on-error"),
            "ErrorContainer" to both("error-container"),
            "OnErrorContainer" to both("on-error-container"),
            "Outline" to both("outline"),
            "OutlineVariant" to both("outline-variant"),
            "Scrim" to both("scrim"),
            "SurfaceBright" to ("surface" to "surface-variant"),
            "SurfaceDim" to ("surface-variant" to "surface"),
            "SurfaceContainerLowest" to both("surface"),
            "SurfaceContainerLow" to both("surface-container"),
            "SurfaceContainer" to both("surface-container"),
            "SurfaceContainerHigh" to both("surface-container-high"),
            "SurfaceContainerHighest" to both("surface-container-high"),
        )

    /** The roles that Material wants to be the same in light and dark. */
    private val fixedRoles =
        mapOf(
            "PrimaryFixed" to light("primary-container"),
            "PrimaryFixedDim" to dark("primary"),
            "OnPrimaryFixed" to light("on-primary-container"),
            "OnPrimaryFixedVariant" to dark("primary-container"),
            "SecondaryFixed" to light("secondary-container"),
            "SecondaryFixedDim" to dark("secondary"),
            "OnSecondaryFixed" to light("on-secondary-container"),
            "OnSecondaryFixedVariant" to dark("secondary-container"),
            "TertiaryFixed" to light("secondary-container"),
            "TertiaryFixedDim" to dark("secondary"),
            "OnTertiaryFixed" to light("on-secondary-container"),
            "OnTertiaryFixedVariant" to dark("secondary-container"),
        )

    private fun both(token: String) = token to token

    private fun light(token: String) = tokens.getValue(token).first

    private fun dark(token: String) = tokens.getValue(token).second

    private fun Color.hex() = "#%06X".format(toArgb() and 0xFFFFFF)

    /** Every colour of the scheme by its role, read by reflection so that none can be forgotten. */
    private fun ColorScheme.byRole(): Map<String, String> = ColorScheme::class.java.methods
        .filter { it.name.startsWith("get") && it.returnType == Long::class.java && it.parameterCount == 0 }
        .associate { getter ->
            getter.name.removePrefix("get").substringBefore('-') to Color((getter.invoke(this) as Long).toULong()).hex()
        }

    @Test
    fun `every colour role of the light scheme has Cloudsync's value`() {
        assertEquals(
            (roles.mapValues { light(it.value.first) } + fixedRoles).toSortedMap(),
            CloudsyncLightScheme.byRole().toSortedMap(),
        )
    }

    @Test
    fun `every colour role of the dark scheme has Cloudsync's value`() {
        assertEquals(
            (roles.mapValues { dark(it.value.second) } + fixedRoles).toSortedMap(),
            CloudsyncDarkScheme.byRole().toSortedMap(),
        )
    }

    @Test
    fun `the sync colours have Cloudsync's values`() {
        mapOf(CloudsyncLightSyncColors to ::light, CloudsyncDarkSyncColors to ::dark).forEach { (colours, value) ->
            assertEquals(value("sync-ok"), colours.ok.hex())
            assertEquals(value("sync-ok-container"), colours.okContainer.hex())
            assertEquals(value("sync-offline"), colours.offline.hex())
            assertEquals(value("sync-offline-container"), colours.offlineContainer.hex())
        }
    }

    @Test
    fun `text has Cloudsync's sizes and is never smaller than 12 sp`() {
        fun TextStyle.measures() = Triple(fontSize.value.toInt(), lineHeight.value.toInt(), fontWeight?.weight)
        with(CloudsyncTypography) {
            assertEquals(Triple(36, 44, 400), displaySmall.measures())
            assertEquals(Triple(24, 32, 400), headlineSmall.measures())
            assertEquals(Triple(18, 24, 500), titleLarge.measures())
            assertEquals(Triple(16, 24, 400), bodyLarge.measures())
            assertEquals(Triple(14, 20, 400), bodyMedium.measures())
            assertEquals(Triple(14, 20, 400), bodySmall.measures())
            assertEquals(Triple(12, 16, 500), labelMedium.measures())
            assertEquals(Triple(12, 16, 500), labelSmall.measures())
            assertEquals(0.sp, bodyLarge.letterSpacing)
        }
    }
}
