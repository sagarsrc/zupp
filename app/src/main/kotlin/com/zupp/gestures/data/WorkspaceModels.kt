package com.zupp.gestures.data

import org.json.JSONArray
import org.json.JSONObject

const val WORKSPACE_COLS = 4
const val WORKSPACE_ROWS = 5
const val WORKSPACE_CELLS = WORKSPACE_COLS * WORKSPACE_ROWS
const val MAX_WORKSPACE_COLS = 5
const val MAX_WORKSPACE_ROWS = 6

/** Clamp a requested grid size to supported bounds. */
fun normalizeGrid(cols: Int, rows: Int): Pair<Int, Int> =
    cols.coerceIn(3, MAX_WORKSPACE_COLS) to rows.coerceIn(4, MAX_WORKSPACE_ROWS)

/** A reference to a launchable activity. */
data class AppRef(
    val packageName: String,
    val className: String? = null,
) {
    val key: String get() = "$packageName/${className.orEmpty()}"
}

/** Something that occupies one cell of a home page. */
sealed interface HomeItem {
    val itemId: String

    data class App(val ref: AppRef) : HomeItem {
        override val itemId: String get() = "app:${ref.key}"
    }

    data class Folder(
        override val itemId: String,
        val name: String,
        val apps: List<AppRef>,
    ) : HomeItem

    /** A home-screen widget bound through [android.appwidget.AppWidgetHost]; spans cells. */
    data class Widget(
        override val itemId: String,
        val appWidgetId: Int,
        val spanX: Int = 2,
        val spanY: Int = 2,
    ) : HomeItem {
        val spanXClamped: Int get() = spanX.coerceIn(1, MAX_WORKSPACE_COLS)
        val spanYClamped: Int get() = spanY.coerceIn(1, MAX_WORKSPACE_ROWS)
    }
}

/** One home page; [cells] always has exactly [WORKSPACE_CELLS] entries. */
data class HomePage(
    val id: String,
    val cells: List<HomeItem?>,
) {
    fun normalized(cellsCount: Int = WORKSPACE_CELLS): HomePage =
        if (cells.size == cellsCount) this
        else HomePage(id, List(cellsCount) { cells.getOrNull(it) })

    /**
     * Maps every cell covered by a [HomeItem.Widget] (including its anchor cell) to the
     * widget's anchor cell index. Empty when the page has no widgets. Pass [ignoreItemId] to
     * leave one widget out (used while resizing or moving it).
     */
    fun widgetOccupiedCells(
        cols: Int = WORKSPACE_COLS,
        rows: Int = WORKSPACE_ROWS,
        ignoreItemId: String? = null,
    ): Map<Int, Int> {
        val occupied = HashMap<Int, Int>()
        if (cols <= 0 || rows <= 0) return occupied
        cells.forEachIndexed { index, item ->
            if (item is HomeItem.Widget && item.itemId != ignoreItemId) {
                val row = index / cols
                val col = index % cols
                for (dy in 0 until item.spanYClamped) {
                    for (dx in 0 until item.spanXClamped) {
                        val r = row + dy
                        val c = col + dx
                        if (r < rows && c < cols) {
                            occupied[r * cols + c] = index
                        }
                    }
                }
            }
        }
        return occupied
    }

    /** True when a [spanX]×[spanY] widget can sit at [anchorIndex] without touching other items. */
    fun areaFreeForWidget(
        anchorIndex: Int,
        spanX: Int,
        spanY: Int,
        cols: Int = WORKSPACE_COLS,
        rows: Int = WORKSPACE_ROWS,
        ignoreItemId: String? = null,
    ): Boolean {
        if (cols <= 0 || rows <= 0 || spanX <= 0 || spanY <= 0) return false
        if (anchorIndex !in cells.indices) return false
        val col = anchorIndex % cols
        val row = anchorIndex / cols
        if (col + spanX > cols || row + spanY > rows) return false
        val occupied = widgetOccupiedCells(cols, rows, ignoreItemId)
        for (dy in 0 until spanY) {
            for (dx in 0 until spanX) {
                val index = (row + dy) * cols + (col + dx)
                if (index !in cells.indices) return false
                if (occupied.containsKey(index)) return false
                val item = cells[index]
                if (item != null && item.itemId != ignoreItemId) return false
                if (item is HomeItem.Widget && item.itemId != ignoreItemId) {
                    // Anchor cell of another widget.
                    return false
                }
            }
        }
        return true
    }

    /**
     * Returns this page with the widget [itemId] moved/resized to [anchorIndex] with
     * [spanX]×[spanY], or null when the widget or the target area is unavailable.
     */
    fun resizeWidget(
        itemId: String,
        anchorIndex: Int,
        spanX: Int,
        spanY: Int,
        cols: Int = WORKSPACE_COLS,
        rows: Int = WORKSPACE_ROWS,
    ): HomePage? {
        val sourceIndex = cells.indexOfFirst { it is HomeItem.Widget && it.itemId == itemId }
        if (sourceIndex < 0) return null
        val widget = cells[sourceIndex] as HomeItem.Widget
        val safeSpanX = spanX.coerceIn(1, cols)
        val safeSpanY = spanY.coerceIn(1, rows)
        if (!areaFreeForWidget(anchorIndex, safeSpanX, safeSpanY, cols, rows, ignoreItemId = itemId)) {
            return null
        }
        if (sourceIndex == anchorIndex && widget.spanXClamped == safeSpanX && widget.spanYClamped == safeSpanY) {
            return this
        }
        val next = cells.toMutableList()
        next[sourceIndex] = null
        next[anchorIndex] = widget.copy(spanX = safeSpanX, spanY = safeSpanY)
        return copy(cells = next)
    }
}

