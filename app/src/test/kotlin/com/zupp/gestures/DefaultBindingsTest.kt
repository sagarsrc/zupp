package com.zupp.gestures

import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DefaultBindingsTest {
    @Test
    fun theDocumentedGesturesAreBound() {
        val expected = mapOf(
            GestureId.SWIPE_UP to ActionType.OPEN_APP_DRAWER,
            GestureId.SWIPE_DOWN to ActionType.EXPAND_NOTIFICATIONS,
            GestureId.DOUBLE_TAP to ActionType.LOCK_SCREEN,
            GestureId.DOUBLE_TAP_SWIPE_UP to ActionType.OPEN_RECENTS,
            GestureId.DOUBLE_TAP_SWIPE_DOWN to ActionType.OPEN_ASSISTANT,
            GestureId.TWO_FINGER_SWIPE_UP to ActionType.OPEN_ZUPP_SEARCH,
            GestureId.TWO_FINGER_SWIPE_DOWN to ActionType.EXPAND_QUICK_SETTINGS,
            GestureId.PINCH_IN to ActionType.OPEN_ZUPP_SETTINGS,
            GestureId.ROTATE_CLOCKWISE to ActionType.OPEN_RECENTS,
            GestureId.ROTATE_COUNTERCLOCKWISE to ActionType.OPEN_APP_DRAWER,
        )
        val bindings: Map<GestureId, ActionSpec> = SettingsRepository.defaultBindings
        assertEquals(expected.mapValues { ActionSpec(it.value) }, bindings)
    }

    @Test
    fun defaultsNeverRequireSelectingAnAppOrShortcut() {
        for ((gesture, spec) in SettingsRepository.defaultBindings) {
            assertFalse("$gesture defaults to ${spec.type}", spec.type.configurable)
        }
    }
}
