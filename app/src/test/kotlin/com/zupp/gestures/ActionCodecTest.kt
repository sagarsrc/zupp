package com.zupp.gestures

import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.data.ActionCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActionCodecTest {
    @Test
    fun appPreservesIndependentOptionalFields() {
        val app = ActionSpec(ActionType.LAUNCH_APP, packageName = "com.example")
        val activity = "com.example.Main"
        assertWireFormat(app, "app|com.example||")
        assertWireFormat(app.copy(className = activity), "app|com.example|com.example.Main|")
        assertWireFormat(app.copy(label = "My App"), "app|com.example||My+App")
        assertWireFormat(
            app.copy(className = activity, label = "Café & Tea | 50%+"),
            "app|com.example|com.example.Main|Caf%C3%A9+%26+Tea+%7C+50%25%2B",
        )
    }

    @Test
    fun shortcutPreservesEscapedIdAndOptionalLabel() {
        val shortcut = ActionSpec(
            ActionType.LAUNCH_SHORTCUT,
            packageName = "com.example",
            shortcutId = "chat/1|2+3",
        )
        val prefix = "shortcut|com.example|chat%2F1%7C2%2B3|"
        assertWireFormat(shortcut, prefix)
        assertWireFormat(shortcut.copy(label = "A & B | ☕"), prefix + "A+%26+B+%7C+%E2%98%95")
    }

    @Test
    fun everyBuiltinUsesItsEnumName() {
        for (type in ActionType.entries.filterNot { it.configurable }) {
            assertWireFormat(ActionSpec.builtin(type), "builtin|${type.name}")
        }
    }

    @Test
    fun decodesStoredDrawerBinding() {
        assertEquals(ActionSpec(ActionType.OPEN_APP_DRAWER), ActionCodec.decode("builtin|OPEN_APP_DRAWER"))
    }

    @Test
    fun rejectsMalformedOrUnknownRecords() {
        for (raw in listOf(
            null, "", "   ", "garbage", "app|onlytwo", "shortcut|pkg|id",
            "unknown|pkg|id|", "builtin|UNKNOWN", "builtin|LOCK_SCREEN|extra",
            "app|pkg||%GG", "shortcut|pkg|%|label",
        )) {
            assertNull("Unexpectedly decoded '$raw'", ActionCodec.decode(raw))
        }
    }

    @Test
    fun rejectsMissingTargetsAndConfigurableBuiltins() {
        for (raw in listOf(
            "app||Main|Example", "shortcut||id|Example", "shortcut|pkg||",
            "builtin|LAUNCH_APP", "builtin|LAUNCH_SHORTCUT",
        )) {
            assertNull("Unexpectedly decoded '$raw'", ActionCodec.decode(raw))
        }
    }

    private fun assertWireFormat(spec: ActionSpec, expected: String) {
        val encoded = ActionCodec.encode(spec)
        assertEquals(expected, encoded)
        assertEquals(spec, ActionCodec.decode(encoded))
    }
}
