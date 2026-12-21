package com.zupp.gestures.ui.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.zupp.gestures.ui.components.GhostButton
import com.zupp.gestures.R
import com.zupp.gestures.ui.components.GlassCard
import com.zupp.gestures.ui.components.IconBadge
import com.zupp.gestures.ui.components.PrimaryButton
import com.zupp.gestures.ui.components.StatusPill
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    isDefaultLauncher: Boolean,
    isAccessibilityEnabled: Boolean,
    onRequestDefaultLauncher: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenPractice: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: Int = 0,
    onPageChanged: (Int) -> Unit = {},
) {
    val pager = rememberPagerState(initialPage = initialPage.coerceIn(0, 3), pageCount = { 4 })
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.currentPage) { onPageChanged(pager.currentPage) }

    ZuppBackground(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                val next: () -> Unit = {
                    scope.launch { pager.animateScrollToPage(page + 1) }
                }
                when (page) {
                    0 -> SetupPage(actions = {
                        PrimaryButton("Get started", next, Modifier.widthIn(min = 190.dp, max = 300.dp))
                    }) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_zupp_logo),
                            contentDescription = "Zupp",
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Your home screen, all gestures.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZuppColors.Text,
                        )
                        Description(
                            "Swipe up to see your apps or pinch in to open Zupp settings. " +
                                "You can change what each gesture does.",
                        )
                    }
                    1 -> PermissionPage(
                        title = "Default launcher",
                        icon = Icons.Rounded.Home,
                        description = "Zupp is a home screen. It only gets your gestures when " +
                            "it's the default launcher. Android will ask which home app to use.",
                        ready = isDefaultLauncher,
                        requestLabel = "Set Zupp as default launcher",
                        onRequest = onRequestDefaultLauncher,
                        onNext = next,
                        footnote = "To switch back anytime: Android Settings → Apps → " +
                            "Default apps → Home app, or use the button below.",
                        readyActionLabel = "Change home app",
                        onReadyAction = onOpenHomeSettings,
                    )
                    2 -> PermissionPage(
                        title = "Accessibility actions",
                        icon = Icons.Rounded.AccessibilityNew,
                        description = "Zupp uses its accessibility service to open notifications, " +
                            "Quick Settings and recent apps, or lock your screen. " +
                            "It never reads your screen content.",
                        ready = isAccessibilityEnabled,
                        requestLabel = "Enable accessibility actions",
                        onRequest = onRequestAccessibility,
                        onNext = next,
                    )
                    3 -> SetupPage(actions = {
                        if (!isDefaultLauncher) {
                            PrimaryButton(
                                text = "Set Zupp as default launcher",
                                onClick = onRequestDefaultLauncher,
                                modifier = Modifier.widthIn(min = 190.dp, max = 320.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        GhostButton(
                            "Try the gesture pad",
                            onOpenPractice,
                            Modifier.widthIn(min = 190.dp, max = 300.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            text = "Start using Zupp",
                            onClick = onDone,
                            modifier = Modifier.widthIn(min = 190.dp, max = 300.dp),
                            enabled = isDefaultLauncher,
                        )
                        TextButton(onClick = onOpenHomeSettings) {
                            Text("Use another launcher", color = ZuppColors.Muted)
                        }
                    }) {
                        PageTitle("Ready to try Zupp")
                        Description(
                            if (isDefaultLauncher && isAccessibilityEnabled) {
                                "Try a gesture on the practice pad or go straight to your home screen."
                            } else {
                                "Practice now, or finish setup later from the Settings pill on your home screen."
                            },
                        )
                        Spacer(Modifier.height(18.dp))
                        GlassCard(contentPadding = PaddingValues(horizontal = 16.dp)) {
                            ChecklistRow("Default launcher", isDefaultLauncher)
                            ZuppDivider()
                            ChecklistRow("Accessibility", isAccessibilityEnabled)
                        }
                        if (!isDefaultLauncher) {
                            Text(
                                text = "Heads up: Zupp isn't your home app yet. Gestures only work " +
                                    "while Zupp is your home screen. Pressing Home will open your old launcher.",
                                modifier = Modifier.padding(top = 14.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuppColors.Accent,
                            )
                        }
                    }
                }
            }
            PageIndicator(pager.currentPage, pager.pageCount)
        }
    }
}

@Composable
private fun SetupPage(
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            content()
        }
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            actions()
        }
    }
}

@Composable
private fun PermissionPage(
    title: String,
    icon: ImageVector,
    description: String,
    ready: Boolean,
    requestLabel: String,
    onRequest: () -> Unit,
    onNext: () -> Unit,
    footnote: String? = null,
    readyActionLabel: String? = null,
    onReadyAction: (() -> Unit)? = null,
) {
    SetupPage(actions = {
        if (ready) {
            PrimaryButton("Continue", onNext, Modifier.widthIn(min = 190.dp, max = 300.dp))
            if (readyActionLabel != null && onReadyAction != null) {
                TextButton(onClick = onReadyAction) {
                    Text(readyActionLabel, color = ZuppColors.Text)
                }
            }
        } else {
            PrimaryButton(requestLabel, onRequest, Modifier.widthIn(min = 190.dp, max = 320.dp))
            TextButton(onClick = onNext) {
                Text("Skip for now", color = ZuppColors.Text)
            }
            if (readyActionLabel != null && onReadyAction != null) {
                TextButton(onClick = onReadyAction) {
                    Text(readyActionLabel, color = ZuppColors.Muted)
                }
            }
        }
    }) {
        IconBadge(icon, size = 52.dp, iconSize = 26.dp)
        Spacer(Modifier.height(18.dp))
        PageTitle(title)
        Description(description)
        Spacer(Modifier.height(16.dp))
        StatusPill(if (ready) "Ready" else "Needed", active = ready)
        if (footnote != null) {
            Text(
                text = footnote,
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
        }
    }
}

@Composable
private fun PageTitle(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        color = ZuppColors.Text,
    )
}

@Composable
private fun Description(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 10.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = ZuppColors.Muted,
    )
}

@Composable
private fun ChecklistRow(title: String, ready: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = ZuppColors.Text,
        )
        if (ready) {
            Icon(Icons.Rounded.Check, contentDescription = "Ready", tint = ZuppColors.Accent)
        } else {
            Text("Off", style = MaterialTheme.typography.bodyMedium, color = ZuppColors.Muted)
        }
    }
}

@Composable
private fun PageIndicator(current: Int, count: Int) {
    Row(
        modifier = Modifier.padding(vertical = 16.dp)
            .semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 18.dp else 6.dp, label = "Page dot")
            Spacer(
                Modifier.size(width, 6.dp)
                    .background(if (selected) ZuppColors.Accent else ZuppColors.Muted, CircleShape),
            )
        }
    }
}
