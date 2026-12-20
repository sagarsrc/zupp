package com.zupp.gestures.data

import org.json.JSONArray
import org.json.JSONObject

/** Typed value persisted in a Zupp configuration backup. */
sealed interface BackupValue {
    data class Bool(val value: Boolean) : BackupValue
    data class IntValue(val value: Int) : BackupValue
    data class LongValue(val value: Long) : BackupValue
    data class FloatValue(val value: Float) : BackupValue
    data class Str(val value: String) : BackupValue
    data class StrSet(val value: Set<String>) : BackupValue
}

/**
 * Pure JSON codec for configuration backups (no Android dependencies, unit-testable).
 * Format: `{ "format": "zupp-backup", "version": 1, "exportedAtMs": ..., "data": {
 * key: { "t": "b"|"i"|"l"|"f"|"s"|"ss", "v": ... } } }`.
 */
object ConfigBackupCodec {
    const val FORMAT = "zupp-backup"
    const val VERSION = 1

    fun encode(entries: Map<String, BackupValue>, nowMs: Long): String {
        val data = JSONObject()
        for ((key, value) in entries) {
            val entry = when (value) {
                is BackupValue.Bool -> JSONObject().put("t", "b").put("v", value.value)
                is BackupValue.IntValue -> JSONObject().put("t", "i").put("v", value.value)
                is BackupValue.LongValue -> JSONObject().put("t", "l").put("v", value.value)
                is BackupValue.FloatValue -> JSONObject().put("t", "f").put("v", value.value.toDouble())
                is BackupValue.Str -> JSONObject().put("t", "s").put("v", value.value)
                is BackupValue.StrSet -> JSONObject().put("t", "ss").put(
                    "v",
                    JSONArray().apply { value.value.forEach { put(it) } },
                )
            }
            data.put(key, entry)
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAtMs", nowMs)
            .put("data", data)
            .toString(2)
    }

    /** Parses a backup string; returns null for malformed JSON, wrong format or newer versions. */
    fun decode(json: String): Map<String, BackupValue>? {
        return try {
            val root = JSONObject(json)
            if (root.optString("format") != FORMAT) return null
            val version = root.optInt("version", 0)
            if (version < 1 || version > VERSION) return null
            val data = root.optJSONObject("data") ?: return null
            val result = LinkedHashMap<String, BackupValue>()
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = data.optJSONObject(key) ?: continue
                val value: BackupValue? = when (entry.optString("t")) {
                    "b" -> BackupValue.Bool(entry.optBoolean("v"))
                    "i" -> BackupValue.IntValue(entry.optInt("v"))
                    "l" -> BackupValue.LongValue(entry.optLong("v"))
                    "f" -> BackupValue.FloatValue(entry.optDouble("v").toFloat())
                    "s" -> BackupValue.Str(entry.optString("v"))
                    "ss" -> {
                        val array = entry.optJSONArray("v")
                        val set = LinkedHashSet<String>()
                        if (array != null) {
                            for (i in 0 until array.length()) set.add(array.optString(i))
                        }
                        BackupValue.StrSet(set)
                    }
                    else -> null
                }
                if (value != null) result[key] = value
            }
            result
        } catch (_: Exception) {
            null
        }
    }
}
