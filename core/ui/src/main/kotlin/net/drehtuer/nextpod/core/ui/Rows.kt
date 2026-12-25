// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The state of an episode or a download: always an icon and a word (`UI.adoc` §12.7). */
@Composable
fun StateLine(@DrawableRes icon: Int, text: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NextPodIcon(icon, contentDescription = null, modifier = Modifier.size(StateIconSize), tint = tint)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The progress of a download. [percent] is `null` while this process has seen no update, and the bar
 * then says *resuming* rather than claiming a number (`UI.adoc` §B7).
 */
@Composable
fun DownloadBar(percent: Int?, modifier: Modifier = Modifier) {
    val bar = modifier.fillMaxWidth().height(4.dp)
    if (percent == null) {
        LinearProgressIndicator(
            modifier = bar.semantics { contentDescription = "resuming" },
            trackColor = MaterialTheme.colorScheme.primaryContainer,
        )
    } else {
        LinearProgressIndicator(
            progress = { percent / FULL },
            modifier = bar.semantics { contentDescription = "downloading, $percent percent" },
            trackColor = MaterialTheme.colorScheme.primaryContainer,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

private const val FULL = 100f

/** The heading of a group in the settings and in the activity screen. */
@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = RowPadding).padding(top = 16.dp, bottom = 8.dp).semantics {
            heading()
        },
    )
}

/** The line between rows. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * Flat shapes of rows while something is loaded for the first time. They do not move (`UI.adoc` §16).
 * A screen reader hears [label] once instead of a list of empty boxes.
 */
@Composable
fun PlaceholderRows(label: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }) {
        repeat(PLACEHOLDERS) {
            Row(
                modifier = Modifier.padding(horizontal = RowPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(RowPadding),
            ) {
                Shape(Modifier.size(ArtworkSize))
                Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Shape(Modifier.fillMaxWidth(LONG).height(16.dp))
                    Shape(Modifier.fillMaxWidth(SHORT).height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun Shape(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small))
}

private const val PLACEHOLDERS = 5
private const val LONG = 0.8f
private const val SHORT = 0.4f

/** Next to the word of a state. */
val StateIconSize = 18.dp

/** A number in a tab or a row. [spoken] says what is counted, because "18" alone says nothing. */
@Composable
fun CountPill(count: Int, spoken: String, modifier: Modifier = Modifier) {
    Text(
        text = count.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        modifier =
        modifier
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .semantics { contentDescription = spoken },
    )
}
