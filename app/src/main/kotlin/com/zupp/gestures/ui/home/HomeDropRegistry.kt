package com.zupp.gestures.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** A home-grid cell under a folder drag-out drop point. */
data class HomeDropTarget(
    val pageId: String,
    val cellIndex: Int,
)

/**
 * Layout registry shared between the Home workspace and the folder modal. The workspace
 * updates each cell's root bounds while laid out; folder drag-out queries the cell under the
 * release point so the app sticks to where it was dropped.
 */
class HomeDropRegistry {
    private val cells = mutableMapOf<String, Pair<HomeDropTarget, Rect>>()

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
}
