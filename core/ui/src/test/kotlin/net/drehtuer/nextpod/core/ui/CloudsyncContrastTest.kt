// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Every combination of colours the screens use, measured (`UI.adoc` §12.7): 4.5:1 for text, 3:1 for
 * icons and for the edges of controls, in light and in dark.
 *
 * A screen that puts a colour on a new ground adds the pair here.
 */
class CloudsyncContrastTest {
    private data class Look(val name: String, val scheme: ColorScheme, val sync: SyncColors)

    private data class Pair(val use: String, val front: Color, val ground: Color)

    private val looks =
        listOf(
            Look("light", CloudsyncLightScheme, CloudsyncLightSyncColors),
            Look("dark", CloudsyncDarkScheme, CloudsyncDarkSyncColors),
        )

    private fun Look.text(): List<Pair> = with(scheme) {
        listOf(
            Pair("text on the screen", onSurface, surface),
            Pair("secondary text, and the title of a dimmed row", onSurfaceVariant, surface),
            Pair("text button, link and heading", primary, surface),
            Pair("error text", error, surface),
            Pair("filled button", onPrimary, primary),
            Pair("selected chip or row", onPrimaryContainer, primaryContainer),
            Pair("swipe to mark as played", onSecondaryContainer, secondaryContainer),
            Pair("card and bottom bar", onSurface, surfaceContainer),
            Pair("secondary text on a card", onSurfaceVariant, surfaceContainer),
            Pair("button on a card or bottom bar", primary, surfaceContainer),
            Pair("dialog and menu", onSurface, surfaceContainerHigh),
            Pair("secondary text in a dialog", onSurfaceVariant, surfaceContainerHigh),
            Pair("button in a dialog", primary, surfaceContainerHigh),
            Pair("destructive button and error text in a dialog", error, surfaceContainerHigh),
            Pair("letter in place of artwork", onSurfaceVariant, surfaceVariant),
            Pair("error banner", onErrorContainer, errorContainer),
            Pair("offline banner", onSurface, sync.offlineContainer),
            Pair("button in an offline banner", primary, sync.offlineContainer),
            Pair("downloaded banner", onSurface, sync.okContainer),
            Pair("snackbar", inverseOnSurface, inverseSurface),
            Pair("action in a snackbar", inversePrimary, inverseSurface),
        )
    }

    private fun Look.graphics(): List<Pair> = with(scheme) {
        listOf(
            Pair("icon button", onSurfaceVariant, surface),
            Pair("icon button on the selection bar", onSurfaceVariant, surfaceContainer),
            Pair("edge of a chip or field", outline, surface),
            Pair("edge of a button on the bottom bar", outline, surfaceContainer),
            Pair("edge of a field in a dialog", outline, surfaceContainerHigh),
            Pair("downloading", primary, surface),
            Pair("downloading, on a card", primary, surfaceContainer),
            Pair("waiting", sync.offline, surface),
            Pair("waiting, on a card", sync.offline, surfaceContainer),
            Pair("offline, on its banner", sync.offline, sync.offlineContainer),
            Pair("failed", error, surface),
            Pair("failed, on its banner", error, errorContainer),
            Pair("downloaded or synced", sync.ok, surface),
            Pair("downloaded or synced, on a card", sync.ok, surfaceContainer),
            Pair("downloaded, on its banner", sync.ok, sync.okContainer),
            Pair("icon on a selected row", onPrimaryContainer, primaryContainer),
        )
    }

    @Test
    fun `text reaches 4,5 to 1`() = assertContrast(TEXT) { text() }

    @Test
    fun `icons and edges reach 3 to 1`() = assertContrast(GRAPHICS) { graphics() }

    /** All failing pairs at once, because fixing one colour can break another pair. */
    private fun assertContrast(minimum: Float, pairs: Look.() -> List<Pair>) {
        val tooWeak =
            looks.flatMap { look ->
                look.pairs().filter { contrast(it.front, it.ground) < minimum }.map {
                    "${look.name}: ${it.use} has %.2f".format(contrast(it.front, it.ground))
                }
            }
        assertEquals(emptyList<String>(), tooWeak)
    }

    /** The formula of WCAG 2. */
    private fun contrast(one: Color, other: Color): Float {
        val (darker, lighter) = listOf(one.luminance(), other.luminance()).sorted()
        return (lighter + FLARE) / (darker + FLARE)
    }

    private companion object {
        const val TEXT = 4.5f
        const val GRAPHICS = 3f
        const val FLARE = 0.05f
    }
}
