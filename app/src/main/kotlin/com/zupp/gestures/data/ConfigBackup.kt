package com.zupp.gestures.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full launcher configuration backup / restore.
 *
 * Every persistent launcher setting lives in SharedPreferences("zupp_prefs"): gesture bindings,
 * workspace pages/folders, dock, groups/sections, recent apps, app usage, appearance and feedback
 * flags. Export writes a typed JSON snapshot of the whole prefs file; import replaces it
 * atomically and the caller restarts the launcher so every repository reloads from disk.
 */
object ConfigBackup {
    private const val PREFS_NAME = "zupp_prefs"
    private const val FORMAT = "zupp-backup"
    private const val FORMAT_VERSION = 1

    fun encode(context: Context): String {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val data = JSONObject()
        for ((key, value) in prefs.all) {
            val entry = when (value) {
                is Boolean -> JSONObject().put("t", "b").put("v", value)
                is Int -> JSONObject().put("t", "i").put("v", value)
                is Long -> JSONObject().put("t", "l").put("v", value)
                is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
                is String -> JSONObject().put("t", "s").put("v", value)
                is Set<*> -> JSONObject().put("t", "ss").put(
                    "v",
                    JSONArray().apply { value.forEach { item -> put(item.toString()) } },
                )
                else -> null
            }
            if (entry != null) data.put(key, entry)
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", FORMAT_VERSION)
            .put("exportedAtMs", System.currentTimeMillis())
            .put("data", data)
            .toString(2)
    }

    /** Validates and replaces all launcher preferences with the backup content. */
    fun decode(context: Context, json: String): Boolean {
        return try {
            val root = JSONObject(json)
            if (root.optString("format") != FORMAT) return false
            if (root.optInt("version", 0) > FORMAT_VERSION) return false
            val data = root.optJSONObject("data") ?: return false
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit().clear()
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = data.optJSONObject(key) ?: continue
                when (entry.optString("t")) {
                    "b" -> editor.putBoolean(key, entry.optBoolean("v"))
                    "i" -> editor.putInt(key, entry.optInt("v"))
                    "l" -> editor.putLong(key, entry.optLong("v"))
                    "f" -> editor.putFloat(key, entry.optDouble("v").toFloat())
                    "s" -> editor.putString(key, entry.optString("v"))
                    "ss" -> {
                        val array = entry.optJSONArray("v")
                        val set = LinkedHashSet<String>()
                        if (array != null) {
                            for (i in 0 until array.length()) set.add(array.optString(i))
                        }
                        editor.putStringSet(key, set)
                    }
                }
            }
            editor.commit()
        } catch (_: Exception) {
            false
        }
    }

    fun exportTo(context: Context, uri: Uri): Boolean = try {
        val text = encode(context)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
        } != null
    } catch (_: Exception) {
        false
    }

    fun importFrom(context: Context, uri: Uri): Boolean = try {
        val text = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: return false
        decode(context, text)
    } catch (_: Exception) {
        false
    }
}
