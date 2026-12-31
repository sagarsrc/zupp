package com.zupp.gestures

import com.zupp.gestures.data.AppRef
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.HomePage
import com.zupp.gestures.data.WORKSPACE_CELLS
import com.zupp.gestures.data.WORKSPACE_COLS
import com.zupp.gestures.data.WORKSPACE_ROWS
import com.zupp.gestures.data.WorkspaceRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetWorkspaceTest {
    private lateinit var repository: WorkspaceRepository

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        repository = WorkspaceRepository.get(context)
        repository.setPages(
            listOf(HomePage("page-a", List(WORKSPACE_CELLS) { null })),
        )
    }

    @Test
    fun placeWidgetFallsBackToANewPageWhenPreferredPageIsFull() {
        // Fill page-a cells 0..11 with apps, leaving the last row (4 cells) free.
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        for (i in 0 until 16) cells[i] = HomeItem.App(AppRef("com.example.app$i", "Main"))
        repository.setPages(listOf(HomePage("page-a", cells)))

        val placed = repository.placeWidget(pageIndex = 0, appWidgetId = 7, spanX = 4, spanY = 2)

        assertEquals(1, placed)
        val second = repository.state.value.pages[1]
        val widget = second.cells[0] as HomeItem.Widget
        assertEquals(7, widget.appWidgetId)
        assertEquals(4, widget.spanX)
        assertEquals(2, widget.spanY)
        // Original page stays untouched.
        assertEquals(16, repository.state.value.pages[0].cells.count { it is HomeItem.App })
    }

    @Test
    fun placeWidgetUsesNextPageWhenPreferredPageHasNoRoom() {
        val full = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        for (i in full.indices) full[i] = HomeItem.App(AppRef("com.example.full$i", "Main"))
        val spare = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        repository.setPages(listOf(HomePage("page-a", full), HomePage("page-b", spare)))

        val placed = repository.placeWidget(pageIndex = 0, appWidgetId = 9, spanX = 3, spanY = 2)

        assertEquals(1, placed)
        val widget = repository.state.value.pages[1].cells[0] as HomeItem.Widget
        assertEquals(9, widget.appWidgetId)
        assertEquals(3, widget.spanX)
        assertEquals(2, widget.spanY)
    }

    @Test
    fun placeWidgetRejectsSpansLargerThanGrid() {
        val placed = repository.placeWidget(pageIndex = 0, appWidgetId = 5, spanX = 5, spanY = 2)
        assertEquals(-1, placed)
        assertTrue(repository.state.value.pages[0].cells.none { it is HomeItem.Widget })
    }

    @Test
    fun resizeWidgetUpdatesSpanAndAnchorWhenAreaIsFree() {
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Widget(itemId = "widget:1", appWidgetId = 1, spanX = 2, spanY = 2)
        val page = HomePage("page-a", cells)

        val grown = page.resizeWidget(
            itemId = "widget:1",
            anchorIndex = 0,
            spanX = 3,
            spanY = 2,
            cols = WORKSPACE_COLS,
            rows = WORKSPACE_ROWS,
        )
        assertNotNull(grown)
        val widget = grown!!.cells[0] as HomeItem.Widget
        assertEquals(3, widget.spanX)
        assertEquals(2, widget.spanY)
        assertEquals(1, grown.cells.count { it != null })

        // Move anchor and shrink at once.
        val moved = page.resizeWidget(
            itemId = "widget:1",
            anchorIndex = 5,
            spanX = 2,
            spanY = 1,
            cols = WORKSPACE_COLS,
            rows = WORKSPACE_ROWS,
        )
        assertNotNull(moved)
        assertEquals(1, moved!!.cells.count { it != null })
        val movedWidget = moved.cells[5] as HomeItem.Widget
        assertEquals(2, movedWidget.spanX)
        assertEquals(1, movedWidget.spanY)
    }

    @Test
    fun resizeWidgetRefusesToOverlapOtherItems() {
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Widget(itemId = "widget:1", appWidgetId = 1, spanX = 1, spanY = 1)
        cells[1] = HomeItem.App(AppRef("com.example.block", "Main"))
        val page = HomePage("page-a", cells)

        val grown = page.resizeWidget(
            itemId = "widget:1",
            anchorIndex = 0,
            spanX = 2,
            spanY = 1,
            cols = WORKSPACE_COLS,
            rows = WORKSPACE_ROWS,
        )
        assertEquals(null, grown)

        val movedOntoApp = page.resizeWidget(
            itemId = "widget:1",
            anchorIndex = 1,
            spanX = 1,
            spanY = 1,
            cols = WORKSPACE_COLS,
            rows = WORKSPACE_ROWS,
        )
        assertEquals(null, movedOntoApp)
    }

    @Test
    fun widgetSpansAreClampedToTheGridWhenNormalized() {
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[19] = HomeItem.Widget(itemId = "widget:1", appWidgetId = 1, spanX = 4, spanY = 5)
        val page = com.zupp.gestures.data.WorkspaceState(
            pages = listOf(HomePage("page-a", cells)),
            cols = WORKSPACE_COLS,
            rows = WORKSPACE_ROWS,
        ).normalized().pages.first()
        // Anchor at last column/row can only span 1x1 inside the grid.
        val widget = page.cells[19] as HomeItem.Widget
        assertEquals(1, widget.spanX)
        assertEquals(1, widget.spanY)
        assertFalse(page.widgetOccupiedCells(WORKSPACE_COLS, WORKSPACE_ROWS).isEmpty())
    }
}
