package com.zupp.gestures.ui.home

import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo

data class HomeState(
    val dockApps: List<AppInfo> = emptyList(),
    /** Canonical pinned package order (may include an app temporarily unresolved). */
    val dockPackages: List<String> = emptyList(),
    val dockVisible: Boolean = true,
    val hapticsEnabled: Boolean = true,
    /** Derived from the current bindings, e.g. "Swipe up → Open app drawer · Pinch in → Open Zupp settings". */
    val hint: String = "",
    /** True while Zupp is not the device's default home app. */
    val needsSetup: Boolean = false,
    val needsAccessibility: Boolean = false,
    /** Bound gestures, exposed to accessibility services as custom actions. */
    val boundGestures: Map<GestureId, ActionSpec> = emptyMap(),
    /** Render monochrome icons tinted when available. */
    val themedIcons: Boolean = false,
    /** Show notification dots on icons (needs notification access). */
    val showBadges: Boolean = false,
    val badges: Map<String, Int> = emptyMap(),
)
