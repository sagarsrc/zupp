package com.zupp.gestures.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Loads launchable apps with a shared L1 in-memory icon cache and an L2 on-disk bitmap cache.
 *
 * Freshness: every cached icon carries the package's `PackageInfo.lastUpdateTime` stamp plus the
 * display density and decoded pixel size. Any update, density change or icon-size change is a
 * cache miss, so stale icons are never shown. Unchanged apps return the exact same [AppInfo] /
 * [ImageBitmap] instances on reloads, so Compose skips recomposition and the GPU keeps its
 * textures.
 *
 * [loadApps] resolves Home/dock packages first and invokes `onPriorityBatch` with everything
 * resolved so far before decoding the remaining apps; disk cache writes happen asynchronously
 * after the full pass and never block icon publication.
 */
class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    @JvmOverloads
    fun loadApps(
        priorityPackages: Set<String> = emptySet(),
        includeMonochrome: Boolean = false,
        onPriorityBatch: (List<AppInfo>) -> Unit = {},
    ): List<AppInfo> {
        val density = densityDpi()
        val px = iconPixelSize(density)
        val raws = loadRawActivities()
        if (raws.isEmpty()) return emptyList()
        val stamps = lastUpdateTimeByPackage(raws.map { it.packageName }.toSet())
        val rawByKey = raws.associateBy { it.key }
        val ordered = IconCacheIndex.prioritizePackageNames(raws.map { it.key }, priorityPackages)
            .mapNotNull { rawByKey[it] }

        val resolved = LinkedHashMap<String, AppInfo>(ordered.size)
        val monoPending = ArrayList<Pair<RawActivity, CachedIcon>>()
        val toDecode = ArrayList<RawActivity>()
        for (raw in ordered) {
            val stamp = stamps[raw.packageName] ?: 0L
            val cached = l1Get(raw.key, stamp, density, px)
            when {
                cached == null -> toDecode.add(raw)
                !includeMonochrome || cached.monoChecked -> resolved[raw.key] = cached.appInfo
                else -> monoPending.add(raw to cached)
            }
        }

        if (toDecode.isNotEmpty()) {
            val diskIndex = readDiskIndexFresh(stamps, density, px)
            val stillMissing = ArrayList<RawActivity>()
            for (raw in toDecode) {
                val entry = diskIndex[raw.key]
                val app = if (entry != null) decodeFromDisk(raw, entry, includeMonochrome) else null
                if (app != null) resolved[raw.key] = app else stillMissing.add(raw)
            }
            toDecode.clear()
            toDecode.addAll(stillMissing)
        }

        val dirtyIcons = HashSet<String>()
        val dirtyMono = HashSet<String>()

        if (monoPending.isNotEmpty()) {
            val updates = runParallel(monoPending) { (raw, cached) ->
                raw.key to computeMonoOnly(raw, cached, density, px)
            }
            for (update in updates) {
                if (update == null) continue
                val app = update.second ?: continue
                resolved[update.first] = app
                if (app.iconMonochrome != null) dirtyMono.add(update.first)
            }
        }

        val priorityRaw = toDecode.filter { it.packageName in priorityPackages }
        val restRaw = toDecode.filterNot { it.packageName in priorityPackages }

        fun decodeGroup(group: List<RawActivity>) {
            if (group.isEmpty()) return
            val outcomes = runParallel(group) { raw ->
                val stamp = stamps[raw.packageName] ?: 0L
                raw.key to decodeRaw(raw, stamp, density, px, includeMonochrome)
            }
            for (outcome in outcomes) {
                if (outcome == null) continue
                val app = outcome.second.app ?: continue
                resolved[outcome.first] = app
                if (outcome.second.iconDecoded) dirtyIcons.add(outcome.first)
                if (outcome.second.monoComputed) dirtyMono.add(outcome.first)
            }
        }

        // Phase 1: Home workspace + dock apps first.
        decodeGroup(priorityRaw)
        val shouldEmitBatch = resolved.isNotEmpty() && (
            priorityRaw.isNotEmpty() || restRaw.isNotEmpty() ||
                priorityPackages.isNotEmpty() || monoPending.isNotEmpty()
            )
        if (shouldEmitBatch) {
            val batch = resolved.values.sortedWith(LABEL_ORDER)
            runCatching { onPriorityBatch(batch) }
        }

        // Phase 2: remaining apps.
        decodeGroup(restRaw)

        val finalList = ordered.mapNotNull { resolved[it.key] }.sortedWith(LABEL_ORDER)

        // Persist index + newly decoded bitmaps asynchronously (never blocks publication).
        val entries = ArrayList<IconCacheEntry>(ordered.size)
        for (raw in ordered) {
            val stamp = stamps[raw.packageName] ?: 0L
            val cached = l1Get(raw.key, stamp, density, px) ?: continue
            entries.add(
                IconCacheEntry(
                    appKey = raw.key,
                    stamp = stamp,
                    densityDpi = density,
                    iconPx = px,
                    label = cached.label,
                    hasMono = cached.hasMono || cached.appInfo.iconMonochrome != null,
                    monoChecked = cached.monoChecked,
                )
            )
        }
        schedulePersist(
            entries = entries,
            appInfos = resolved,
            dirtyIconKeys = dirtyIcons,
            dirtyMonoKeys = dirtyMono,
            replaceAll = true,
        )
        return finalList
    }

    /**
     * Fast cached snapshot for the first cold-start frame: fresh L1 entries plus L2 disk entries
     * whose `lastUpdateTime` stamp / density / pixel size still match. Decodes WebP files only
     * for fresh entries; never renders drawables. Uncached apps come back with `icon = null` and
     * are filled in by [loadApps].
     */
    @JvmOverloads
    fun loadCachedApps(
        includeMonochrome: Boolean = false,
        priorityPackages: Set<String> = emptySet(),
    ): List<AppInfo> {
        val density = densityDpi()
        val px = iconPixelSize(density)
        val raws = loadRawActivities()
        if (raws.isEmpty()) return emptyList()
        val stamps = lastUpdateTimeByPackage(raws.map { it.packageName }.toSet())
        val rawByKey = raws.associateBy { it.key }
        val ordered = IconCacheIndex.prioritizePackageNames(raws.map { it.key }, priorityPackages)
            .mapNotNull { rawByKey[it] }

        val resolved = HashMap<String, AppInfo>(raws.size)
        val missing = ArrayList<RawActivity>()
        for (raw in ordered) {
            val stamp = stamps[raw.packageName] ?: 0L
            val cached = l1Get(raw.key, stamp, density, px)
            if (cached != null && cached.appInfo.icon != null) {
                resolved[raw.key] = cached.appInfo
            } else {
                missing.add(raw)
            }
        }
        if (missing.isNotEmpty()) {
            val diskIndex = readDiskIndexFresh(stamps, density, px)
            for (raw in missing) {
                val entry = diskIndex[raw.key] ?: continue
                val app = decodeFromDisk(raw, entry, includeMonochrome) ?: continue
                resolved[raw.key] = app
            }
        }
        return raws.map { raw ->
            resolved[raw.key] ?: AppInfo(raw.packageName, raw.activityName, labelFor(raw), null, null)
        }.sortedWith(LABEL_ORDER)
    }

    /**
     * Reloads launcher activities for a single package after an install/update broadcast.
     * L1 entries for the package are dropped first so updated icons are always freshly stamped;
     * other packages' cached [AppInfo] references are untouched.
     */
    @JvmOverloads
    fun loadAppsForPackage(
        packageName: String,
        includeMonochrome: Boolean = false,
    ): List<AppInfo> {
        if (packageName.isBlank()) return emptyList()
        val density = densityDpi()
        val px = iconPixelSize(density)
        removeL1Package(packageName)
        val raws = loadRawActivitiesForPackage(packageName)
        if (raws.isEmpty()) {
            schedulePersist(
                entries = emptyList(),
                appInfos = emptyMap(),
                dirtyIconKeys = emptySet(),
                dirtyMonoKeys = emptySet(),
                replacePackages = setOf(packageName),
            )
            return emptyList()
        }
        val stamps = lastUpdateTimeByPackage(raws.map { it.packageName }.toSet())
        val resolved = LinkedHashMap<String, AppInfo>(raws.size)
        val monoPending = ArrayList<Pair<RawActivity, CachedIcon>>()
        val toDecode = ArrayList<RawActivity>()
        for (raw in raws) {
            val stamp = stamps[raw.packageName] ?: 0L
            val cached = l1Get(raw.key, stamp, density, px)
            when {
                cached == null -> toDecode.add(raw)
                !includeMonochrome || cached.monoChecked -> resolved[raw.key] = cached.appInfo
                else -> monoPending.add(raw to cached)
            }
        }

        val dirtyIcons = HashSet<String>()
        val dirtyMono = HashSet<String>()

        if (monoPending.isNotEmpty()) {
            val updates = runParallel(monoPending) { (raw, cached) ->
                raw.key to computeMonoOnly(raw, cached, density, px)
            }
            for (update in updates) {
                if (update == null) continue
                val app = update.second ?: continue
                resolved[update.first] = app
                if (app.iconMonochrome != null) dirtyMono.add(update.first)
            }
        }

        if (toDecode.isNotEmpty()) {
            val diskIndex = readDiskIndexFresh(stamps, density, px)
            val stillMissing = ArrayList<RawActivity>()
            for (raw in toDecode) {
                val entry = diskIndex[raw.key]
                val app = if (entry != null) decodeFromDisk(raw, entry, includeMonochrome) else null
                if (app != null) resolved[raw.key] = app else stillMissing.add(raw)
            }
            if (stillMissing.isNotEmpty()) {
                val outcomes = runParallel(stillMissing) { raw ->
                    val stamp = stamps[raw.packageName] ?: 0L
                    raw.key to decodeRaw(raw, stamp, density, px, includeMonochrome)
                }
                for (outcome in outcomes) {
                    if (outcome == null) continue
                    val app = outcome.second.app ?: continue
                    resolved[outcome.first] = app
                    if (outcome.second.iconDecoded) dirtyIcons.add(outcome.first)
                    if (outcome.second.monoComputed) dirtyMono.add(outcome.first)
                }
            }
        }

        val entries = ArrayList<IconCacheEntry>(raws.size)
        for (raw in raws) {
            val stamp = stamps[raw.packageName] ?: 0L
            val cached = l1Get(raw.key, stamp, density, px) ?: continue
            entries.add(
                IconCacheEntry(
                    appKey = raw.key,
                    stamp = stamp,
                    densityDpi = density,
                    iconPx = px,
                    label = cached.label,
                    hasMono = cached.hasMono || cached.appInfo.iconMonochrome != null,
                    monoChecked = cached.monoChecked,
                )
            )
        }
        schedulePersist(
            entries = entries,
            appInfos = resolved,
            dirtyIconKeys = dirtyIcons,
            dirtyMonoKeys = dirtyMono,
            replacePackages = setOf(packageName),
        )
        return raws.mapNotNull { resolved[it.key] }.sortedWith(LABEL_ORDER)
    }

    /** Drops in-memory and on-disk cache entries for a removed package. */
    fun invalidatePackage(packageName: String) {
        if (packageName.isBlank()) return
        removeL1Package(packageName)
        schedulePersist(
            entries = emptyList(),
            appInfos = emptyMap(),
            dirtyIconKeys = emptySet(),
            dirtyMonoKeys = emptySet(),
            removePackages = setOf(packageName),
        )
    }

    /**
     * Lightweight snapshot of installed launcher activity keys (`pkg/activity`), used to detect
     * package installs/removals on resume without re-rendering every icon.
     */
    fun installedKeys(): Set<String> {
        val viaLauncher = try {
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
            if (launcherApps == null) emptySet() else {
                val user = Process.myUserHandle()
                launcherApps.getActivityList(null, user).mapNotNull { info ->
                    val component = info.componentName ?: return@mapNotNull null
                    "${component.packageName}/${component.className}"
                }.toSet()
            }
        } catch (_: Exception) {
            emptySet()
        }
        if (viaLauncher.isNotEmpty()) return viaLauncher
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0).mapNotNull { result ->
                val activity = result.activityInfo ?: return@mapNotNull null
                "${activity.packageName}/${activity.name}"
            }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun loadApp(packageName: String, className: String? = null): AppInfo? {
        if (packageName.isBlank()) return null
        return loadAppsForPackage(packageName).firstOrNull { app ->
            app.packageName == packageName && (className == null || app.activityName == className)
        }
    }

    private fun loadRawActivities(): List<RawActivity> {
        val viaLauncher = loadFromLauncherApps()
        val source = viaLauncher.ifEmpty { loadFromPackageManager() }
        return source.distinctBy { it.key }
    }

    private fun loadFromLauncherApps(): List<RawActivity> = try {
        val launcherApps = appContext.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val user = Process.myUserHandle()
        launcherApps.getActivityList(null, user).orEmpty().mapNotNull { info ->
            val component = info.componentName ?: return@mapNotNull null
            val packageName = component.packageName ?: return@mapNotNull null
            val activityName = component.className ?: return@mapNotNull null
            RawActivity(packageName, activityName, info, null)
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun loadRawActivitiesForPackage(packageName: String): List<RawActivity> {
        val viaLauncher = try {
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
            if (launcherApps == null) emptyList() else {
                val user = Process.myUserHandle()
                launcherApps.getActivityList(packageName, user).orEmpty().mapNotNull { info ->
                    val component = info.componentName ?: return@mapNotNull null
                    val pkg = component.packageName ?: return@mapNotNull null
                    val cls = component.className ?: return@mapNotNull null
                    RawActivity(pkg, cls, info, null)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
        if (viaLauncher.isNotEmpty()) return viaLauncher.distinctBy { it.key }
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(packageName)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0).mapNotNull { result ->
                val activity = result.activityInfo ?: return@mapNotNull null
                val pkg = activity.packageName ?: return@mapNotNull null
                val cls = activity.name ?: return@mapNotNull null
                RawActivity(pkg, cls, null, result)
            }.distinctBy { it.key }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    private fun loadFromPackageManager(): List<RawActivity> = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0).mapNotNull { result ->
            val activity = result.activityInfo ?: return@mapNotNull null
            val packageName = activity.packageName ?: return@mapNotNull null
            val activityName = activity.name ?: return@mapNotNull null
            RawActivity(packageName, activityName, null, result)
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun labelFor(raw: RawActivity): String = try {
        val loaded = when {
            raw.launcher != null -> raw.launcher.applicationInfo?.loadLabel(pm)?.toString()
            raw.resolve?.activityInfo != null -> raw.resolve.activityInfo.loadLabel(pm)?.toString()
            else -> null
        }
        loaded?.takeIf { it.isNotBlank() } ?: raw.packageName
    } catch (_: Exception) {
        raw.packageName
    }

    private fun fetchDrawable(raw: RawActivity, densityDpi: Int): Drawable? {
        raw.launcher?.let { info ->
            try {
                info.getIcon(densityDpi)?.let { return it }
            } catch (_: Exception) {
                // fall through to density 0
            }
            try {
                info.getIcon(0)?.let { return it }
            } catch (_: Exception) {
                // fall through to resolve info / null
            }
        }
        return try {
            raw.resolve?.activityInfo?.loadIcon(pm)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeRaw(
        raw: RawActivity,
        stamp: Long,
        densityDpi: Int,
        iconPx: Int,
        includeMonochrome: Boolean,
    ): DecodeOutcome = try {
        val label = labelFor(raw)
        val drawable = fetchDrawable(raw, densityDpi)
        val icon = try {
            drawable?.toBitmap(iconPx, iconPx)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
        val mono = if (includeMonochrome) extractMonochrome(drawable, iconPx) else null
        val app = AppInfo(raw.packageName, raw.activityName, label, icon, mono)
        if (icon != null) {
            l1Put(
                raw.key,
                CachedIcon(
                    stamp = stamp,
                    densityDpi = densityDpi,
                    iconPx = iconPx,
                    label = label,
                    appInfo = app,
                    hasMono = mono != null,
                    monoChecked = includeMonochrome,
                ),
            )
        }
        DecodeOutcome(app, iconDecoded = icon != null, monoComputed = includeMonochrome && mono != null)
    } catch (_: Throwable) {
        DecodeOutcome(null, iconDecoded = false, monoComputed = false)
    }

    private fun computeMonoOnly(
        raw: RawActivity,
        cached: CachedIcon,
        densityDpi: Int,
        iconPx: Int,
    ): AppInfo? = try {
        val mono = extractMonochrome(fetchDrawable(raw, densityDpi), iconPx)
        val updated = cached.appInfo.copy(iconMonochrome = mono)
        l1Put(
            raw.key,
            cached.copy(appInfo = updated, hasMono = mono != null, monoChecked = true),
        )
        updated
    } catch (_: Throwable) {
        null
    }

    /** Renders the adaptive icon's monochrome layer (if any) to an [iconPx] bitmap. */
    private fun extractMonochrome(drawable: Drawable?, iconPx: Int): ImageBitmap? = try {
        val adaptive = drawable as? AdaptiveIconDrawable
        val mono = if (android.os.Build.VERSION.SDK_INT >= 33) adaptive?.monochrome else null
        if (mono == null) {
            null
        } else {
            val bitmap = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            mono.setBounds(0, 0, iconPx, iconPx)
            mono.draw(canvas)
            bitmap.asImageBitmap()
        }
    } catch (_: Throwable) {
        null
    }

    private fun densityDpi(): Int = appContext.resources.displayMetrics.densityDpi

    private fun iconPixelSize(density: Int): Int =
        (56 * density / 160.0).roundToInt().coerceIn(128, 256)

    private fun cacheDir(): File = File(appContext.cacheDir, CACHE_DIR_NAME)

    /**
     * Bulk package update stamps via a single `getInstalledPackages(0)` call, with a per-package
     * fallback for any launchable package missing from the bulk result.
     */
    private fun lastUpdateTimeByPackage(packages: Set<String>): Map<String, Long> {
        val result = HashMap<String, Long>(packages.size + 32)
        try {
            for (info in pm.getInstalledPackages(0)) {
                result[info.packageName] = info.lastUpdateTime
            }
        } catch (_: Throwable) {
            // fall back to per-package lookups
        }
        for (pkg in packages) {
            if (pkg in result) continue
            val stamp = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0).lastUpdateTime
            } catch (_: Throwable) {
                0L
            }
            result[pkg] = stamp
        }
        return result
    }

    private fun readDiskIndexFresh(
        stamps: Map<String, Long>,
        densityDpi: Int,
        iconPx: Int,
    ): Map<String, IconCacheEntry> {
        val indexFile = File(cacheDir(), IconCacheIndex.INDEX_FILE)
        if (!indexFile.exists()) return emptyMap()
        val text = try {
            indexFile.readText()
        } catch (_: Throwable) {
            return emptyMap()
        }
        val entries = IconCacheIndex.decode(text)
        if (entries.isEmpty()) return emptyMap()
        return IconCacheIndex.filterFresh(entries, stamps, densityDpi, iconPx).associateBy { it.appKey }
    }

    private fun decodeFromDisk(
        raw: RawActivity,
        entry: IconCacheEntry,
        includeMonochrome: Boolean,
    ): AppInfo? {
        val dir = cacheDir()
        val iconFile = File(dir, IconCacheIndex.iconFileNameFor(entry.appKey))
        if (!iconFile.exists()) return null
        val iconBitmap = try {
            BitmapFactory.decodeFile(iconFile.absolutePath)
        } catch (_: Throwable) {
            null
        } ?: return null
        val icon = iconBitmap.asImageBitmap()
        var mono: ImageBitmap? = null
        var monoOnDisk = entry.hasMono
        if (includeMonochrome && entry.hasMono) {
            val monoFile = File(dir, IconCacheIndex.monoFileNameFor(entry.appKey))
            if (monoFile.exists()) {
                mono = try {
                    BitmapFactory.decodeFile(monoFile.absolutePath)?.asImageBitmap()
                } catch (_: Throwable) {
                    null
                }
            }
        } else if (!includeMonochrome && entry.hasMono) {
            // Keep track of the cached monochrome layer without decoding it, so a themed-off
            // reload does not drop it from the index or delete its disk file.
            monoOnDisk = File(dir, IconCacheIndex.monoFileNameFor(entry.appKey)).exists()
        }
        val label = entry.label.ifBlank { raw.packageName }
        val appInfo = AppInfo(raw.packageName, raw.activityName, label, icon, mono)
        val hasMono = if (includeMonochrome) mono != null else monoOnDisk
        val monoChecked = if (includeMonochrome) {
            entry.monoChecked && (!entry.hasMono || mono != null)
        } else {
            entry.monoChecked && !entry.hasMono
        }
        l1Put(
            entry.appKey,
            CachedIcon(
                stamp = entry.stamp,
                densityDpi = entry.densityDpi,
                iconPx = entry.iconPx,
                label = label,
                appInfo = appInfo,
                hasMono = hasMono,
                monoChecked = monoChecked,
            ),
        )
        return appInfo
    }

    private fun l1Get(key: String, stamp: Long, densityDpi: Int, iconPx: Int): CachedIcon? {
        synchronized(SharedCache.lock) {
            val cached = SharedCache.icons[key] ?: return null
            if (cached.stamp != stamp || cached.densityDpi != densityDpi || cached.iconPx != iconPx) {
                return null
            }
            if (cached.appInfo.icon == null) return null
            return cached
        }
    }

    private fun l1Put(key: String, cached: CachedIcon) {
        synchronized(SharedCache.lock) {
            SharedCache.icons[key] = cached
        }
    }

    private fun removeL1Package(packageName: String) {
        synchronized(SharedCache.lock) {
            val iterator = SharedCache.icons.entries.iterator()
            while (iterator.hasNext()) {
                if (iterator.next().value.appInfo.packageName == packageName) iterator.remove()
            }
        }
    }

    private fun <T, R : Any> runParallel(items: List<T>, task: (T) -> R?): List<R?> {
        if (items.isEmpty()) return emptyList()
        if (items.size == 1) return listOf(runCatching { task(items[0]) }.getOrNull())
        val futures = items.map { item ->
            DecodePool.executor.submit(Callable<R?> { runCatching { task(item) }.getOrNull() })
        }
        return futures.map { future -> runCatching { future.get() }.getOrNull() }
    }

    private fun schedulePersist(
        entries: List<IconCacheEntry>,
        appInfos: Map<String, AppInfo>,
        dirtyIconKeys: Set<String>,
        dirtyMonoKeys: Set<String>,
        replaceAll: Boolean = false,
        replacePackages: Set<String> = emptySet(),
        removePackages: Set<String> = emptySet(),
    ) {
        if (entries.isEmpty() && dirtyIconKeys.isEmpty() && replacePackages.isEmpty() &&
            removePackages.isEmpty()
        ) {
            return
        }
        val dir = cacheDir()
        val iconBitmaps = dirtyIconKeys.mapNotNull { key ->
            appInfos[key]?.icon?.let { key to it }
        }.toMap()
        val monoBitmaps = dirtyMonoKeys.mapNotNull { key ->
            appInfos[key]?.iconMonochrome?.let { key to it }
        }.toMap()
        val iconKeys = dirtyIconKeys.toSet()
        // Persist jobs run on one IO coroutine in enqueue order, so a slow full-pass
        // `replaceAll` write can never overtake and wipe a newer incremental package write.
        DecodePool.diskQueue.trySend {
            writeDiskCacheLocked(
                dir = dir,
                entries = entries,
                iconBitmaps = iconBitmaps,
                monoBitmaps = monoBitmaps,
                iconKeys = iconKeys,
                replaceAll = replaceAll,
                replacePackages = replacePackages,
                removePackages = removePackages,
            )
        }
    }

    private fun writeDiskCacheLocked(
        dir: File,
        entries: List<IconCacheEntry>,
        iconBitmaps: Map<String, ImageBitmap>,
        monoBitmaps: Map<String, ImageBitmap>,
        iconKeys: Set<String>,
        replaceAll: Boolean,
        replacePackages: Set<String>,
        removePackages: Set<String>,
    ) {
        if (!dir.exists()) dir.mkdirs()
        for ((key, image) in iconBitmaps) {
            writeWebp(File(dir, IconCacheIndex.iconFileNameFor(key)), image)
        }
        for ((key, image) in monoBitmaps) {
            writeWebp(File(dir, IconCacheIndex.monoFileNameFor(key)), image)
        }
        val indexFile = File(dir, IconCacheIndex.INDEX_FILE)
        val previous = if (replaceAll) {
            emptyList()
        } else {
            runCatching {
                if (indexFile.exists()) IconCacheIndex.decode(indexFile.readText()) else emptyList()
            }.getOrDefault(emptyList())
        }
        val merged = LinkedHashMap<String, IconCacheEntry>()
        for (entry in previous) {
            val pkg = entry.appKey.substringBefore('/')
            if (pkg in removePackages || pkg in replacePackages) continue
            merged[entry.appKey] = entry
        }
        for (entry in entries) merged[entry.appKey] = entry
        val valid = merged.values.filter { entry ->
            File(dir, IconCacheIndex.iconFileNameFor(entry.appKey)).exists()
        }
        val text = IconCacheIndex.encode(valid)
        val tmp = File(dir, "${IconCacheIndex.INDEX_FILE}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(indexFile)) {
            indexFile.delete()
            tmp.renameTo(indexFile)
        }
        cleanupDiskDir(dir, valid, iconKeys)
    }

    private fun writeWebp(file: File, image: ImageBitmap) {
        runCatching {
            val bitmap = image.asAndroidBitmap()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }

    private fun cleanupDiskDir(dir: File, validEntries: List<IconCacheEntry>, iconKeys: Set<String>) {
        runCatching {
            // Delete stale mono files for apps whose current icon has no monochrome layer.
            for (key in iconKeys) {
                val entry = validEntries.firstOrNull { it.appKey == key }
                if (entry != null && !entry.hasMono) {
                    runCatching { File(dir, IconCacheIndex.monoFileNameFor(key)).delete() }
                }
            }
            val referenced = HashSet<String>(validEntries.size * 2)
            for (entry in validEntries) {
                referenced.add(IconCacheIndex.iconFileNameFor(entry.appKey))
                if (entry.hasMono) referenced.add(IconCacheIndex.monoFileNameFor(entry.appKey))
            }
            val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") } ?: return
            for (file in files) {
                if (file.name !in referenced) runCatching { file.delete() }
            }
            val remaining = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") } ?: return
            if (remaining.size > MAX_DISK_FILES) {
                remaining.sortedBy { it.lastModified() }
                    .take(remaining.size - MAX_DISK_FILES)
                    .forEach { runCatching { it.delete() } }
            }
        }
    }

    private class RawActivity(
        val packageName: String,
        val activityName: String,
        val launcher: LauncherActivityInfo?,
        val resolve: ResolveInfo?,
    ) {
        val key: String get() = "$packageName/$activityName"
    }

    private data class CachedIcon(
        val stamp: Long,
        val densityDpi: Int,
        val iconPx: Int,
        val label: String,
        val appInfo: AppInfo,
        val hasMono: Boolean,
        val monoChecked: Boolean,
    )

    private data class DecodeOutcome(
        val app: AppInfo?,
        val iconDecoded: Boolean,
        val monoComputed: Boolean,
    )

    private object SharedCache {
        val lock = Any()
        val icons = object : LinkedHashMap<String, CachedIcon>(64, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CachedIcon>?,
            ): Boolean = size > MAX_L1_ENTRIES
        }
    }

    private object DecodePool {
        val executor: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
            Thread(runnable, "zupp-icon-decode").apply { isDaemon = true }
        }
        val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val diskQueue = Channel<suspend () -> Unit>(Channel.UNLIMITED)

        init {
            diskScope.launch {
                for (job in diskQueue) {
                    runCatching { job() }
                }
            }
        }
    }

    private companion object {
        const val CACHE_DIR_NAME = "app_icon_cache"
        const val MAX_L1_ENTRIES = 400
        const val MAX_DISK_FILES = 600
        val LABEL_ORDER: Comparator<AppInfo> = compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }
    }
}
