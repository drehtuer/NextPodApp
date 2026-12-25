// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// The three buttons of the app (`UI.adoc` §17). All are at least 48 dp high, and their label may wrap
// at a large font size, because cutting it off would hide what the button does.

/** The one main action of a screen. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        enabled = enabled,
        contentPadding = ButtonPadding,
    ) { ButtonLabel(text, icon) }
}

/** Any other action that needs a visible edge. */
@Composable
fun SideButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        enabled = enabled,
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border =
        BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) { ButtonLabel(text, icon) }
}

/** An action in a row, a banner or a dialog. [color] is for the error colour, or the ink of a banner. */
@Composable
fun PlainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = MinTouchTarget, minHeight = MinTouchTarget),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
private fun RowScope.ButtonLabel(text: String, @DrawableRes icon: Int?) {
    if (icon != null) {
        NextPodIcon(icon, contentDescription = null, modifier = Modifier.size(ButtonIconSize))
        Spacer(Modifier.width(ButtonIconGap))
    }
    Text(
        text,
        modifier = Modifier.weight(1f, fill = false),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A button that is only an icon. [label] is what a screen reader says, so it is not optional.
 *
 * @param badge a dot at the icon. It says nothing to a screen reader, so [label] has to.
 */
@Composable
fun NextPodIconButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    badge: Boolean = false,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = MinTouchTarget, minHeight = MinTouchTarget),
        enabled = enabled,
    ) {
        BadgedBox(badge = { if (badge) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
            NextPodIcon(icon, contentDescription = label, tint = LocalContentColor.current)
        }
    }
}

private val ButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
private val ButtonIconSize = 20.dp
private val ButtonIconGap = 8.dp
