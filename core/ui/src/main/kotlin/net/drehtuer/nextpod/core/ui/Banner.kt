// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** What a [Banner] or a card is about. Its colours never stand alone: there is always an icon and a sentence. */
enum class Tone {
    /** Something runs, or simply is. */
    NEUTRAL,

    /** No connection, or waiting. Not an error. */
    OFFLINE,
    OK,
    ERROR,
}

/** Ground, text and icon of a [Tone]. */
data class ToneColors(val ground: Color, val text: Color, val icon: Color)

@Composable
fun Tone.colors(): ToneColors = with(MaterialTheme.colorScheme) {
    val sync = LocalSyncColors.current
    when (this@colors) {
        Tone.NEUTRAL -> ToneColors(surfaceContainer, onSurface, primary)
        Tone.OFFLINE -> ToneColors(sync.offlineContainer, onSurface, sync.offline)
        Tone.OK -> ToneColors(sync.okContainer, onSurface, sync.ok)
        Tone.ERROR -> ToneColors(errorContainer, onErrorContainer, error)
    }
}

/**
 * A message on its own ground: an icon, a sentence, and the buttons that fix it (`UI.adoc` §17).
 *
 * @param extra below the text, such as the progress of a download.
 * @param actions below the text, so that a long sentence and a large font leave them their room.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Banner(
    tone: Tone,
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    actions: (@Composable RowScope.(ink: Color) -> Unit)? = null,
) {
    val colors = tone.colors()
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.ground,
        contentColor = colors.text,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier =
            Modifier.padding(
                start = RowPadding,
                top = 12.dp,
                end = RowPadding,
                // A button brings its own room below its label.
                bottom = if (actions == null) 12.dp else 4.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            NextPodIcon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = colors.icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                extra?.invoke(this)
                actions?.let {
                    FlowRow(Modifier.offset(x = -TextButtonInset)) {
                        it(colors.text.takeIf { tone == Tone.ERROR } ?: MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

/** What Material puts to the left of a text button's label. Moving by it puts the label on the line of the text. */
val TextButtonInset = 12.dp
