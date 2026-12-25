// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import kotlin.math.hypot
import net.drehtuer.nextpod.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The launcher icon keeps to what every launcher shows (`UI.adoc` §C3). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    @Test
    fun `the figure stays within the central circle of 66 dp`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val drawable = requireNotNull(context.getDrawable(R.drawable.ic_launcher_foreground))
        val size = CANVAS_DP * SCALE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))

        val drawn =
            (0 until size).flatMap { x -> (0 until size).map { y -> x to y } }
                .filter { (x, y) -> Color.alpha(bitmap.getPixel(x, y)) > 0 }
        val outside = drawn.filter { (x, y) -> hypot(x - size / 2.0, y - size / 2.0) > SAFE_RADIUS_DP * SCALE }

        assertTrue("nothing was drawn", drawn.isNotEmpty())
        assertEquals(emptyList<Pair<Int, Int>>(), outside)
    }

    private companion object {
        const val CANVAS_DP = 108
        const val SAFE_RADIUS_DP = 33
        const val SCALE = 2
    }
}
