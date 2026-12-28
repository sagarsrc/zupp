package com.zupp.gestures.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zupp.gestures.ui.components.GlassIconButton

/**
 * Round settings gear. Each pane places its own instance in its header row so it slides
 * with the pane and shares the 20dp right gutter (and sits in the same row as the drawer's
 * search pill).
 */
@Composable
internal fun PaneGear(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassIconButton(
        icon = Icons.Rounded.Settings,
        onClick = onClick,
        modifier = modifier,
        contentDescription = "Zupp settings",
        size = 42.dp,
        iconSize = 19.dp,
    )
}
