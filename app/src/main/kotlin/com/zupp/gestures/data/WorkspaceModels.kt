package com.zupp.gestures.data

import org.json.JSONArray
import org.json.JSONObject

const val WORKSPACE_COLS = 4
const val WORKSPACE_ROWS = 5
const val WORKSPACE_CELLS = WORKSPACE_COLS * WORKSPACE_ROWS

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
}

/** One home page; [cells] always has exactly [WORKSPACE_CELLS] entries. */
data class HomePage(
    val id: String,
    val cells: List<HomeItem?>,
) {
    fun normalized(): HomePage =
        if (cells.size == WORKSPACE_CELLS) this
        else HomePage(id, List(WORKSPACE_CELLS) { cells.getOrNull(it) })
}

data class WorkspaceState(val pages: List<HomePage>) {
    fun normalized(): WorkspaceState {
        val safe = pages.ifEmpty { listOf(HomePage("page-0", List(WORKSPACE_CELLS) { null })) }
        val seen = HashSet<String>()
        val unique = safe.mapIndexed { index, page ->
            val id = page.id.ifBlank { "page-$index" }.let { base ->
                var candidate = base
                var n = 1
                while (!seen.add(candidate)) { candidate = "$base-${n++}" }
                candidate
            }
            page.normalized().copy(id = id)
        }
        return WorkspaceState(unique)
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
        for (page in state.normalized().pages) {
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
            val pages = ArrayList<HomePage>()
            for (i in 0 until pagesJson.length()) {
                val p = pagesJson.optJSONObject(i) ?: continue
                val cellsJson = p.optJSONArray("cells") ?: JSONArray()
                val cells = ArrayList<HomeItem?>()
                for (c in 0 until WORKSPACE_CELLS) {
                    cells.add(cellFromJson(cellsJson.optJSONObject(c)))
                }
                pages.add(HomePage(p.optString("id", "page-$i"), cells))
            }
            WorkspaceState(pages).normalized()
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
            else -> null
        }
    }
}
