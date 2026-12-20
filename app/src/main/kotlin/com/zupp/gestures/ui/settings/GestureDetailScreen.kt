package com.zupp.gestures.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zupp.gestures.core.model.ActionRequirement
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.ui.common.actionIcon
import com.zupp.gestures.ui.common.displayTitle
import com.zupp.gestures.ui.common.gestureIcon
import com.zupp.gestures.ui.components.*
import com.zupp.gestures.ui.settings.pickers.AppPicker
import com.zupp.gestures.ui.settings.pickers.ShortcutPicker
import com.zupp.gestures.ui.theme.ZuppColors

private enum class Step { ACTIONS, APP, SHORTCUT }

@Composable
fun GestureDetailScreen(
    gesture: GestureId,
    current: ActionSpec?,
    apps: List<AppInfo>,
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onBind: (ActionSpec?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable(gesture) { mutableStateOf(Step.ACTIONS) }
    val scroll = rememberScrollState()
    val internalBack: () -> Unit = {
        if (step == Step.ACTIONS) onBack() else step = Step.ACTIONS
    }
    BackHandler(onBack = internalBack)

    when (step) {
        Step.APP -> AppPicker(
            apps = apps,
            onPick = { app ->
                onBind(ActionSpec(ActionType.LAUNCH_APP, app.packageName, app.activityName, label = app.label))
            },
            onBack = internalBack,
            modifier = modifier,
        )
        Step.SHORTCUT -> ShortcutPicker(
            apps = apps,
            onPick = { shortcut ->
                onBind(
                    ActionSpec(
                        ActionType.LAUNCH_SHORTCUT,
                        shortcut.packageName,
                        shortcutId = shortcut.shortcutId,
                        label = shortcut.label,
                    )
                )
            },
            onBack = internalBack,
            modifier = modifier,
        )
        Step.ACTIONS -> ZuppBackground(modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                ZuppTopBar(
                    title = gesture.title,
                    subtitle = gesture.hint,
                    onBack = internalBack,
                    actions = {
                        if (current != null) {
                            TextButton(onClick = { onBind(null) }) {
                                Text("Clear", color = ZuppColors.Muted, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    },
                )
                Column(
                    Modifier.verticalScroll(scroll)
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 32.dp)
                ) {
                    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(gestureIcon(gesture), size = 56.dp, iconSize = 28.dp)
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text(
                                    text = if (current == null) "Not set" else "Currently set to",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZuppColors.Muted,
                                )
                                Text(
                                    text = current?.displayTitle() ?: gesture.hint,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (current == null) ZuppColors.Muted else ZuppColors.Accent,
                                )
                            }
                        }
                        if (current != null) {
                            Text(
                                text = gesture.hint,
                                modifier = Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZuppColors.Muted,
                            )
                        }
                    }
                    SectionLabel("Choose an action", Modifier.padding(top = 16.dp))
                    GlassCard(Modifier.fillMaxWidth()) {
                        ActionType.pickerOrder.forEach { type ->
                            ActionRow(type, current?.type == type, isAccessibilityEnabled) {
                                when (type) {
                                    ActionType.LAUNCH_APP -> step = Step.APP
                                    ActionType.LAUNCH_SHORTCUT -> step = Step.SHORTCUT
                                    else -> {
                                        onBind(ActionSpec.builtin(type))
                                        if (type.requirement == ActionRequirement.ACCESSIBILITY &&
                                            !isAccessibilityEnabled
                                        ) {
                                            onOpenAccessibilitySettings()
                                        }
                                    }
                                }
                            }
                            ZuppDivider(Modifier.padding(start = 72.dp, end = 16.dp))
                        }
                        ActionRow(null, current == null, isAccessibilityEnabled) { onBind(null) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    type: ActionType?,
    active: Boolean,
    accessibilityEnabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .semantics { selected = active }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(
            icon = type?.let(::actionIcon) ?: Icons.Rounded.Close,
            tint = if (active) ZuppColors.Accent else ZuppColors.Muted,
            background = if (active) ZuppColors.Accent.copy(alpha = 0.12f) else ZuppColors.PanelHi,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                type?.title ?: "Not set",
                style = MaterialTheme.typography.titleMedium,
                color = if (active) ZuppColors.Accent else ZuppColors.Text,
            )
            Text(
                type?.description ?: "Leave this gesture unassigned",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
            if (type?.requirement == ActionRequirement.ACCESSIBILITY) {
                StatusPill(
                    text = if (accessibilityEnabled) "Accessibility · ready" else "Needs accessibility",
                    active = accessibilityEnabled,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ZuppColors.Muted)
    }
}
