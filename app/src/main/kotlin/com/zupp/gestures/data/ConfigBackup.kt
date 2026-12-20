package com.zupp.gestures.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri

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

    fun encode(context: Context): String {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ConfigBackupCodec.encode(readEntries(prefs), System.currentTimeMillis())
    }

    /** Validates and replaces all launcher preferences with the backup content. */
    fun decode(context: Context, json: String): Boolean {
        val entries = ConfigBackupCodec.decode(json) ?: return false
        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit().clear()
            for ((key, value) in entries) writeEntry(editor, key, value)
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

    private fun readEntries(prefs: SharedPreferences): Map<String, BackupValue> {
        val result = LinkedHashMap<String, BackupValue>()
        for ((key, value) in prefs.all) {
            val entry = when (value) {
                is Boolean -> BackupValue.Bool(value)
                is Int -> BackupValue.IntValue(value)
                is Long -> BackupValue.LongValue(value)
                is Float -> BackupValue.FloatValue(value)
                is String -> BackupValue.Str(value)
                is Set<*> -> BackupValue.StrSet(value.map { it.toString() }.toSet())
                else -> null
            }
            if (entry != null) result[key] = entry
        }
        return result
    }

    private fun writeEntry(
        editor: SharedPreferences.Editor,
        key: String,
        value: BackupValue,
    ) {
        when (value) {
            is BackupValue.Bool -> editor.putBoolean(key, value.value)
            is BackupValue.IntValue -> editor.putInt(key, value.value)
            is BackupValue.LongValue -> editor.putLong(key, value.value)
            is BackupValue.FloatValue -> editor.putFloat(key, value.value)
            is BackupValue.Str -> editor.putString(key, value.value)
            is BackupValue.StrSet -> editor.putStringSet(key, value.value)
        }
    }
}
