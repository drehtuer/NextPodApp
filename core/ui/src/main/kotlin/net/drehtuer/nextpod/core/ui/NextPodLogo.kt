// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The brand mark and its lockups (`UI.adoc` Part C).
//
// This is NOT an icon, and it deliberately does not live in `NextPodIcons`. That object is an
// allow-list of *functional* glyphs, each standing for an action or a state; the mark stands for
// nothing, is never tappable, and has exactly the placements `UI.adoc` §C4 lists. Putting it in
// the allow-list would invite call sites to use the logo as a glyph, which is how a brand becomes
// noise. Beside it, not inside it — that is the whole reason this is a separate file.

/** S1's app bar (`UI.adoc` §C4.1), beside the title, which stays live type. */
val MarkSizeAppBar = 28.dp

/** The About row's horizontal lockup (`UI.adoc` §C4.3). */
val MarkSizeLockupHorizontal = 36.dp

/** S1's not-configured empty state (`UI.adoc` §C4.2) — the one large, unhurried appearance. */
val MarkSizeLockupStacked = 56.dp

/** Mark to wordmark — 12 dp in both lockups and in S1's app bar (`UI.adoc` §C4.1). */
val LogoGap = 12.dp

/**
 * How a test finds the mark.
 *
 * A test tag in production code needs justifying, and this one has a specific reason: the mark is
 * deliberately invisible to accessibility everywhere it appears (`contentDescription = null`, because
 * a wordmark is always beside it), so no semantics query can find it. `UI.adoc` §C4 says the mark
 * has **exactly** four placements and §5 lists where it must never appear — rules that are only worth
 * writing down if something checks them. Without this tag, "the logo is not in S2–S8's app bars"
 * cannot be asserted at all, and a stray mark would be caught by a human eye or not at all.
 */
const val NEXTPOD_MARK_TEST_TAG = "nextpod-mark"

/**
 * The wordmark's cap height against the mark's height, taken from the exported lockup SVGs: a
 * 100-unit mark beside 58-unit type. Deriving the one from the other is what keeps a lockup in
 * proportion at any size, instead of two constants that drift apart.
 */
private const val WORDMARK_RATIO = 0.58f

/** Below this the arrow and the headphones run together (`UI.adoc` §C1) — use nothing rather than less. */
private const val MIN_MARK_DP = 16

/**
 * §1's minimum size, as a check a caller cannot render past.
 *
 * A free function rather than an inline `require` so it is assertable without a composition: an
 * exception thrown mid-compose is awkward to pin down in a test, and a rule nobody tests is a
 * comment.
 */
internal fun requireLegibleMarkSize(size: Dp) {
    require(size.value >= MIN_MARK_DP) {
        "The mark has a ${MIN_MARK_DP}dp floor (UI.adoc §C1); below it the figure runs together. Got $size"
    }
}

/**
 * The mark alone, at [size].
 *
 * The mark is a tile with its own ground, so one drawable serves both themes, and it is never tinted
 * (`UI.adoc` §C6).
 *
 * @param contentDescription `null` at every placement in this app, because the wordmark is beside it
 *   in all of them — in the app bar as the title, in a lockup as live type. Announcing both makes
 *   TalkBack read the product name twice. It stays a parameter for a mark that one day stands alone.
 */
@Composable
fun NextPodMark(modifier: Modifier = Modifier, size: Dp = MarkSizeAppBar, contentDescription: String? = null) {
    requireLegibleMarkSize(size)
    Image(
        painter = painterResource(R.drawable.ic_nextpod_mark),
        contentDescription = contentDescription,
        modifier = modifier.size(size).testTag(NEXTPOD_MARK_TEST_TAG),
    )
}

/** Which way a [NextPodLockup] stacks. Both are flush left; neither is ever centred. */
enum class LockupOrientation {
    /** Mark + wordmark on one line — the About row (`UI.adoc` §C4.3). */
    HORIZONTAL,

    /** Mark over wordmark — S1's not-configured empty state (`UI.adoc` §C4.2). */
    STACKED,
}

/**
 * The mark with the wordmark beside or beneath it.
 *
 * **The wordmark is set as type, never imported as art.** `UI.adoc` §C4.1 already requires this
 * of the app bar, for a reason that applies just as well to both lockups: a title has to scale with
 * the user's font setting, and a drawable will not. A `VectorDrawable` cannot hold text either, and
 * type follows the theme's `onSurface`.
 */
@Composable
fun NextPodLockup(
    modifier: Modifier = Modifier,
    orientation: LockupOrientation = LockupOrientation.HORIZONTAL,
    markSize: Dp =
        when (orientation) {
            LockupOrientation.HORIZONTAL -> MarkSizeLockupHorizontal
            LockupOrientation.STACKED -> MarkSizeLockupStacked
        },
) {
    // No content description on the pair, and none on the mark inside it. `UI.adoc` §C6 asks for
    // `"NextPod"` on the empty-state lockup because it is "the only text-free instance" — but a
    // lockup built from live type is not text-free, so the wordmark *is* the announcement. Adding a
    // description on top is exactly the "NextPod NextPod" the rule was written to prevent.
    when (orientation) {
        LockupOrientation.HORIZONTAL ->
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LogoGap),
            ) {
                NextPodMark(size = markSize)
                Wordmark(markSize)
            }

        LockupOrientation.STACKED ->
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(LogoGap),
            ) {
                NextPodMark(size = markSize)
                Wordmark(markSize)
            }
    }
}

/**
 * The name, in the weight of a title (`UI.adoc` §C2).
 *
 * The size is in `sp` and therefore grows with the user's font setting, which is the point: this is
 * the product's name being said, not a picture of it.
 */
@Composable
private fun Wordmark(markSize: Dp) {
    Text(
        text = "NextPod",
        style =
        MaterialTheme.typography.headlineMedium.copy(
            fontSize = (markSize.value * WORDMARK_RATIO).sp,
            // The style's own line height is a fixed sp value drawn for its own font size; kept
            // while the size varies with the mark, it either clips the descender or leaves a
            // gap the lockup did not ask for. Unspecified defers to the font's natural metrics.
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Medium,
        ),
        color = MaterialTheme.colorScheme.onSurface,
    )
}
