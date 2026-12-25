// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The top bar of a screen below the start screen: back, a title of one line, and icon buttons. */
@Composable
fun NextPodTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    NextPodTopBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigation = { NextPodIconButton(NextPodIcons.Back, "Back", onBack) },
        actions = actions,
    )
}

/** @param raised on the ground of the cards, for the bar that replaces the normal one while selecting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextPodTopBar(
    title: @Composable () -> Unit,
    navigation: @Composable () -> Unit = {},
    raised: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val ground = if (raised) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
    TopAppBar(
        title = title,
        navigationIcon = navigation,
        actions = actions,
        colors =
        TopAppBarDefaults.topAppBarColors(
            containerColor = ground,
            // Material changes the ground when the list scrolls. The design has one ground (§17).
            scrolledContainerColor = ground,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** The bar at the bottom with the decision a screen asks for. */
@Composable
fun NextPodBottomBar(content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.widthIn(max = MaxContentWidth).padding(horizontal = RowPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}
