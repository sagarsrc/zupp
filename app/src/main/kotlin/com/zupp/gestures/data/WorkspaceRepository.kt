package com.zupp.gestures.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.abs

/**
 * Persists the home-screen pages (apps + folders). The dock stays in [SettingsRepository]
 * (`dockPackages`). Backed by SharedPreferences with JSON.
 */
class WorkspaceRepository private constructor(context: Context) {
    private val preferences: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences("zupp_prefs", Context.MODE_PRIVATE)
    } catch (error: RuntimeException) {
        Log.w(TAG, "Workspace storage unavailable", error)
        null
    }

    private val mutableState: MutableStateFlow<WorkspaceState>
    private val seeded: Boolean
    private val stockApplied: Boolean
    private val homeClean: Boolean

    init {
        val saved = preferences?.getString(KEY_WORKSPACE, null)
        val savedSeeded = preferences?.getBoolean(KEY_SEEDED, false) ?: false
        val decoded = WorkspaceCodec.decode(saved)
        mutableState = MutableStateFlow(decoded ?: WorkspaceState.empty())
        seeded = decoded != null || savedSeeded
        stockApplied = preferences?.getBoolean(KEY_STOCK_LAYOUT, false) ?: false
        homeClean = preferences?.getBoolean(KEY_HOME_CLEAN, false) ?: false
    }

    val state: StateFlow<WorkspaceState> = mutableState.asStateFlow()

    /** True once the workspace has been persisted (first run seeds it with popular apps). */
    val isSeeded: Boolean get() = seeded

    /** True once the stock-style home layout (grouping like the stock launcher) was applied. */
    val isStockLayoutApplied: Boolean get() = stockApplied

    /** Replaces the pages with the stock-style layout (once) and persists the marker. */
    @Synchronized
    fun applyStockLayout(pages: List<HomePage>) {
        val current = mutableState.value.normalized()
        val next = WorkspaceState(pages, current.cols, current.rows).normalized()
        persist(next)
        markStockLayoutApplied()
    }

    /** True once the central home pane was cleared to a decluttered state. */
    val isHomeCleanApplied: Boolean get() = homeClean

    /** Clears the first (central home) pane so it stays decluttered; keeps any extra panes. */
    @Synchronized
    fun applyCleanHome() {
        val current = mutableState.value.normalized()
        val pages = current.pages.toMutableList()
        val emptyCells = List(current.cellsPerPage) { null }
        if (pages.isEmpty()) {
            pages.add(HomePage("page-0", emptyCells))
        } else {
            pages[0] = pages[0].copy(cells = emptyCells)
        }
        persist(WorkspaceState(pages, current.cols, current.rows))
        try {
            preferences?.edit()?.putBoolean(KEY_HOME_CLEAN, true)?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not persist clean home marker", error)
        }
    }

    fun markStockLayoutApplied() {
        try {
            preferences?.edit()?.putBoolean(KEY_STOCK_LAYOUT, true)?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not persist stock layout marker", error)
        }
    }

    /** Replace all pages and persist. */
    @Synchronized
    fun setPages(pages: List<HomePage>) {
        val current = mutableState.value.normalized()
        val next = WorkspaceState(pages, current.cols, current.rows).normalized()
        persist(next)
    }

    /** First-run seed: place the first [maxApps] apps on page 0. */
    @Synchronized
    fun seed(refs: List<AppRef>, maxApps: Int = 8) {
        if (seeded) return
        val current = mutableState.value.normalized()
        val cells = MutableList<HomeItem?>(current.cellsPerPage) { null }
        var placed = 0
        for (ref in refs.distinctBy { it.key }) {
            if (placed >= maxApps) break
            val index = cells.indexOfFirst { it == null }
            if (index < 0) break
            cells[index] = HomeItem.App(ref)
            placed++
        }
        val next = WorkspaceState(listOf(HomePage("page-0", cells)), current.cols, current.rows)
        persist(next)
        markSeeded()
    }

    fun markSeeded() {
        try {
            preferences?.edit()?.putBoolean(KEY_SEEDED, true)?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not persist seeded flag", error)
        }
    }

    /** Cell indices occupied by any non-null item or covered by a multi-cell widget. */
    private fun occupiedCells(cells: List<HomeItem?>, cols: Int, rows: Int): Set<Int> {
        val occupied = HashSet<Int>()
        cells.forEachIndexed { index, item ->
            if (item == null) return@forEachIndexed
            occupied.add(index)
            if (item is HomeItem.Widget) {
                val row = index / cols
                val col = index % cols
                for (dy in 0 until item.spanYClamped) {
                    for (dx in 0 until item.spanXClamped) {
                        val r = row + dy
                        val c = col + dx
                        if (r < rows && c < cols) occupied.add(r * cols + c)
                    }
                }
            }
        }
        return occupied
    }

    /** First cell index where a [spanX]×[spanY] widget fits without touching existing cells. */
    private fun findWidgetAnchor(
        cells: List<HomeItem?>,
        cols: Int,
        rows: Int,
        spanX: Int,
        spanY: Int,
    ): Int? {
        if (spanX > cols || spanY > rows) return null
        val occupied = occupiedCells(cells, cols, rows)
        for (row in 0..(rows - spanY)) {
            for (col in 0..(cols - spanX)) {
                var free = true
                loop@ for (dy in 0 until spanY) {
                    for (dx in 0 until spanX) {
                        if ((row + dy) * cols + (col + dx) in occupied) {
                            free = false
                            break@loop
                        }
                    }
                }
                if (free) return row * cols + col
            }
        }
        return null
    }

    /** First free cell on [page] considering widget-covered cells, or -1. */
    private fun firstFreeCell(page: HomePage, cols: Int, rows: Int): Int {
        val occupied = occupiedCells(page.cells, cols, rows)
        return page.cells.indices.firstOrNull { it !in occupied } ?: -1
    }

    /** Places [ref] in the first empty cell on the first page that has one, adding a page if needed. */
    @Synchronized
    fun addAppToFirstFree(ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        if (current.pages.any { page -> page.cells.any { it is HomeItem.App && it.ref == ref } }) {
            return false
        }
        val pages = current.pages.toMutableList()
        for (p in pages.indices) {
            val idx = firstFreeCell(pages[p], current.cols, current.rows)
            if (idx >= 0) {
                val cells = pages[p].cells.toMutableList()
                cells[idx] = HomeItem.App(ref)
                pages[p] = pages[p].copy(cells = cells)
                persist(WorkspaceState(pages, current.cols, current.rows))
                return true
            }
        }
        val cells = MutableList<HomeItem?>(current.cellsPerPage) { null }
        cells[0] = HomeItem.App(ref)
        pages.add(HomePage(newPageId(), cells))
        persist(WorkspaceState(pages, current.cols, current.rows))
        return true
    }

    /**
     * Adds [ref] from outside Home onto [pageId] at [cellIndex] when that cell is free, or the
     * nearest free cell on that page; otherwise falls back to any free cell / a new page.
     * Returns the zero-based page index it landed on, or -1 when it was already on Home.
     */
    @Synchronized
    fun addAppToHomeCell(ref: AppRef, pageId: String?, cellIndex: Int?): Int {
        val current = mutableState.value.normalized()
        if (current.pages.any { page -> page.cells.any { it is HomeItem.App && it.ref == ref } }) {
            return -1
        }
        val pages = current.pages.toMutableList()
        val preferred = pages.indexOfFirst { it.id == pageId }.takeIf { it >= 0 } ?: 0
        val page = pages[preferred]
        val occupied = occupiedCells(page.cells, current.cols, current.rows)
        val exact = cellIndex?.takeIf {
            it in page.cells.indices && it !in occupied && page.cells[it] == null
        }
        val anchor = exact ?: nearestFreeCell(page, current.cols, current.rows, occupied, cellIndex)
        if (anchor >= 0) {
            val cells = page.cells.toMutableList()
            cells[anchor] = HomeItem.App(ref)
            pages[preferred] = page.copy(cells = cells)
            persist(WorkspaceState(pages, current.cols, current.rows))
            return preferred
        }
        for (index in pages.indices) {
            if (index == preferred) continue
            val cell = firstFreeCell(pages[index], current.cols, current.rows)
            if (cell >= 0) {
                val cells = pages[index].cells.toMutableList()
                cells[cell] = HomeItem.App(ref)
                pages[index] = pages[index].copy(cells = cells)
                persist(WorkspaceState(pages, current.cols, current.rows))
                return index
            }
        }
        val cells = MutableList<HomeItem?>(current.cellsPerPage) { null }
        cells[0] = HomeItem.App(ref)
        pages.add(HomePage(newPageId(), cells))
        persist(WorkspaceState(pages, current.cols, current.rows))
        return pages.lastIndex
    }

    /** True when [ref] sits on any home pane (top-level or inside a folder). */
    @Synchronized
    fun isAppOnHome(ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        return current.pages.any { page ->
            page.cells.any { item ->
                (item is HomeItem.App && item.ref == ref) ||
                    (item is HomeItem.Folder && item.apps.any { it == ref })
            }
        }
    }

    /** Removes [ref] from every home pane (top-level tiles and folder contents). */
    @Synchronized
    fun removeAppFromHome(ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        var removed = false
        val pages = current.pages.map { page ->
            var changed = false
            val cells = page.cells.map { item ->
                when {
                    item is HomeItem.App && item.ref == ref -> {
                        changed = true
                        null
                    }
                    item is HomeItem.Folder && item.apps.any { it == ref } -> {
                        changed = true
                        item.copy(apps = item.apps.filter { it != ref })
                    }
                    else -> item
                }
            }
            if (changed) {
                removed = true
                page.copy(cells = cells)
            } else {
                page
            }
        }
        if (removed) persist(WorkspaceState(pages, current.cols, current.rows))
        return removed
    }

    /** Adds [ref] to [pageIndex] at the first free cell; false if already there or full. */
    @Synchronized
    fun addAppToPage(pageIndex: Int, ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        val pages = current.pages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.size - 1)
        val page = pages[idx]
        if (page.cells.any { it is HomeItem.App && it.ref == ref }) return false
        val cell = firstFreeCell(page, current.cols, current.rows)
        if (cell < 0) return false
        val cells = page.cells.toMutableList()
        cells[cell] = HomeItem.App(ref)
        pages[idx] = page.copy(cells = cells)
        persist(WorkspaceState(pages, current.cols, current.rows))
        return true
    }

    /** Removes a top-level app from [pageIndex]; returns true when it was present. */
    @Synchronized
    fun removeAppFromPage(pageIndex: Int, ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        val pages = current.pages.toMutableList()
        val idx = pageIndex.coerceIn(0, pages.size - 1)
        val page = pages[idx]
        var removed = false
        val cells = page.cells.map { item ->
            if (item is HomeItem.App && item.ref == ref) {
                removed = true
                null
            } else {
                item
            }
        }
        if (removed) {
            pages[idx] = page.copy(cells = cells)
            persist(WorkspaceState(pages, current.cols, current.rows))
        }
        return removed
    }

    /**
     * Moves [ref] out of [folderId] onto the home grid, preferring the exact [cellIndex] on
     * [pageId] so drag-out sticks to where it was dropped. Falls back to the nearest free cell
     * on that page, then to any free cell / new page if the grid is full.
     */
    @Synchronized
    fun moveFolderAppToHomeCell(
        folderId: String,
        ref: AppRef,
        pageId: String?,
        cellIndex: Int?,
    ): Boolean {
        val current = mutableState.value.normalized()
        val folder = current.pages
            .flatMap { it.cells }
            .filterIsInstance<HomeItem.Folder>()
            .firstOrNull { it.itemId == folderId } ?: return false
        if (folder.apps.none { it.key == ref.key }) return false
        val pages = current.pages.map { page ->
            page.copy(
                cells = page.cells.map { item ->
                    when {
                        item is HomeItem.Folder && item.itemId == folderId ->
                            item.copy(apps = item.apps.filterNot { it.key == ref.key })
                        item is HomeItem.App && item.ref.key == ref.key -> null
                        item is HomeItem.Folder && item.apps.any { it.key == ref.key } ->
                            item.copy(apps = item.apps.filterNot { it.key == ref.key })
                        else -> item
                    }
                },
            )
        }.toMutableList()
        val sourcePageIndex = pages.indexOfFirst { page ->
            page.cells.any { it is HomeItem.Folder && it.itemId == folderId }
        }
        val targetIndex = pages.indexOfFirst { it.id == pageId }.let { idx ->
            if (idx >= 0) idx else sourcePageIndex
        }
        var placed = false
        if (targetIndex >= 0) {
            val page = pages[targetIndex]
            val occupied = occupiedCells(page.cells, current.cols, current.rows)
            val exact = cellIndex?.takeIf {
                it in page.cells.indices && it !in occupied && page.cells[it] == null
            }
            val anchor = exact ?: nearestFreeCell(page, current.cols, current.rows, occupied, cellIndex)
            if (anchor >= 0) {
                val cells = page.cells.toMutableList()
                cells[anchor] = HomeItem.App(ref)
                pages[targetIndex] = page.copy(cells = cells)
                placed = true
            }
        }
        if (!placed) {
            for (index in pages.indices) {
                val page = pages[index]
                val cell = firstFreeCell(page, current.cols, current.rows)
                if (cell >= 0) {
                    val cells = page.cells.toMutableList()
                    cells[cell] = HomeItem.App(ref)
                    pages[index] = page.copy(cells = cells)
                    placed = true
                    break
                }
            }
        }
        if (!placed) {
            val cells = MutableList<HomeItem?>(current.cellsPerPage) { null }
            cells[0] = HomeItem.App(ref)
            pages.add(HomePage(newPageId(), cells))
            placed = true
        }
        persist(WorkspaceState(pages, current.cols, current.rows))
        return placed
    }

    private fun nearestFreeCell(
        page: HomePage,
        cols: Int,
        rows: Int,
        occupied: Set<Int>,
        targetIndex: Int?,
    ): Int {
        if (targetIndex == null) return firstFreeCell(page, cols, rows)
        val targetRow = targetIndex / cols
        val targetCol = targetIndex % cols
        return page.cells.indices
            .filter { it !in occupied && page.cells[it] == null }
            .minByOrNull { index ->
                abs(index / cols - targetRow) + abs(index % cols - targetCol)
            } ?: -1
    }

    /** Replaces the apps in the folder with [folderId], removing newly added refs from elsewhere on home. */
    @Synchronized
    fun setFolderApps(folderId: String, apps: List<AppRef>): Boolean {
        val current = mutableState.value.normalized()
        val previousFolder = current.pages
            .flatMap { it.cells }
            .filterIsInstance<HomeItem.Folder>()
            .firstOrNull { it.itemId == folderId } ?: return false
        val target = apps.distinctBy { it.key }
        val previousKeys = previousFolder.apps.map { it.key }.toSet()
        val addedKeys = target.map { it.key }.toSet() - previousKeys
        val pages = current.pages.map { page ->
            val cells = page.cells.mapNotNull { item ->
                when {
                    item is HomeItem.App && item.ref.key in addedKeys -> null
                    item is HomeItem.Folder && item.itemId != folderId &&
                        item.apps.any { it.key in addedKeys } ->
                        item.copy(apps = item.apps.filter { it.key !in addedKeys })
                    item is HomeItem.Folder && item.itemId == folderId -> item.copy(apps = target)
                    else -> item
                }
            }
            page.copy(cells = cells)
        }
        persist(WorkspaceState(pages, current.cols, current.rows))
        return true
    }

    /** Moves [ref] into the folder with [folderId], removing any existing home placement. */
    @Synchronized
    fun addAppToFolder(folderId: String, ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        val folder = current.pages
            .flatMap { it.cells }
            .filterIsInstance<HomeItem.Folder>()
            .firstOrNull { it.itemId == folderId } ?: return false
        if (folder.apps.any { it.key == ref.key }) return false
        val pages = current.pages.map { page ->
            val cells = page.cells.mapNotNull { item ->
                when {
                    item is HomeItem.App && item.ref.key == ref.key -> null
                    item is HomeItem.Folder && item.itemId != folderId &&
                        item.apps.any { it.key == ref.key } ->
                        item.copy(apps = item.apps.filter { it.key != ref.key })
                    item is HomeItem.Folder && item.itemId == folderId ->
                        item.copy(apps = item.apps + ref)
                    else -> item
                }
            }
            page.copy(cells = cells)
        }
        persist(WorkspaceState(pages, current.cols, current.rows))
        return true
    }

    /** Changes the home-pane grid size and reflows items into the new grid. */
    @Synchronized
    fun setGrid(cols: Int, rows: Int) {
        val current = mutableState.value.normalized()
        val (newCols, newRows) = normalizeGrid(cols, rows)
        if (newCols == current.cols && newRows == current.rows) return
        val newCount = newCols * newRows
        val result = ArrayList<HomePage>()
        for (oldPage in current.pages) {
            var newPage = HomePage(oldPage.id, List(newCount) { null })
            val items = oldPage.cells.filterNotNull()
            for (item in items) {
                val spanX = (item as? HomeItem.Widget)?.spanXClamped ?: 1
                val spanY = (item as? HomeItem.Widget)?.spanYClamped ?: 1
                val anchor = if (item is HomeItem.Widget) {
                    findWidgetAnchor(newPage.cells, newCols, newRows, spanX, spanY)
                } else {
                    firstFreeCell(newPage, newCols, newRows).takeIf { it >= 0 }
                }
                if (anchor == null) {
                    result.add(newPage)
                    newPage = HomePage(newPageId(), List(newCount) { null })
                    val retry = if (item is HomeItem.Widget) {
                        findWidgetAnchor(newPage.cells, newCols, newRows, spanX, spanY)
                    } else {
                        firstFreeCell(newPage, newCols, newRows).takeIf { it >= 0 }
                    } ?: continue
                    val cells = newPage.cells.toMutableList()
                    cells[retry] = item
                    newPage = newPage.copy(cells = cells)
                } else {
                    val cells = newPage.cells.toMutableList()
                    cells[anchor] = item
                    newPage = newPage.copy(cells = cells)
                }
            }
            result.add(newPage)
        }
        val pages = result.ifEmpty { listOf(HomePage("page-0", List(newCount) { null })) }
        persist(WorkspaceState(pages, newCols, newRows))
    }

    private fun newPageId(): String = "page-${UUID.randomUUID().toString().take(8)}"

    /** Adds a widget to [pageIndex] if a [spanX]×[spanY] slot is free. */
    @Synchronized
    fun addWidget(pageIndex: Int, appWidgetId: Int, spanX: Int = 2, spanY: Int = 2): Boolean =
        placeWidget(pageIndex, appWidgetId, spanX, spanY) >= 0

    /**
     * Adds a widget at its preferred [pageIndex] when a [spanX]×[spanY] slot is free there,
     * otherwise on the next page with room, otherwise on a new last page. Returns the zero-based
     * page index it landed on, or -1 when it could not be placed (e.g. spans exceed the grid).
     */
    @Synchronized
    fun placeWidget(
        pageIndex: Int,
        appWidgetId: Int,
        spanX: Int = 2,
        spanY: Int = 2,
    ): Int {
        val current = mutableState.value.normalized()
        if (spanX !in 1..current.cols || spanY !in 1..current.rows) return -1
        val pages = current.pages.toMutableList()
        val preferred = pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val order = buildList {
            add(preferred)
            for (i in pages.indices) if (i != preferred) add(i)
        }
        for (idx in order) {
            val page = pages[idx]
            val anchor = findWidgetAnchor(page.cells, current.cols, current.rows, spanX, spanY)
                ?: continue
            val cells = page.cells.toMutableList()
            cells[anchor] = HomeItem.Widget(
                itemId = "widget:$appWidgetId",
                appWidgetId = appWidgetId,
                spanX = spanX,
                spanY = spanY,
            )
            pages[idx] = page.copy(cells = cells)
            persist(WorkspaceState(pages, current.cols, current.rows))
            return idx
        }
        val cells = MutableList<HomeItem?>(current.cellsPerPage) { null }
        cells[0] = HomeItem.Widget(
            itemId = "widget:$appWidgetId",
            appWidgetId = appWidgetId,
            spanX = spanX,
            spanY = spanY,
        )
        pages.add(HomePage(newPageId(), cells))
        persist(WorkspaceState(pages, current.cols, current.rows))
        return pages.lastIndex
    }

    /** Removes a widget from every page; returns true when it was present. */
    @Synchronized
    fun removeWidget(appWidgetId: Int): Boolean {
        val current = mutableState.value.normalized()
        var removed = false
        val pages = current.pages.map { page ->
            if (page.cells.none { it is HomeItem.Widget && it.appWidgetId == appWidgetId }) page
            else {
                removed = true
                page.copy(cells = page.cells.map { item ->
                    if (item is HomeItem.Widget && item.appWidgetId == appWidgetId) null else item
                })
            }
        }
        if (removed) persist(WorkspaceState(pages, current.cols, current.rows))
        return removed
    }

    private fun persist(next: WorkspaceState) {
        val normalized = next.normalized()
        mutableState.value = normalized
        try {
            preferences?.edit()?.putString(KEY_WORKSPACE, WorkspaceCodec.encode(normalized))?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save workspace", error)
        }
    }

    companion object {
        private const val TAG = "WorkspaceRepository"
        private const val KEY_WORKSPACE = "workspace_pages_v1"
        private const val KEY_SEEDED = "workspace_seeded_v1"
        private const val KEY_STOCK_LAYOUT = "workspace_stock_layout_v1"
        private const val KEY_HOME_CLEAN = "workspace_home_clean_v1"

        @Volatile
        private var instance: WorkspaceRepository? = null

        fun get(context: Context): WorkspaceRepository = instance ?: synchronized(this) {
            instance ?: WorkspaceRepository(context.applicationContext).also { instance = it }
        }
    }
}
