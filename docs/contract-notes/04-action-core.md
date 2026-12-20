Android's LauncherApps.startShortcut requires a non-null user. Both shortcut calls use
Process.myUserHandle() as specified in assignment 4. The API 37 SDK declares
getShortcutIntent(packageName, shortcutId, options, user) as returning a PendingIntent
(available since API 31). The fallback calls PendingIntent.send() because
Context.startActivity() requires an Intent.
