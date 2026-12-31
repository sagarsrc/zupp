package com.zupp.gestures.data

/**
 * Pure ordering rules for the quick-launch dock. The dock is always four slots:
 * dropping an app from outside onto an occupied slot replaces that slot; dropping on an
 * empty slot (or past the last app) appends. Dragging an icon already in the dock
 * moves it to the target slot instead of duplicating or replacing another icon.
 */
object DockLayout {
    const val MAX_APPS = 4

    /** Add [packageName] from outside the dock at [targetSlot]. */
    fun dropNew(current: List<String>, packageName: String, targetSlot: Int): List<String> {
        val clean = current.filter { it.isNotBlank() }.distinct()
        if (packageName.isBlank()) return clean
        val existing = clean.indexOf(packageName)
        if (existing >= 0) return move(clean, existing, targetSlot)
        val slot = targetSlot.coerceIn(0, MAX_APPS - 1)
        return if (slot < clean.size) {
            clean.toMutableList().also { it[slot] = packageName }
        } else {
            (clean + packageName).take(MAX_APPS)
        }
    }

    /** Move [packageName] to [targetSlot] when it is already in the dock. */
    fun moveToSlot(current: List<String>, packageName: String, targetSlot: Int): List<String> {
        val clean = current.filter { it.isNotBlank() }.distinct()
        val from = clean.indexOf(packageName)
        if (from < 0) return dropNew(clean, packageName, targetSlot)
        return move(clean, from, targetSlot)
    }

    /** Move the app at [fromIndex] so it lands at [targetSlot]. */
    fun move(current: List<String>, fromIndex: Int, targetSlot: Int): List<String> {
        if (fromIndex !in current.indices) return current
        val list = current.toMutableList()
        val item = list.removeAt(fromIndex)
        val target = targetSlot.coerceIn(0, list.size)
        list.add(target, item)
        return list.take(MAX_APPS)
    }

    fun remove(current: List<String>, packageName: String): List<String> =
        current.filterNot { it == packageName }.distinct()
}
