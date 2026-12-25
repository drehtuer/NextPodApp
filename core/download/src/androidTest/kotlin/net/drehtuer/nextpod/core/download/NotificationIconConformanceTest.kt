// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.download

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * **The notification small icon against the real alpha mask** (`UI.adoc` §C7's second open Tier 3
 * item, and §3).
 *
 * Android does not draw a small icon as supplied. It keeps the **alpha channel**, throws the colour
 * away, and repaints the silhouette in the system's own tint. So the only question that matters is
 * whether the figure still reads once it is reduced to alpha: an arrow between two headphones, kept
 * apart only by the gaps around it. If they close up, the icon becomes a blob and the brand carries
 * no information at all.
 *
 * That is a question about pixels, so it is asked in pixels rather than by eye. The rasterised icon
 * is also written out for a look.
 */
@RunWith(AndroidJUnit4::class)
class NotificationIconConformanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * The icon drawn onto a transparent canvas, which is all the system keeps of it.
     *
     * Drawn through the framework rather than a `toBitmap()` extension so this needs no dependency
     * beyond the platform — and so the `setBounds` is visible, since a drawable with no bounds draws
     * nothing and would make every assertion below fail for the wrong reason.
     */
    private fun alphaMask(sizePx: Int): Bitmap {
        val drawable = requireNotNull(context.getDrawable(R.drawable.ic_nextpod_notification))
        val mask = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(mask))
        return mask
    }

    private fun save(name: String, bitmap: Bitmap) {
        val file = File(context.getExternalFilesDir(null), "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SCREENSHOT ${file.absolutePath}")
    }

    @Test
    fun theIconResolvesAndRasterisesAtTheSizeTheShadeUsesIt() {
        // 24 dp is the small-icon size; on this device that is whatever density it runs at, which is
        // the point of asking a device rather than a JVM.
        val px = (24 * context.resources.displayMetrics.density).toInt()
        val mask = alphaMask(px)
        save("notification-icon-alpha", mask)

        val anythingDrawn =
            (0 until px).any { x ->
                (0 until px).any { y -> Color.alpha(mask.getPixel(x, y)) > 0 }
            }
        assertTrue("nothing was drawn", anythingDrawn)
    }

    @Test
    fun theFigureSurvivesBeingReducedToAlpha() {
        // Down the middle: headband, gap, arrow. Across the arrowhead: ear cup, gap, arrow, gap, ear
        // cup. If a gap closes, the arrow and the headphones become one shape and the count drops.
        val px = (24 * context.resources.displayMetrics.density).toInt()
        val mask = alphaMask(px)
        val opaque = { x: Int, y: Int -> Color.alpha(mask.getPixel(x, y)) > OPACITY_FLOOR }

        val down = (0 until px).map { opaque(px / 2, it) }
        val across = (0 until px).map { opaque(it, (px * ARROWHEAD).toInt()) }

        assertEquals("shapes down the middle", 2, shapes(down))
        assertEquals("shapes across the arrowhead", 3, shapes(across))
    }

    /** How many separate opaque runs a line of pixels has. */
    private fun shapes(line: List<Boolean>): Int = line.zipWithNext().count { (before, now) -> !before && now }

    @Test
    fun theSystemsOwnPaddingCannotClipTheFigure() {
        // §C3: the system adds padding and clips past it. So the outermost ring of the canvas must be
        // empty, or the phone crops the figure rather than the margin.
        val px = (24 * context.resources.displayMetrics.density).toInt()
        val mask = alphaMask(px)
        val inset = (px * INSET_FRACTION).toInt().coerceAtLeast(1)

        val border =
            (0 until px).flatMap { x ->
                (0 until px).mapNotNull { y ->
                    val onBorder = x < inset || y < inset || x >= px - inset || y >= px - inset
                    if (onBorder) Color.alpha(mask.getPixel(x, y)) else null
                }
            }

        assertEquals("the icon is drawn into the margin the system will clip", 0, border.maxOrNull() ?: 0)
    }
}

/** Antialiasing puts faint pixels either side of every edge; below this is an edge, not a shape. */
private const val OPACITY_FLOOR = 40

/** The figure leaves about 3 of the 24 units free on each side. Check two of them. */
private const val INSET_FRACTION = 2.0 / 24.0

/** The height of the arrowhead, between the ear cups, as a part of the canvas. */
private const val ARROWHEAD = 0.625
