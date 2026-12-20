package com.zupp.gestures.data

import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import java.net.URLDecoder
import java.net.URLEncoder

object ActionCodec {
    fun encode(spec: ActionSpec): String = when (spec.type) {
        ActionType.LAUNCH_APP ->
            "app|${field(spec.packageName)}|${field(spec.className)}|${field(spec.label)}"
        ActionType.LAUNCH_SHORTCUT ->
            "shortcut|${field(spec.packageName)}|${field(spec.shortcutId)}|${field(spec.label)}"
        else -> "builtin|${spec.type.name}"
    }

    private fun field(value: String?): String = URLEncoder.encode(value.orEmpty(), "UTF-8")

    fun decode(raw: String?): ActionSpec? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|', limit = 5)
        if (parts[0] == "builtin") {
            if (parts.size != 2) return null
            val type = ActionType.entries.firstOrNull { !it.configurable && it.name == parts[1] }
            return type?.let { ActionSpec.builtin(it) }
        }

        if (parts.size != 4 || (parts[0] != "app" && parts[0] != "shortcut")) return null
        return try {
            val pkg = URLDecoder.decode(parts[1], "UTF-8").takeIf { it.isNotBlank() } ?: return null
            val target = URLDecoder.decode(parts[2], "UTF-8")
            val label = URLDecoder.decode(parts[3], "UTF-8").ifEmpty { null }
            if (parts[0] == "app") {
                ActionSpec(ActionType.LAUNCH_APP, pkg, className = target.ifEmpty { null }, label = label)
            } else {
                if (target.isBlank()) return null
                ActionSpec(ActionType.LAUNCH_SHORTCUT, pkg, shortcutId = target, label = label)
            }
        } catch (_: IllegalArgumentException) {
            // Truncated or non-hex percent escape in a stored field.
            null
        }
    }
}
