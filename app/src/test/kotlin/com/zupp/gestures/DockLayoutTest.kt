package com.zupp.gestures

import com.zupp.gestures.data.DockLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class DockLayoutTest {
    @Test
    fun droppingNewAppOnOccupiedSlotReplacesThatSlot() {
        val dock = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "x", "c", "d"), DockLayout.dropNew(dock, "x", 1))
    }

    @Test
    fun droppingNewAppOnEmptySlotAppendsInOrder() {
        val dock = listOf("a", "b")
        assertEquals(listOf("a", "b", "x"), DockLayout.dropNew(dock, "x", 2))
        assertEquals(listOf("a", "b", "x"), DockLayout.dropNew(dock, "x", 3))
    }

    @Test
    fun draggingDockIconReordersWithoutLosingIcons() {
        val dock = listOf("a", "b", "c")
        assertEquals(listOf("b", "c", "a"), DockLayout.moveToSlot(dock, "a", 2))
        assertEquals(listOf("c", "a", "b"), DockLayout.moveToSlot(dock, "c", 0))
        assertEquals(listOf("a", "c", "b"), DockLayout.moveToSlot(dock, "b", 2))
        assertEquals(listOf("b", "c", "a"), DockLayout.moveToSlot(dock, "a", 3))
    }

    @Test
    fun droppingAnAppAlreadyInDockMovesItInsteadOfDuplicating() {
        val dock = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), DockLayout.dropNew(dock, "a", 2))
        assertEquals(4, DockLayout.dropNew(dock, "a", 2).size)
    }

    @Test
    fun removingAnAppCompactsTheDock() {
        assertEquals(listOf("a", "c"), DockLayout.remove(listOf("a", "b", "c"), "b"))
        assertEquals(listOf("a", "b"), DockLayout.remove(listOf("a", "b"), "missing"))
    }
}
