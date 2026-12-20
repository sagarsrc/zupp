package com.zupp.gestures.ui.testpad

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zupp.gestures.core.gesture.GestureView
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.ui.common.displayTitle
import com.zupp.gestures.ui.common.gestureIcon
import com.zupp.gestures.ui.components.GlassCard
import com.zupp.gestures.ui.components.PrimaryButton
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.components.ZuppTopBar
import com.zupp.gestures.ui.theme.ZuppColors

@Composable
fun GesturePracticeScreen(
    bindings: Map<GestureId, ActionSpec>,
    hapticsEnabled: Boolean,
    onTrigger: (GestureId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var history by remember { mutableStateOf(emptyList<GestureId>()) }
    var detected by remember { mutableStateOf(emptySet<GestureId>()) }
    val lastGesture = history.firstOrNull()

    ZuppBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            ZuppTopBar("Gesture practice", subtitle = "Draw a gesture below", onBack = onBack)
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                val pad: @Composable (Modifier) -> Unit = { padModifier ->
                    PracticePad(
                        gesture = lastGesture,
                        action = lastGesture?.let { bindings[it] },
                        hapticsEnabled = hapticsEnabled,
                        onGesture = { gesture ->
                            history = listOf(gesture) + history.take(5)
                            detected = detected + gesture
                        },
                        modifier = padModifier,
                    )
                }
                val list: @Composable (Modifier) -> Unit = { listModifier ->
                    PracticeLog(history, detected, bindings, onTrigger, listModifier)
                }
                if (maxWidth >= 560.dp && maxHeight < 480.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        pad(Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp))
                        list(Modifier.weight(1f))
                    }
                } else {
                    val padHeight = minOf(300.dp, maxHeight * 0.52f)
                    Column(Modifier.fillMaxSize()) {
                        pad(Modifier.fillMaxWidth().height(padHeight))
                        list(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticePad(
    gesture: GestureId?,
    action: ActionSpec?,
    hapticsEnabled: Boolean,
    onGesture: (GestureId) -> Unit,
    modifier: Modifier,
) {
    GlassCard(modifier) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (gesture == null) {
                val pulse by rememberInfiniteTransition(label = "Practice prompt").animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1800)),
                    label = "Ring expansion",
                )
                Canvas(Modifier.size(200.dp)) {
                    drawCircle(
                        color = ZuppColors.Accent.copy(alpha = 0.42f * (1f - pulse)),
                        radius = size.minDimension * (0.28f + 0.21f * pulse),
                        style = Stroke(1.5.dp.toPx()),
                    )
                }
                Text("Try a swipe", style = MaterialTheme.typography.titleMedium, color = ZuppColors.Muted)
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        gesture.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZuppColors.Text,
                        textAlign = TextAlign.Center,
                    )
                    Text(gesture.hint, style = MaterialTheme.typography.bodyMedium, color = ZuppColors.Muted)
                    Text(
                        action?.displayTitle() ?: "Not set",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (action == null) ZuppColors.Muted else ZuppColors.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Keep the entire pad available for drawing, including the area over the result.
            AndroidView(
                factory = { GestureView(it) },
                modifier = Modifier.fillMaxSize(),
                onReset = null,
                onRelease = { view ->
                    view.onGesture = null
                    view.reset()
                },
                update = { view ->
                    view.hapticsEnabled = hapticsEnabled
                    view.onGesture = onGesture
                },
            )
        }
    }
}

@Composable
private fun PracticeLog(
    history: List<GestureId>,
    detected: Set<GestureId>,
    bindings: Map<GestureId, ActionSpec>,
    onTrigger: (GestureId) -> Unit,
    modifier: Modifier,
) {
    val latest = history.firstOrNull()
    val rows = remember { GestureId.homeScreen.chunked(2) }
    Column(modifier) {
        if (latest != null && bindings[latest] != null) {
            PrimaryButton(
                text = "Run action",
                onClick = { onTrigger(latest) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SectionLabel("All 13 home gestures") }
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (gesture in pair) {
                        GestureChip(
                            gesture = gesture,
                            detected = gesture in detected,
                            latest = gesture == latest,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { SectionLabel("Recent") }
            if (history.isEmpty()) {
                item {
                    Text(
                        "No gestures yet",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZuppColors.Muted,
                    )
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp)) {
                        history.forEachIndexed { index, gesture ->
                            if (index > 0) ZuppDivider()
                            Column(Modifier.padding(vertical = 12.dp).semantics(mergeDescendants = true) {}) {
                                Text(gesture.title, style = MaterialTheme.typography.titleSmall, color = ZuppColors.Text)
                                Text(
                                    bindings[gesture]?.displayTitle() ?: "Not set",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureChip(gesture: GestureId, detected: Boolean, latest: Boolean, modifier: Modifier) {
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .background(if (latest) ZuppColors.PanelHi else ZuppColors.Panel, shape)
            .border(1.dp, if (latest) ZuppColors.Accent else ZuppColors.Stroke, shape)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            gestureIcon(gesture),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (latest) ZuppColors.Accent else ZuppColors.Muted,
        )
        Text(
            gesture.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = ZuppColors.Text,
        )
        if (detected) {
            Icon(Icons.Rounded.Check, "Detected", Modifier.size(16.dp), tint = ZuppColors.Accent)
        }
    }
}