data class WorkspaceState(
    val pages: List<HomePage>,
    val cols: Int = WORKSPACE_COLS,
    val rows: Int = WORKSPACE_ROWS,
) {
    val cellsPerPage: Int get() = cols * rows

    fun normalized(): WorkspaceState {
        val (safeCols, safeRows) = normalizeGrid(cols, rows)
        val count = safeCols * safeRows
        val safe = pages.ifEmpty { listOf(HomePage("page-0", List(count) { null })) }
        val seen = HashSet<String>()
        val unique = safe.mapIndexed { index, page ->
            val id = page.id.ifBlank { "page-$index" }.let { base ->
                var candidate = base
                var n = 1
                while (!seen.add(candidate)) { candidate = "$base-${n++}" }
                candidate
            }
            val normalizedPage = page.normalized(count)
            normalizedPage.copy(
                id = id,
                cells = normalizedPage.cells.mapIndexed { index, cell ->
                    when {
                        cell is HomeItem.Folder -> {
                            val apps = cell.apps.distinctBy { it.key }
                            when (apps.size) {
                                0 -> null
                                1 -> HomeItem.App(apps.first())
                                else -> cell.copy(apps = apps)
                            }
                        }
                        cell is HomeItem.Widget -> {
                            val col = index % safeCols
                            val row = index / safeCols
                            cell.copy(
                                spanX = cell.spanXClamped.coerceAtMost(safeCols - col),
                                spanY = cell.spanYClamped.coerceAtMost(safeRows - row),
                            )
                        }
                        else -> cell
                    }
                },
            )
        }
        return WorkspaceState(unique, safeCols, safeRows)
    }

    companion object {
        fun empty(): WorkspaceState =
            WorkspaceState(listOf(HomePage("page-0", List(WORKSPACE_CELLS) { null })))
    }
}

/** JSON codec for the workspace (SharedPreferences string). */
object WorkspaceCodec {
    fun encode(state: WorkspaceState): String {
        val root = JSONObject()
        val pages = JSONArray()
        val normalized = state.normalized()
        root.put("cols", normalized.cols)
        root.put("rows", normalized.rows)
        for (page in normalized.pages) {
            val p = JSONObject()
            p.put("id", page.id)
            val cells = JSONArray()
            for (cell in page.cells) cells.put(cellToJson(cell))
            p.put("cells", cells)
            pages.put(p)
        }
        root.put("pages", pages)
        return root.toString()
    }

    fun decode(raw: String?): WorkspaceState? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val pagesJson = root.optJSONArray("pages") ?: return null
            val (cols, rows) = normalizeGrid(
                root.optInt("cols", WORKSPACE_COLS),
                root.optInt("rows", WORKSPACE_ROWS),
            )
            val count = cols * rows
            val pages = ArrayList<HomePage>()
            for (i in 0 until pagesJson.length()) {
                val p = pagesJson.optJSONObject(i) ?: continue
                val cellsJson = p.optJSONArray("cells") ?: JSONArray()
                val cells = ArrayList<HomeItem?>()
                for (c in 0 until count) {
                    cells.add(cellFromJson(cellsJson.optJSONObject(c)))
                }
                pages.add(HomePage(p.optString("id", "page-$i"), cells))
            }
            WorkspaceState(pages, cols, rows).normalized()
        } catch (_: Exception) {
            null
        }
    }

    private fun cellToJson(item: HomeItem?): Any = when (item) {
        null -> JSONObject.NULL
        is HomeItem.App -> JSONObject().apply {
            put("t", "app")
            put("pkg", item.ref.packageName)
            put("cls", item.ref.className ?: "")
        }
        is HomeItem.Folder -> JSONObject().apply {
            put("t", "folder")
            put("id", item.itemId)
            put("name", item.name)
            val apps = JSONArray()
            for (app in item.apps) {
                apps.put(JSONObject().apply {
                    put("pkg", app.packageName)
                    put("cls", app.className ?: "")
                })
            }
            put("apps", apps)
        }
        is HomeItem.Widget -> JSONObject().apply {
            put("t", "widget")
            put("id", item.itemId)
            put("widgetId", item.appWidgetId)
            put("spanX", item.spanXClamped)
            put("spanY", item.spanYClamped)
        }
    }

    private fun cellFromJson(obj: JSONObject?): HomeItem? {
        if (obj == null) return null
        return when (obj.optString("t")) {
            "app" -> {
                val pkg = obj.optString("pkg")
                if (pkg.isBlank()) null
                else HomeItem.App(AppRef(pkg, obj.optString("cls").ifBlank { null }))
            }
            "folder" -> {
                val id = obj.optString("id").ifBlank { "folder-${obj.hashCode()}" }
                val apps = ArrayList<AppRef>()
                val arr = obj.optJSONArray("apps") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pkg = o.optString("pkg")
                    if (pkg.isNotBlank()) apps.add(AppRef(pkg, o.optString("cls").ifBlank { null }))
                }
                HomeItem.Folder(id, obj.optString("name").ifBlank { "Folder" }, apps)
            }
            "widget" -> {
                val widgetId = obj.optInt("widgetId", -1)
                if (widgetId < 0) null
                else HomeItem.Widget(
                    itemId = obj.optString("id").ifBlank { "widget:$widgetId" },
                    appWidgetId = widgetId,
                    spanX = obj.optInt("spanX", 2),
                    spanY = obj.optInt("spanY", 2),
                )
            }
            else -> null
        }
    }
}
