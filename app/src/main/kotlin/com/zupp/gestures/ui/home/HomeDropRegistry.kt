package com.zupp.gestures.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

/** A home-grid cell under a folder drag-out drop point. */
data class HomeDropTarget(
    val pageId: String,
    val cellIndex: Int,
)

/**
 * Layout registry shared between the Home workspace, the dock, the folder modal and the
 * drawer drag overlay. The workspace updates each cell's root bounds while laid out; the
 * dock registers its four slot bounds. Drag-out / drag-in code queries the target under the
 * release point so apps stick to where they were dropped.
 */
class HomeDropRegistry {
    private val cells = mutableMapOf<String, Pair<HomeDropTarget, Rect>>()
    private val dockSlots = mutableMapOf<Int, Rect>()
    private var dockBounds: Rect? = null

    fun update(pageId: String, cellIndex: Int, bounds: Rect) {
        cells["$pageId#$cellIndex"] = HomeDropTarget(pageId, cellIndex) to bounds
    }

    fun clear(pageId: String) {
        val prefix = "$pageId#"
        cells.keys.filter { it.startsWith(prefix) }.forEach { cells.remove(it) }
    }

    fun targetAt(position: Offset): HomeDropTarget? =
        cells.values.firstOrNull { (_, bounds) -> bounds.contains(position) }?.first

    fun boundsAt(position: Offset): Rect? =
        cells.values.firstOrNull { (_, bounds) -> bounds.contains(position) }?.second

    fun updateDockSlot(index: Int, bounds: Rect) {
        dockSlots[index] = bounds
    }

    fun updateDockBounds(bounds: Rect) {
        dockBounds = bounds
    }

    fun clearDock() {
        dockSlots.clear()
        dockBounds = null
    }

    fun dockBarBounds(): Rect? = dockBounds

    fun dockSlotBounds(index: Int): Rect? = dockSlots[index]

    /** Nearest dock slot (0..3) when [position] is over the dock bar, otherwise null. */
    fun dockSlotAt(position: Offset): Int? {
        val bar = dockBounds ?: return null
        if (!bar.contains(position)) return null
        dockSlots.entries.firstOrNull { (_, rect) -> rect.contains(position) }?.let { return it.key }
        return dockSlots.minByOrNull { (_, rect) -> abs(rect.center.x - position.x) }?.key
    }
}
