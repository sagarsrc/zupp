package com.zupp.gestures

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zupp.gestures.data.ConfigBackup
import java.io.File

/**
 * Shell-only configuration export for release tooling (`scripts/save-config.sh`).
 *
 * Protected in the manifest by `android.permission.DUMP`, which is granted to adb shell and
 * system processes, so a normal third-party app cannot invoke it. Writes the same typed JSON as
 * Settings -> Backup & restore -> Save configuration into the app's external files directory so
 * `adb pull` can read it without UI automation, root, or a debuggable build.
 */
class ConfigExportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_EXPORT) return
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(dir, FILE_NAME)
        val ok = runCatching {
            dir.mkdirs()
            val tmp = File(dir, "$FILE_NAME.tmp")
            tmp.writeText(ConfigBackup.encode(context))
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }.isSuccess
        setResultCode(if (ok) 0 else 1)
        setResultData(if (ok) file.absolutePath else "export failed")
    }

    companion object {
        const val ACTION_EXPORT = "com.zupp.gestures.action.EXPORT_CONFIG"
        const val FILE_NAME = "zupp-config-export.json"
    }
}
