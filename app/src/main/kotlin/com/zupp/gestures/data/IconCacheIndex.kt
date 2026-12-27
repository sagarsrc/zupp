package com.zupp.gestures.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * One entry of the persistent app-icon disk cache index.
 *
 * [stamp] is the package's `PackageInfo.lastUpdateTime` at the moment the cached bitmap was
 * rendered; [densityDpi] / [iconPx] describe the bitmap's intended display target so a density
 * or icon-size change cleanly invalidates old files. [fileName] is derived from [appKey].
 */
data class IconCacheEntry(
    val appKey: String,
    val stamp: Long,
    val densityDpi: Int,
    val iconPx: Int = IconCacheIndex.DEFAULT_ICON_PX,
    val label: String,
    val hasMono: Boolean,
    val monoChecked: Boolean = hasMono,
    val fileName: String = IconCacheIndex.fileNameFor(appKey),
)

/**
 * Pure Kotlin/JVM helpers for the L1/L2 app-icon cache: a corrupt-tolerant line codec for the
 * on-disk index, freshness filtering, deterministic file naming, Home-first ordering and
 * reference-preserving list merges.
 *
 * Deliberately free of Android framework imports so plain JUnit4 tests run without Robolectric.
 */
object IconCacheIndex {
    const val DEFAULT_ICON_PX = 144
    const val INDEX_FILE = "index.txt"
    const val INDEX_HEADER = "#zupp-icon-cache-v2"
    private const val FIELD_COUNT = 7

    /**
     * Line format (TAB separated, URL-encoded strings so tabs/newlines survive):
     * `appKeyEnc \t stamp \t densityDpi \t iconPx \t hasMono(0/1) \t monoChecked(0/1) \t labelEnc`
     *
     * Entries are sorted by [IconCacheEntry.appKey] so the output is deterministic.
     */
    fun encode(entries: Collection<IconCacheEntry>): String {
        val lines = entries
            .distinctBy { it.appKey }
            .sortedBy { it.appKey }
            .map { entry ->
                listOf(
                    URLEncoder.encode(entry.appKey, StandardCharsets.UTF_8.name()),
                    entry.stamp.toString(),
                    entry.densityDpi.toString(),
                    entry.iconPx.toString(),
                    if (entry.hasMono) "1" else "0",
                    if (entry.monoChecked) "1" else "0",
                    URLEncoder.encode(entry.label, StandardCharsets.UTF_8.name()),
                ).joinToString("\t")
            }
        return buildString {
            append(INDEX_HEADER).append('\n')
            for (line in lines) append(line).append('\n')
        }
    }

    /** Decodes an index file; blank, malformed or partial lines are skipped, never throwing. */
    fun decode(text: String?): List<IconCacheEntry> {
        if (text.isNullOrBlank()) return emptyList()
        val byKey = LinkedHashMap<String, IconCacheEntry>()
        for (rawLine in text.split('\n')) {
            val line = rawLine.trimEnd('\r')
            if (line.isEmpty() || line.startsWith("#")) continue
            runCatching {
                val fields = line.split('\t')
                if (fields.size < FIELD_COUNT) return@runCatching
                val appKey = URLDecoder.decode(fields[0], StandardCharsets.UTF_8.name())
                if (appKey.isBlank()) return@runCatching
                val stamp = fields[1].toLongOrNull() ?: return@runCatching
                val densityDpi = fields[2].toIntOrNull() ?: return@runCatching
                val iconPx = fields[3].toIntOrNull() ?: DEFAULT_ICON_PX
                val hasMono = fields[4] == "1"
                val monoChecked = fields[5] == "1"
                val label = URLDecoder.decode(fields[6], StandardCharsets.UTF_8.name())
                byKey[appKey] = IconCacheEntry(
                    appKey = appKey,
                    stamp = stamp,
                    densityDpi = densityDpi,
                    iconPx = iconPx,
                    label = label,
                    hasMono = hasMono,
                    monoChecked = monoChecked,
                )
            }
        }
        return byKey.values.toList()
    }

