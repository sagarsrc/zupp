package com.zupp.gestures

import com.zupp.gestures.data.BackupValue
import com.zupp.gestures.data.ConfigBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfigBackupCodecTest {
    @Test
    fun roundTripsEverySupportedPreferenceType() {
        val entries = mapOf(
            "binding_SWIPE_UP" to BackupValue.Str("builtin|OPEN_APP_DRAWER"),
            "binding_ROTATE_COUNTERCLOCKWISE" to
                BackupValue.Str("app|com.Slack|slack.app.HomeActivity|Slack"),
            "bindings_initialized" to BackupValue.Bool(true),
            "onboarding_complete" to BackupValue.Bool(false),
            "version_counter" to BackupValue.IntValue(42),
            "usage_count" to BackupValue.LongValue(9_000_000_000L),
            "some_float" to BackupValue.FloatValue(0.75f),
            "string_set" to BackupValue.StrSet(setOf("a", "b", "c")),
        )
        val json = ConfigBackupCodec.encode(entries, nowMs = 1_700_000_000_000L)
        val decoded = ConfigBackupCodec.decode(json)
        assertEquals(entries, decoded)
    }

    @Test
    fun roundTripsAppearanceAndLogoOnlyHomeSettings() {
        val entries = mapOf(
            "wallpaper_enabled" to BackupValue.Bool(true),
            "wallpaper_dim" to BackupValue.FloatValue(0.4f),
            "label_shadow_strength" to BackupValue.FloatValue(0.83f),
            "logo_only_home" to BackupValue.Bool(true),
        )
        val json = ConfigBackupCodec.encode(entries, nowMs = 1_700_000_000_000L)
        val decoded = ConfigBackupCodec.decode(json)
        assertEquals(entries.keys, decoded?.keys)
        assertEquals(BackupValue.Bool(true), decoded?.get("wallpaper_enabled"))
        assertEquals(BackupValue.Bool(true), decoded?.get("logo_only_home"))
        val dim = (decoded?.get("wallpaper_dim") as? BackupValue.FloatValue)?.value
        val shadow = (decoded?.get("label_shadow_strength") as? BackupValue.FloatValue)?.value
        assertEquals(0.4f, dim ?: -1f, 0.0001f)
        assertEquals(0.83f, shadow ?: -1f, 0.0001f)
    }

    @Test
    fun preservesWorkspacePayloadVerbatim() {
        val workspace = BackupValue.Str(
            "{\"pages\":[{\"id\":\"page-0\",\"cells\":[null,null,null,null]}]}",
        )
        val decoded = ConfigBackupCodec.decode(
            ConfigBackupCodec.encode(mapOf("workspace_pages_v1" to workspace), 1L),
        )
        assertEquals(workspace, decoded?.get("workspace_pages_v1"))
    }

    @Test
    fun rejectsMalformedOrForeignPayloads() {
        assertNull(ConfigBackupCodec.decode("not json"))
        assertNull(ConfigBackupCodec.decode("{}"))
        assertNull(ConfigBackupCodec.decode("{\"format\":\"other-app\",\"version\":1,\"data\":{}}"))
        assertNull(ConfigBackupCodec.decode("{\"format\":\"zupp-backup\",\"version\":99,\"data\":{}}"))
        assertNull(ConfigBackupCodec.decode("{\"format\":\"zupp-backup\",\"version\":1}"))
    }

    @Test
    fun emptyDataIsValid() {
        val decoded = ConfigBackupCodec.decode(
            ConfigBackupCodec.encode(emptyMap(), 1L),
        )
        assertEquals(emptyMap<String, BackupValue>(), decoded)
    }
}
