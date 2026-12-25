// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import net.drehtuer.nextpod.core.ui.GroupHeading
import net.drehtuer.nextpod.core.ui.MinTouchTarget
import net.drehtuer.nextpod.core.ui.NextPodIcon
import net.drehtuer.nextpod.core.ui.NextPodIcons
import net.drehtuer.nextpod.core.ui.NextPodMenu
import net.drehtuer.nextpod.core.ui.NextPodMenuItem
import net.drehtuer.nextpod.core.ui.RowDivider
import net.drehtuer.nextpod.core.ui.RowPadding

// The pieces every group of the settings is built from. The screen says which rows exist and in which
// order; this file says what a row looks like.

/** @param first without the line above, which separates a group from the one before it. */
@Composable
internal fun GroupHeader(text: String, first: Boolean = false) {
    if (!first) RowDivider(Modifier.padding(horizontal = RowPadding).padding(top = 8.dp))
    GroupHeading(text)
}

/**
 * @param onClick `null` for a row that only informs. The whole row is the target, and the arrow only
 *   shows that there is one (`UI.adoc` §18).
 * @param enabled a disabled row stays where it is and goes grey: the backup rows are disabled while a zip
 *   is written, and a row that vanished meanwhile would look like a crash.
 */
@Composable
internal fun SettingsRow(
    title: String,
    detail: String?,
    onClick: (() -> Unit)?,
    isWarning: Boolean = false,
    enabled: Boolean = true,
    @DrawableRes opens: Int = NextPodIcons.ChevronRight,
    state: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(enabled = enabled, onClick = onClick) else it }
            .heightIn(min = MinTouchTarget)
            .padding(horizontal = RowPadding, vertical = RowInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, detail, isWarning, enabled, Modifier.weight(1f))
        state?.invoke()
        if (onClick != null) NextPodIcon(opens, contentDescription = null)
    }
}

@Composable
private fun RowText(title: String, detail: String?, isWarning: Boolean, enabled: Boolean, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) ink else ink.copy(alpha = DISABLED),
        )
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = detailColor(isWarning),
                maxLines = MAX_DETAIL_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun detailColor(isWarning: Boolean): Color =
    if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

/** The whole row switches, so that nobody has to hit the small switch at its end. */
@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = MinTouchTarget)
            .padding(horizontal = RowPadding, vertical = RowInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowPadding),
    ) {
        RowText(title, detail, isWarning = false, enabled = true, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A setting with a few fixed values: the current one is in the row, the others in a menu. */
@Composable
internal fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    detail: String? = null,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.DropdownList) { open = true }
            .heightIn(min = MinTouchTarget)
            .padding(horizontal = RowPadding, vertical = RowInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RowText(title, detail, isWarning = false, enabled = true, Modifier.weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label(selected),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                NextPodIcon(
                    NextPodIcons.ChevronDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            NextPodMenu(expanded = open, onDismiss = { open = false }) {
                options.forEach { option ->
                    NextPodMenuItem(
                        text = label(option),
                        icon = NextPodIcons.Check.takeIf { option == selected },
                        onClick = {
                            open = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

private val RowInset = 12.dp
private const val DISABLED = 0.38f
private const val MAX_DETAIL_LINES = 3

/** Coarse on purpose, and shared with S1's row: nobody needs seconds here. */
internal fun relativeTime(then: Instant, now: Instant): String {
    val minutes =
        java.time.Duration
            .between(then, now)
            .toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < MINUTES_PER_HOUR -> "$minutes min ago"
        minutes < MINUTES_PER_DAY -> "${minutes / MINUTES_PER_HOUR} h ago"

        else -> "${minutes / MINUTES_PER_DAY} d ago"
    }
}

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 60 * 24
