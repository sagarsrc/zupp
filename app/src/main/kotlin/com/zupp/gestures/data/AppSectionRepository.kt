package com.zupp.gestures.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * User overrides for the App Library sections: which section an app belongs to
 * (packageName -> section name) and any user-created sections.
 */
class AppSectionRepository private constructor(context: Context) {
    private val preferences: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences("zupp_prefs", Context.MODE_PRIVATE)
    } catch (error: RuntimeException) {
        Log.w(TAG, "Section storage unavailable", error)
        null
    }

    private val mutableOverrides = MutableStateFlow(readOverrides())
    private val mutableCustomSections = MutableStateFlow(readCustomSections())
    private val mutableSectionOrder = MutableStateFlow(readSectionOrder())
    private val mutableGroupOrder = MutableStateFlow(readGroupOrder())
    private val mutableHiddenSections = MutableStateFlow(readHiddenSections())

    val overrides: StateFlow<Map<String, String>> = mutableOverrides.asStateFlow()
    val customSections: StateFlow<List<String>> = mutableCustomSections.asStateFlow()

    /** Explicit folder order on the Groups pane (section names). */
    val groupOrder: StateFlow<List<String>> = mutableGroupOrder.asStateFlow()

    /** Built-in folders hidden by the user (not rendered on the Groups pane). */
    val hiddenSections: StateFlow<Set<String>> = mutableHiddenSections.asStateFlow()

    /** Manual app order per section: section name -> ordered package names. */
    val sectionOrder: StateFlow<Map<String, List<String>>> = mutableSectionOrder.asStateFlow()

    private fun readOverrides(): Map<String, String> {
        val raw = preferences?.getString(KEY_OVERRIDES, null) ?: return emptyMap()
        return try {
            raw.lineSequence()
                .mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx <= 0) null else line.substring(0, idx) to line.substring(idx + 1)
                }
                .filter { it.first.isNotBlank() && it.second.isNotBlank() }
                .toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun readSectionOrder(): Map<String, List<String>> {
        val raw = preferences?.getString(KEY_ORDER, null) ?: return emptyMap()
        return try {
            raw.lineSequence().mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null
                else {
                    val section = line.substring(0, idx)
                    val pkgs = line.substring(idx + 1).split('|').filter { it.isNotBlank() }
                    if (pkgs.isEmpty()) null else section to pkgs
                }
            }.toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun readGroupOrder(): List<String> {
        val raw = preferences?.getString(KEY_GROUP_ORDER, null) ?: return emptyList()
        return raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
    }

    private fun readHiddenSections(): Set<String> {
        val raw = preferences?.getString(KEY_HIDDEN, null) ?: return emptySet()
        return raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    @Synchronized
    fun setGroupOrder(names: List<String>) {
        val clean = names.filter { it.isNotBlank() }.distinct()
        mutableGroupOrder.value = clean
        try {
            preferences?.edit()?.putString(KEY_GROUP_ORDER, clean.joinToString("\n"))?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save group order", error)
        }
    }

    @Synchronized
    fun hideSection(name: String) {
        if (name.isBlank() || name == "Other") return
        val next = mutableHiddenSections.value + name
        mutableHiddenSections.value = next
        try {
            preferences?.edit()?.putString(KEY_HIDDEN, next.joinToString("\n"))?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save hidden sections", error)
        }
    }

    @Synchronized
    fun unhideSection(name: String) {
        val next = mutableHiddenSections.value - name
        mutableHiddenSections.value = next
        try {
            preferences?.edit()?.putString(KEY_HIDDEN, next.joinToString("\n"))?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save hidden sections", error)
        }
    }

    /** Resets folders to automatic: clears overrides, custom folders, orders and hidden state. */
    @Synchronized
    fun resetGroups() {
        mutableOverrides.value = emptyMap()
        mutableCustomSections.value = emptyList()
        mutableSectionOrder.value = emptyMap()
        mutableGroupOrder.value = emptyList()
        mutableHiddenSections.value = emptySet()
        try {
            preferences?.edit()
                ?.putString(KEY_OVERRIDES, "")
                ?.putString(KEY_CUSTOM, "")
                ?.putString(KEY_ORDER, "")
                ?.putString(KEY_GROUP_ORDER, "")
                ?.putString(KEY_HIDDEN, "")
                ?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not reset sections", error)
        }
    }

    @Synchronized
    fun setSectionOrder(section: String, packages: List<String>) {
        if (section.isBlank()) return
        val next = mutableSectionOrder.value.toMutableMap()
        if (packages.isEmpty()) next.remove(section) else next[section] = packages
        mutableSectionOrder.value = next
        try {
            preferences?.edit()?.putString(
                KEY_ORDER,
                next.entries.joinToString("\n") { "${it.key}=${it.value.joinToString("|")}" },
            )?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save section order", error)
        }
    }

    private fun readCustomSections(): List<String> {
        val raw = preferences?.getString(KEY_CUSTOM, null) ?: return emptyList()
        return raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
    }

    @Synchronized
    fun setSection(packageName: String, section: String?) {
        if (packageName.isBlank()) return
        val next = mutableOverrides.value.toMutableMap()
        if (section.isNullOrBlank()) next.remove(packageName) else next[packageName] = section
        mutableOverrides.value = next
        try {
            val encoded = next.entries.joinToString("\n") { "${it.key}=${it.value}" }
            preferences?.edit()?.putString(KEY_OVERRIDES, encoded)?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save section overrides", error)
        }
    }

    @Synchronized
    fun addCustomSection(name: String) {
        val clean = name.trim().take(24)
        if (clean.isEmpty()) return
        if (mutableCustomSections.value.any { it.equals(clean, ignoreCase = true) }) return
        val next = mutableCustomSections.value + clean
        mutableCustomSections.value = next
        persistCustom(next)
    }

    @Synchronized
    fun removeCustomSection(name: String) {
        val nextSections = mutableCustomSections.value.filterNot { it == name }
        val nextOverrides = mutableOverrides.value.filterValues { it != name }
        mutableCustomSections.value = nextSections
        mutableOverrides.value = nextOverrides
        mutableSectionOrder.value = mutableSectionOrder.value - name
        mutableGroupOrder.value = mutableGroupOrder.value - name
        mutableHiddenSections.value = mutableHiddenSections.value - name
        try {
            preferences?.edit()
                ?.putString(KEY_CUSTOM, nextSections.joinToString("\n"))
                ?.putString(
                    KEY_OVERRIDES,
                    nextOverrides.entries.joinToString("\n") { "${it.key}=${it.value}" },
                )
                ?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save sections", error)
        }
    }

    private fun persistCustom(next: List<String>) {
        try {
            preferences?.edit()?.putString(KEY_CUSTOM, next.joinToString("\n"))?.apply()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save custom sections", error)
        }
    }

    companion object {
        private const val TAG = "AppSectionRepository"
        private const val KEY_OVERRIDES = "app_section_overrides_v1"
        private const val KEY_CUSTOM = "app_custom_sections_v1"
        private const val KEY_ORDER = "app_section_order_v1"
        private const val KEY_GROUP_ORDER = "app_group_order_v1"
        private const val KEY_HIDDEN = "app_group_hidden_v1"

        @Volatile
        private var instance: AppSectionRepository? = null

        fun get(context: Context): AppSectionRepository = instance ?: synchronized(this) {
            instance ?: AppSectionRepository(context.applicationContext).also { instance = it }
        }
    }
}
