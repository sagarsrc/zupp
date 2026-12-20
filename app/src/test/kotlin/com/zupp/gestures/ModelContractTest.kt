package com.zupp.gestures

import com.zupp.gestures.core.model.ActionRequirement
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.core.model.GestureId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelContractTest {
    @Test
    fun homeScreenGesturesKeepCanonicalNamesAndOrder() {
        val names = listOf(
            "SWIPE_UP", "SWIPE_DOWN", "SWIPE_LEFT", "SWIPE_RIGHT",
            "DOUBLE_TAP", "DOUBLE_TAP_SWIPE_UP", "DOUBLE_TAP_SWIPE_DOWN",
            "TWO_FINGER_SWIPE_UP", "TWO_FINGER_SWIPE_DOWN",
            "PINCH_IN", "PINCH_OUT", "ROTATE_CLOCKWISE", "ROTATE_COUNTERCLOCKWISE",
        )
        assertEquals(13, GestureId.homeScreen.size)
        assertEquals(names, GestureId.homeScreen.map { it.name })
    }

    @Test
    fun extraInputsKeepCanonicalNamesAndOrder() {
        assertEquals(
            listOf("ICON_SWIPE_UP", "ICON_SWIPE_DOWN", "FOLDER_SWIPE", "HOME_PRESS"),
            GestureId.extraInputs.map { it.name },
        )
    }

    @Test
    fun pickerOffersEachOfTheElevenActionsExactlyOnce() {
        assertEquals(11, ActionType.entries.size)
        assertEquals(ActionType.entries.size, ActionType.pickerOrder.size)
        assertEquals(ActionType.entries.toSet(), ActionType.pickerOrder.toSet())
    }

    @Test
    fun onlyAppAndShortcutLaunchesAreConfigurable() {
        assertEquals(
            setOf(ActionType.LAUNCH_APP, ActionType.LAUNCH_SHORTCUT),
            ActionType.entries.filter { it.configurable }.toSet(),
        )
    }

    @Test
    fun onlyFourSystemActionsRequireAccessibility() {
        val expected = setOf(
            ActionType.EXPAND_NOTIFICATIONS,
            ActionType.EXPAND_QUICK_SETTINGS,
            ActionType.LOCK_SCREEN,
            ActionType.OPEN_RECENTS,
        )
        assertEquals(expected, ActionType.entries.filter { it.requirement == ActionRequirement.ACCESSIBILITY }.toSet())
    }

    @Test
    fun allGesturesAndActionsHaveTitles() {
        for (gesture in GestureId.entries) {
            assertTrue("Missing title for $gesture", gesture.title.isNotBlank())
        }
        for (type in ActionType.entries) {
            assertTrue("Missing title for $type", type.title.isNotBlank())
        }
    }
}