    /**
     * Keeps only entries that still match the installed package's `lastUpdateTime`, the current
     * display density and (when given) the current icon pixel size. Never serves stale icons.
     */
    fun filterFresh(
        entries: Collection<IconCacheEntry>,
        lastUpdateTimeByPackage: Map<String, Long>,
        currentDensity: Int,
        currentIconPx: Int? = null,
    ): List<IconCacheEntry> = entries.filter { entry ->
        val packageName = entry.appKey.substringBefore('/')
        val installedStamp = lastUpdateTimeByPackage[packageName] ?: return@filter false
        entry.stamp == installedStamp &&
            entry.densityDpi == currentDensity &&
            (currentIconPx == null || entry.iconPx == currentIconPx)
    }

    /** Stable, filesystem-safe cache file base name derived from the app key (SHA-256 hex). */
    fun fileNameFor(appKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(appKey.toByteArray(StandardCharsets.UTF_8))
        val hex = buildString(bytes.size * 2) {
            for (byte in bytes) {
                val value = byte.toInt() and 0xFF
                append(HEX[value ushr 4])
                append(HEX[value and 0x0F])
            }
        }
        return hex.substring(0, 32)
    }

    fun iconFileNameFor(appKey: String): String = "${fileNameFor(appKey)}_icon.webp"

    fun monoFileNameFor(appKey: String): String = "${fileNameFor(appKey)}_mono.webp"

    /**
     * Reorders app keys so those whose package is in [priorityPackages] come first (keeping each
     * group's relative order). Used to resolve Home + dock icons before the full app list.
     */
    fun prioritizePackageNames(
        keys: List<String>,
        priorityPackages: Set<String>,
    ): List<String> {
        if (priorityPackages.isEmpty()) return keys
        val priority = ArrayList<String>(keys.size)
        val rest = ArrayList<String>(keys.size)
        for (key in keys) {
            if (key.substringBefore('/') in priorityPackages) priority.add(key) else rest.add(key)
        }
        priority.addAll(rest)
        return priority
    }

    /**
     * Returns [fresh] with entries replaced by the identical [existing] [AppInfo] instance when
     * key, label, icon and monochrome layers are unchanged. The output follows [fresh]'s order and
     * is deduplicated by [AppInfo.key].
     */
    fun mergePreserving(existing: List<AppInfo>, fresh: List<AppInfo>): List<AppInfo> {
        if (fresh.isEmpty()) return emptyList()
        val existingByKey = if (existing.isEmpty()) emptyMap() else existing.associateBy { it.key }
        val result = LinkedHashMap<String, AppInfo>(fresh.size)
        for (item in fresh) {
            val previous = existingByKey[item.key]
            result[item.key] = if (previous != null && sameVisibleContent(previous, item)) previous else item
        }
        return result.values.toList()
    }

    /**
     * Reference-preserving merge for partial updates (priority batch / single package): keeps
     * existing entries that are not in [partial], replaces matching keys in place and appends new
     * apps, maintaining the canonical case-insensitive label order.
     */
    fun mergePartial(existing: List<AppInfo>, partial: List<AppInfo>): List<AppInfo> {
        if (partial.isEmpty()) return existing
        val partialByKey = partial.associateBy { it.key }
        val result = LinkedHashMap<String, AppInfo>(existing.size + partial.size)
        for (item in existing) {
            val update = partialByKey[item.key]
            result[item.key] = when {
                update == null -> item
                sameVisibleContent(item, update) -> item
                else -> update
            }
        }
        for (item in partial) {
            if (item.key !in result) result[item.key] = item
        }
        return result.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    private fun sameVisibleContent(a: AppInfo, b: AppInfo): Boolean =
        a.key == b.key && a.label == b.label && a.icon === b.icon && a.iconMonochrome === b.iconMonochrome

    private const val HEX = "0123456789abcdef"
}
