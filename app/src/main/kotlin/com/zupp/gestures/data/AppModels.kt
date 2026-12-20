package com.zupp.gestures.data

import androidx.compose.ui.graphics.ImageBitmap

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap? = null,
    /** Monochrome (themed icon) layer rendered white-on-transparent, if the app provides one. */
    val iconMonochrome: ImageBitmap? = null,
) {
    val key: String get() = "$packageName/$activityName"
    val ref: AppRef get() = AppRef(packageName, activityName)
}

data class ShortcutInfo(
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val appLabel: String = "",
    val icon: ImageBitmap? = null,
)
