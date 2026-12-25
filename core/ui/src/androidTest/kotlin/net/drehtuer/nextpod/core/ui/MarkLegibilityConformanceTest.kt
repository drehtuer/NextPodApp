// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * **Does the mark still read when it is small?** (`UI.adoc` §C1.)
 *
 * It reads as long as the arrow stays apart from the headphones around it. That is a claim about
 * pixels, so the drawable is painted on the device's own canvas and the shapes along two lines are
 * counted. The tile is opaque everywhere, so the count goes by colour and not by transparency.
 *
 * A runner-only test, without Compose and Espresso.
 */
@RunWith(AndroidJUnit4::class)
class MarkLegibilityConformanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val density = context.resources.displayMetrics.density

    private fun raster(dp: Int): Bitmap {
        val px = (dp * density).toInt()
        val drawable = requireNotNull(context.getDrawable(R.drawable.ic_nextpod_mark))
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, px, px)
        drawable.draw(Canvas(bitmap))
        val file = File(context.getExternalFilesDir(null), "mark-${dp}dp.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SCREENSHOT ${file.absolutePath}")
        return bitmap
    }

    /** White and orange both have far more red than the blue tile, which has none. */
    private fun Bitmap.isFigure(x: Int, y: Int) = Color.red(getPixel(x, y)) > HALF_RED

    /** How many separate shapes a line of pixels crosses. */
    private fun shapes(line: List<Boolean>): Int = line.zipWithNext().count { (before, now) -> !before && now }

    private fun assertReads(dp: Int) {
        val mark = raster(dp)
        val px = mark.width

        val down = (0 until px).map { mark.isFigure(px / 2, it) }
        val across = (0 until px).map { mark.isFigure(it, (px * ARROWHEAD).toInt()) }

        assertEquals("headband and arrow at $dp dp", 2, shapes(down))
        assertEquals("ear cup, arrow and ear cup at $dp dp", 3, shapes(across))
    }

    @Test
    fun theFigureStaysApartInTheAppBar() = assertReads(MarkSizeAppBar.value.toInt())

    @Test
    fun theFigureStaysApartAtTheSmallestAllowedSize() = assertReads(DP_FLOOR)
}

/** §C1: the stated minimum. Nothing in the app is that small, but the constant permits it. */
private const val DP_FLOOR = 16

private const val HALF_RED = 128

/** The height of the arrowhead, between the ear cups, as a part of the tile. */
private const val ARROWHEAD = 0.65
