package com.zupp.gestures.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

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
        val next = WorkspaceState(pages).normalized()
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
        val emptyCells = List(WORKSPACE_CELLS) { null }
        if (pages.isEmpty()) {
            pages.add(HomePage("page-0", emptyCells))
        } else {
            pages[0] = pages[0].copy(cells = emptyCells)
        }
        persist(WorkspaceState(pages))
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
        val next = WorkspaceState(pages).normalized()
        persist(next)
    }

    /** First-run seed: place the first [maxApps] apps on page 0. */
    @Synchronized
    fun seed(refs: List<AppRef>, maxApps: Int = 8) {
        if (seeded) return
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        var placed = 0
        for (ref in refs.distinctBy { it.key }) {
            if (placed >= maxApps) break
            val index = cells.indexOfFirst { it == null }
            if (index < 0) break
            cells[index] = HomeItem.App(ref)
            placed++
        }
        val next = WorkspaceState(listOf(HomePage("page-0", cells)))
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

    /** Places [ref] in the first empty cell on the first page that has one, adding a page if needed. */
    @Synchronized
    fun addAppToFirstFree(ref: AppRef): Boolean {
        val current = mutableState.value.normalized()
        if (current.pages.any { page -> page.cells.any { it is HomeItem.App && it.ref == ref } }) {
            return false
        }
        val pages = current.pages.toMutableList()
        for (p in pages.indices) {
            val idx = pages[p].cells.indexOfFirst { it == null }
            if (idx >= 0) {
                val cells = pages[p].cells.toMutableList()
                cells[idx] = HomeItem.App(ref)
                pages[p] = pages[p].copy(cells = cells)
                persist(WorkspaceState(pages))
                return true
            }
        }
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.App(ref)
        pages.add(HomePage(newPageId(), cells))
        persist(WorkspaceState(pages))
        return true
    }

    private fun newPageId(): String = "page-${UUID.randomUUID().toString().take(8)}"

    private fun persist(next: WorkspaceState) {
        mutableState.value = next
        try {
            preferences?.edit()?.putString(KEY_WORKSPACE, WorkspaceCodec.encode(next))?.apply()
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
