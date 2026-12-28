package com.zupp.gestures.data

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.util.Log
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.core.model.GestureId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val preferences: SharedPreferences?
    private val mutableBindings: MutableStateFlow<Map<GestureId, ActionSpec>>
    private val mutableDockPackages: MutableStateFlow<List<String>>
    private val mutableDockVisible: MutableStateFlow<Boolean>
    private val mutableHapticsEnabled: MutableStateFlow<Boolean>
    private val mutableOnboardingComplete: MutableStateFlow<Boolean>
    private val mutableThemedIcons: MutableStateFlow<Boolean>
    private val mutableWallpaperColors: MutableStateFlow<Boolean>
    private val mutableNotificationDots: MutableStateFlow<Boolean>
    private val mutableWallpaperEnabled: MutableStateFlow<Boolean>
    private val mutableWallpaperDim: MutableStateFlow<Float>
    private val mutableWallpaperWashTone: MutableStateFlow<WallpaperWashTone>
    private val mutableLabelShadowStrength: MutableStateFlow<Float>
    private val mutableLogoOnlyHome: MutableStateFlow<Boolean>
    private val mutableAppThemeMode: MutableStateFlow<SystemThemeMode>
    private val mutableAccentPreference: MutableStateFlow<AccentPreference>
    private val mutableThemedIconsMode: MutableStateFlow<ThemedIconsPreference>
    private val mutableSpotlightScrim: MutableStateFlow<Float>
    private val mutableDrawerScrim: MutableStateFlow<Float>
    private val stockDockSeeded: Boolean

    init {
        // Read once and check each value's type so one corrupt entry cannot hide the others.
        val snapshot = try {
            val prefs = context.getSharedPreferences("zupp_prefs", Context.MODE_PRIVATE)
            prefs to prefs.all
        } catch (error: RuntimeException) {
            Log.w(TAG, "Settings unavailable, using in-memory defaults", error)
            null
        }
        preferences = snapshot?.first
        val saved = snapshot?.second.orEmpty()
        val initialBindings = if (saved[INITIALIZED] == true) {
            val loaded = buildMap {
                for (gesture in GestureId.entries) {
                    val action = ActionCodec.decode(saved[key(gesture)] as? String)
                    if (action != null) put(gesture, action)
                }
            }
            // One-time seed for installs that predate the rotation gestures: bind them only if
            // the user has not set anything for those gestures.
            val withRotation = if (saved[ROTATION_SEEDED] != true) {
                val missing = ROTATION_GESTURES.filter { it !in loaded }
                persist {
                    putBoolean(ROTATION_SEEDED, true)
                    for (gesture in missing) {
                        defaultBindings[gesture]?.let { putString(key(gesture), ActionCodec.encode(it)) }
                    }
                }
                loaded + missing.mapNotNull { gesture -> defaultBindings[gesture]?.let { gesture to it } }
            } else {
                loaded
            }
            // Legacy pane-model migration: clear the old default only when it is still the
            // default OPEN_APP_DRAWER binding. The bottom-up drawer migration below restores it.
            val withoutLegacySwipeUp = if (saved[SWIPE_UP_CLEARED] != true) {
                val removeDefault = withRotation[GestureId.SWIPE_UP]?.type == ActionType.OPEN_APP_DRAWER
                persist {
                    putBoolean(SWIPE_UP_CLEARED, true)
                    if (removeDefault) remove(key(GestureId.SWIPE_UP))
                }
                if (removeDefault) withRotation - GestureId.SWIPE_UP else withRotation
            } else {
                withRotation
            }
            var next = withoutLegacySwipeUp
            val seedSwipeUpDrawer = saved[SWIPE_UP_DRAWER_V2] != true
            val migrateSwipeDownSearch = saved[SWIPE_DOWN_SEARCH_V1] != true
            if (seedSwipeUpDrawer || migrateSwipeDownSearch) {
                val swipeUpDrawer = if (seedSwipeUpDrawer && next[GestureId.SWIPE_UP] == null) {
                    defaultBindings.getValue(GestureId.SWIPE_UP)
                } else {
                    null
                }
                if (swipeUpDrawer != null) next = next + (GestureId.SWIPE_UP to swipeUpDrawer)
                val swipeDownSearch = if (
                    migrateSwipeDownSearch &&
                    next[GestureId.SWIPE_DOWN]?.type == ActionType.EXPAND_NOTIFICATIONS
                ) {
                    defaultBindings.getValue(GestureId.SWIPE_DOWN)
                } else {
                    null
                }
                if (swipeDownSearch != null) next = next + (GestureId.SWIPE_DOWN to swipeDownSearch)
                persist {
                    if (seedSwipeUpDrawer) putBoolean(SWIPE_UP_DRAWER_V2, true)
                    if (migrateSwipeDownSearch) putBoolean(SWIPE_DOWN_SEARCH_V1, true)
                    if (swipeUpDrawer != null) {
                        putString(key(GestureId.SWIPE_UP), ActionCodec.encode(swipeUpDrawer))
                    }
                    if (swipeDownSearch != null) {
                        putString(key(GestureId.SWIPE_DOWN), ActionCodec.encode(swipeDownSearch))
                    }
                }
            }
            next
        } else {
            writeDefaults()
            defaultBindings
        }
        mutableBindings = MutableStateFlow(initialBindings)
        mutableDockPackages = MutableStateFlow(normalizeDock((saved[DOCK_PACKAGES] as? String).orEmpty().lines()))
        mutableDockVisible = MutableStateFlow(saved[DOCK_VISIBLE] as? Boolean ?: true)
        mutableHapticsEnabled = MutableStateFlow(saved[HAPTICS] as? Boolean ?: true)
        mutableOnboardingComplete = MutableStateFlow(saved[ONBOARDING] as? Boolean ?: false)
        val initialThemedIconsMode = if (saved[THEMED_ICONS_MODE] is String) {
            ThemedIconsPreference.fromPref(saved[THEMED_ICONS_MODE] as String)
        } else if (saved[THEMED_ICONS] == true) {
            ThemedIconsPreference.ON
        } else {
            ThemedIconsPreference.SYSTEM
        }
        val initialAccentPreference = if (saved[ACCENT_MODE] is String) {
            AccentPreference.fromPref(saved[ACCENT_MODE] as String)
        } else if (saved[WALLPAPER_COLORS] == true) {
            AccentPreference.WALLPAPER
        } else {
            AccentPreference.SYSTEM
        }
        mutableThemedIcons = MutableStateFlow(initialThemedIconsMode == ThemedIconsPreference.ON)
        mutableWallpaperColors = MutableStateFlow(initialAccentPreference == AccentPreference.WALLPAPER)
        mutableAppThemeMode = MutableStateFlow(
            if (saved[APP_THEME_MODE] is String) {
                SystemThemeMode.fromPref(saved[APP_THEME_MODE] as String)
            } else {
                SystemThemeMode.SYSTEM
            },
        )
        mutableAccentPreference = MutableStateFlow(initialAccentPreference)
        mutableThemedIconsMode = MutableStateFlow(initialThemedIconsMode)
        mutableSpotlightScrim = MutableStateFlow(
            ((saved[SPOTLIGHT_SCRIM] as? Number)?.toFloat() ?: AppearanceResolver.AUTO_SCRIM)
                .let { if (it < 0f) AppearanceResolver.AUTO_SCRIM else it },
        )
        mutableDrawerScrim = MutableStateFlow(
            ((saved[DRAWER_SCRIM] as? Number)?.toFloat() ?: AppearanceResolver.AUTO_SCRIM)
                .let { if (it < 0f) AppearanceResolver.AUTO_SCRIM else it },
        )
        mutableNotificationDots = MutableStateFlow(saved[NOTIFICATION_DOTS] as? Boolean ?: true)
        mutableWallpaperEnabled = MutableStateFlow(saved[WALLPAPER_ENABLED] as? Boolean ?: false)
        mutableWallpaperDim = MutableStateFlow(
            (saved[WALLPAPER_DIM] as? Number)?.toFloat()?.let { WallpaperBackdrop.coerceDim(it) } ?: 0.4f,
        )
        mutableWallpaperWashTone = MutableStateFlow(
            WallpaperWashTone.fromPref(saved[WALLPAPER_WASH_TONE] as? String),
        )
        mutableLabelShadowStrength = MutableStateFlow(
            (saved[LABEL_SHADOW_STRENGTH] as? Number)?.toFloat()?.let { WallpaperBackdrop.shadowAlpha(it) } ?: 0.8f,
        )
        mutableLogoOnlyHome = MutableStateFlow(saved[LOGO_ONLY_HOME] as? Boolean ?: false)
        // Persist appearance defaults on first load so ConfigBackup exports explicit values
        // for every key (including sliders/toggles the user has not touched yet).
        if (
            saved[WALLPAPER_ENABLED] !is Boolean ||
            saved[WALLPAPER_DIM] !is Number ||
            saved[WALLPAPER_WASH_TONE] !is String ||
            saved[LABEL_SHADOW_STRENGTH] !is Number ||
            saved[LOGO_ONLY_HOME] !is Boolean ||
            saved[APP_THEME_MODE] !is String ||
            saved[ACCENT_MODE] !is String ||
            saved[THEMED_ICONS_MODE] !is String ||
            saved[SPOTLIGHT_SCRIM] !is Number ||
            saved[DRAWER_SCRIM] !is Number
        ) {
            persist {
                putBoolean(WALLPAPER_ENABLED, mutableWallpaperEnabled.value)
                putFloat(WALLPAPER_DIM, mutableWallpaperDim.value)
                putString(WALLPAPER_WASH_TONE, mutableWallpaperWashTone.value.prefValue)
                putFloat(LABEL_SHADOW_STRENGTH, mutableLabelShadowStrength.value)
                putBoolean(LOGO_ONLY_HOME, mutableLogoOnlyHome.value)
                putString(APP_THEME_MODE, mutableAppThemeMode.value.prefValue)
                putString(ACCENT_MODE, mutableAccentPreference.value.prefValue)
                putString(THEMED_ICONS_MODE, mutableThemedIconsMode.value.prefValue)
                putFloat(SPOTLIGHT_SCRIM, mutableSpotlightScrim.value)
                putFloat(DRAWER_SCRIM, mutableDrawerScrim.value)
            }
        }
        stockDockSeeded = saved[DOCK_STOCK_SEEDED] as? Boolean ?: false
    }

    val bindings: StateFlow<Map<GestureId, ActionSpec>> = mutableBindings.asStateFlow()
    val dockPackages: StateFlow<List<String>> = mutableDockPackages.asStateFlow()
    val dockVisible: StateFlow<Boolean> = mutableDockVisible.asStateFlow()
    val hapticsEnabled: StateFlow<Boolean> = mutableHapticsEnabled.asStateFlow()
    val onboardingComplete: StateFlow<Boolean> = mutableOnboardingComplete.asStateFlow()
    val themedIcons: StateFlow<Boolean> = mutableThemedIcons.asStateFlow()
    val wallpaperColors: StateFlow<Boolean> = mutableWallpaperColors.asStateFlow()
    val notificationDots: StateFlow<Boolean> = mutableNotificationDots.asStateFlow()
    val wallpaperEnabled: StateFlow<Boolean> = mutableWallpaperEnabled.asStateFlow()
    val wallpaperDim: StateFlow<Float> = mutableWallpaperDim.asStateFlow()
    val wallpaperWashTone: StateFlow<WallpaperWashTone> = mutableWallpaperWashTone.asStateFlow()
    val labelShadowStrength: StateFlow<Float> = mutableLabelShadowStrength.asStateFlow()
    val logoOnlyHome: StateFlow<Boolean> = mutableLogoOnlyHome.asStateFlow()
    val appThemeMode: StateFlow<SystemThemeMode> = mutableAppThemeMode.asStateFlow()
    val accentPreference: StateFlow<AccentPreference> = mutableAccentPreference.asStateFlow()
    val themedIconsMode: StateFlow<ThemedIconsPreference> = mutableThemedIconsMode.asStateFlow()
    val spotlightScrim: StateFlow<Float> = mutableSpotlightScrim.asStateFlow()
    val drawerScrim: StateFlow<Float> = mutableDrawerScrim.asStateFlow()
    val isStockDockSeeded: Boolean get() = stockDockSeeded

    @Synchronized
    fun setBinding(gesture: GestureId, action: ActionSpec?) {
        val encoded = action?.let(ActionCodec::encode)
        val next = if (encoded == null) {
            mutableBindings.value - gesture
        } else {
            val validated = ActionCodec.decode(encoded) ?: return
            mutableBindings.value + (gesture to validated)
        }
        persist {
            putBoolean(INITIALIZED, true)
            if (encoded == null) remove(key(gesture)) else putString(key(gesture), encoded)
        }
        mutableBindings.value = next
    }

    @Synchronized
    fun resetBindings() {
        writeDefaults()
        mutableBindings.value = defaultBindings
    }

    private fun writeDefaults() {
        persist {
            putBoolean(INITIALIZED, true)
            putBoolean(ROTATION_SEEDED, true)
            putBoolean(SWIPE_UP_CLEARED, true)
            putBoolean(SWIPE_UP_DRAWER_V2, true)
            putBoolean(SWIPE_DOWN_SEARCH_V1, true)
            for (gesture in GestureId.entries) {
                val action = defaultBindings[gesture]
                if (action == null) remove(key(gesture)) else putString(key(gesture), ActionCodec.encode(action))
            }
        }
    }

    @Synchronized
    fun setDockPackages(packages: List<String>) {
        val pinned = normalizeDock(packages)
        persist { putString(DOCK_PACKAGES, pinned.joinToString("\n")) }
        mutableDockPackages.value = pinned
    }

    private fun normalizeDock(packages: List<String>): List<String> = packages.asSequence()
        .filter { it.isNotBlank() && '\n' !in it && '\r' !in it }
        .distinct()
        .take(4)
        .toList()

    @Synchronized
    fun setDockVisible(visible: Boolean) {
        persist { putBoolean(DOCK_VISIBLE, visible) }
        mutableDockVisible.value = visible
    }

    @Synchronized
    fun setHapticsEnabled(enabled: Boolean) {
        persist { putBoolean(HAPTICS, enabled) }
        mutableHapticsEnabled.value = enabled
    }

    @Synchronized
    fun setOnboardingComplete(complete: Boolean) {
        persist { putBoolean(ONBOARDING, complete) }
        mutableOnboardingComplete.value = complete
    }

    fun markStockDockSeeded() {
        persist { putBoolean(DOCK_STOCK_SEEDED, true) }
    }

    @Synchronized
    fun setThemedIcons(enabled: Boolean) {
        setThemedIconsMode(if (enabled) ThemedIconsPreference.ON else ThemedIconsPreference.SYSTEM)
    }

    @Synchronized
    fun setWallpaperColors(enabled: Boolean) {
        setAccentPreference(if (enabled) AccentPreference.WALLPAPER else AccentPreference.SYSTEM)
    }

    @Synchronized
    fun setAppThemeMode(mode: SystemThemeMode) {
        persist { putString(APP_THEME_MODE, mode.prefValue) }
        mutableAppThemeMode.value = mode
    }

    @Synchronized
    fun setAccentPreference(pref: AccentPreference) {
        persist {
            putString(ACCENT_MODE, pref.prefValue)
            putBoolean(WALLPAPER_COLORS, pref == AccentPreference.WALLPAPER)
        }
        mutableAccentPreference.value = pref
        mutableWallpaperColors.value = pref == AccentPreference.WALLPAPER
    }

    @Synchronized
    fun setThemedIconsMode(mode: ThemedIconsPreference) {
        persist {
            putString(THEMED_ICONS_MODE, mode.prefValue)
            putBoolean(THEMED_ICONS, mode == ThemedIconsPreference.ON)
        }
        mutableThemedIconsMode.value = mode
        mutableThemedIcons.value = mode == ThemedIconsPreference.ON
    }

    @Synchronized
    fun setSpotlightScrim(value: Float) {
        val next = if (value.isNaN() || value < 0f) {
            AppearanceResolver.AUTO_SCRIM
        } else {
            value.coerceIn(AppearanceResolver.MIN_SCRIM, AppearanceResolver.MAX_SPOTLIGHT_SCRIM)
        }
        persist { putFloat(SPOTLIGHT_SCRIM, next) }
        mutableSpotlightScrim.value = next
    }

    @Synchronized
    fun setDrawerScrim(value: Float) {
        val next = if (value.isNaN() || value < 0f) {
            AppearanceResolver.AUTO_SCRIM
        } else {
            value.coerceIn(AppearanceResolver.MIN_SCRIM, AppearanceResolver.MAX_DRAWER_SCRIM)
        }
        persist { putFloat(DRAWER_SCRIM, next) }
        mutableDrawerScrim.value = next
    }

    fun systemThemedIconsEnabled(): Boolean {
        return try {
            val cr = appContext.contentResolver
            val secure = Settings.Secure.getString(cr, "themed_icons")?.toIntOrNull() == 1
            val system = Settings.System.getInt(cr, "themed_icons", 0) == 1
            secure || system
        } catch (error: Exception) {
            Log.w(TAG, "Could not read system themed icons setting", error)
            false
        }
    }

    @Synchronized
    fun setNotificationDots(enabled: Boolean) {
        persist { putBoolean(NOTIFICATION_DOTS, enabled) }
        mutableNotificationDots.value = enabled
    }

    @Synchronized
    fun setWallpaperEnabled(enabled: Boolean) {
        persist { putBoolean(WALLPAPER_ENABLED, enabled) }
        mutableWallpaperEnabled.value = enabled
    }

    @Synchronized
    fun setWallpaperDim(value: Float) {
        val coerced = WallpaperBackdrop.coerceDim(value)
        persist { putFloat(WALLPAPER_DIM, coerced) }
        mutableWallpaperDim.value = coerced
    }

    @Synchronized
    fun setWallpaperWashTone(tone: WallpaperWashTone) {
        persist { putString(WALLPAPER_WASH_TONE, tone.prefValue) }
        mutableWallpaperWashTone.value = tone
    }

    @Synchronized
    fun setLabelShadowStrength(value: Float) {
        val coerced = WallpaperBackdrop.shadowAlpha(value)
        persist { putFloat(LABEL_SHADOW_STRENGTH, coerced) }
        mutableLabelShadowStrength.value = coerced
    }

    @Synchronized
    fun setLogoOnlyHome(enabled: Boolean) {
        persist { putBoolean(LOGO_ONLY_HOME, enabled) }
        mutableLogoOnlyHome.value = enabled
    }

    private fun key(gesture: GestureId) = "binding_${gesture.name}"

    private fun persist(change: SharedPreferences.Editor.() -> Unit) {
        val prefs = preferences ?: return
        try {
            if (!prefs.edit().apply(change).commit()) {
                Log.w(TAG, "Could not save settings to disk")
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not save settings", error)
        }
    }

    companion object {
        private const val TAG = "SettingsRepository"
        private const val INITIALIZED = "bindings_initialized"
        private const val DOCK_PACKAGES = "dock_packages"
        private const val DOCK_VISIBLE = "dock_visible"
        private const val HAPTICS = "haptics_enabled"
        private const val ONBOARDING = "onboarding_complete"
        private const val THEMED_ICONS = "themed_icons"
        private const val WALLPAPER_COLORS = "wallpaper_colors"
        private const val NOTIFICATION_DOTS = "notification_dots"
        private const val WALLPAPER_ENABLED = "wallpaper_enabled"
        private const val WALLPAPER_DIM = "wallpaper_dim"
        private const val WALLPAPER_WASH_TONE = "wallpaper_wash_tone"
        private const val LABEL_SHADOW_STRENGTH = "label_shadow_strength"
        private const val LOGO_ONLY_HOME = "logo_only_home"
        private const val APP_THEME_MODE = "app_theme_mode"
        private const val ACCENT_MODE = "accent_mode"
        private const val THEMED_ICONS_MODE = "themed_icons_mode"
        private const val SPOTLIGHT_SCRIM = "spotlight_scrim"
        private const val DRAWER_SCRIM = "drawer_scrim"
        private const val DOCK_STOCK_SEEDED = "dock_stock_seeded_v1"
        private const val ROTATION_SEEDED = "rotation_seeded_v1"
        private const val SWIPE_UP_CLEARED = "swipe_up_cleared_v1"
        private const val SWIPE_UP_DRAWER_V2 = "swipe_up_drawer_v2"
        private const val SWIPE_DOWN_SEARCH_V1 = "swipe_down_search_v1"

        private val ROTATION_GESTURES = listOf(
            GestureId.ROTATE_CLOCKWISE,
            GestureId.ROTATE_COUNTERCLOCKWISE,
        )

        @Volatile
        private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository = instance ?: synchronized(this) {
            instance ?: SettingsRepository(context.applicationContext).also { instance = it }
        }

        val defaultBindings: Map<GestureId, ActionSpec> = buildMap {
            // Swipe up opens the bottom-up App Drawer by default.
            put(GestureId.SWIPE_UP, ActionSpec.builtin(ActionType.OPEN_APP_DRAWER))
            put(GestureId.SWIPE_DOWN, ActionSpec.builtin(ActionType.OPEN_ZUPP_SEARCH))
            put(GestureId.DOUBLE_TAP, ActionSpec.builtin(ActionType.LOCK_SCREEN))
            put(GestureId.DOUBLE_TAP_SWIPE_UP, ActionSpec.builtin(ActionType.OPEN_RECENTS))
            put(GestureId.DOUBLE_TAP_SWIPE_DOWN, ActionSpec.builtin(ActionType.OPEN_ASSISTANT))
            put(GestureId.TWO_FINGER_SWIPE_UP, ActionSpec.builtin(ActionType.OPEN_ZUPP_SEARCH))
            put(GestureId.TWO_FINGER_SWIPE_DOWN, ActionSpec.builtin(ActionType.EXPAND_QUICK_SETTINGS))
            put(GestureId.PINCH_IN, ActionSpec.builtin(ActionType.OPEN_ZUPP_SETTINGS))
            put(GestureId.ROTATE_CLOCKWISE, ActionSpec.builtin(ActionType.OPEN_RECENTS))
            put(GestureId.ROTATE_COUNTERCLOCKWISE, ActionSpec.builtin(ActionType.OPEN_APP_DRAWER))
        }
    }
}
