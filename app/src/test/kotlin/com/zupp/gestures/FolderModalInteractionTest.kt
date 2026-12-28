package com.zupp.gestures

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AccentPreference
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppRef
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.SystemThemeMode
import com.zupp.gestures.ui.home.FolderSheet
import com.zupp.gestures.ui.theme.ZuppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FolderModalInteractionTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: FolderModalTestActivity
    private val folder = HomeItem.Folder(itemId = "folder-1", name = "TestFolder", apps = emptyList())

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(FolderModalTestActivity::class.java).setup().get()
    }

    private fun showFolder(
        folder: HomeItem.Folder = this.folder,
        appsByKey: Map<String, AppInfo> = emptyMap(),
        allApps: List<AppInfo> = emptyList(),
        onDismiss: () -> Unit = {},
        onHomeTileClick: () -> Unit = {},
        onMoveAppToHome: (AppRef, Offset) -> Unit = { _, _ -> },
        onChangeApps: (List<AppRef>) -> Unit = {},
    ) {
        activity.setContent {
            ZuppTheme(
                appThemeMode = SystemThemeMode.DARK,
                accentPreference = AccentPreference.DEFAULT,
            ) {
                Box(Modifier.fillMaxSize()) {
                    Button(
                        onClick = onHomeTileClick,
                        modifier = Modifier.align(Alignment.BottomStart),
                    ) {
                        Text("Home tile behind")
                    }
                    FolderSheet(
                        folder = folder,
                        appsByKey = appsByKey,
                        allApps = allApps,
                        badges = emptyMap(),
                        showBadges = false,
                        themedIcons = false,
                        onOpenApp = {},
                        onLongPressApp = {},
                        onIconSwipe = { _, _ -> },
                        onMoveAppToHome = onMoveAppToHome,
                        onRename = {},
                        onChangeApps = onChangeApps,
                        onRemove = {},
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }

    @Test
    fun folderNamesTheControlForManagingMembership() {
        showFolder()

        compose.onNodeWithText("Manage apps").assertIsDisplayed()
    }

    @Test
    fun folderSheetIsACompactDialogOverVisibleHome() {
        showFolder()

        compose.onNodeWithText("Home tile behind").assertIsDisplayed()
        compose.onNodeWithText("TestFolder").assertIsDisplayed()
        compose.onNodeWithTag("workspace-folder-modal-scrim").assertIsDisplayed()
        compose.onNodeWithTag("workspace-folder-modal-card", useUnmergedTree = true).assertIsDisplayed()

        val card = compose.onNodeWithTag("workspace-folder-modal-card", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val width = card.right - card.left
        val height = card.bottom - card.top
        assertTrue("Folder modal should be narrower than the phone screen but was $width", width < 411.dp)
        assertTrue("Folder modal width should be capped but was $width", width <= 420.dp)
        assertTrue("Folder modal should be shorter than the phone screen but was $height", height < 891.dp)
        assertTrue("Folder modal height should be capped but was $height", height <= 520.dp)
    }

    @Test
    fun scrimTapDismissesAndNeverReachesUnderlyingHome() {
        var dismissals = 0
        var homeClicks = 0
        showFolder(onDismiss = { dismissals++ }, onHomeTileClick = { homeClicks++ })

        compose.onNodeWithTag("workspace-folder-modal-scrim").performTouchInput {
            click(Offset(10f, 10f))
        }
        compose.waitForIdle()

        assertEquals(1, dismissals)
        assertEquals(0, homeClicks)
    }

    @Test
    fun scrimSwipeDoesNotDismissOrReachUnderlyingHome() {
        var dismissals = 0
        var homeClicks = 0
        showFolder(onDismiss = { dismissals++ }, onHomeTileClick = { homeClicks++ })

        compose.onNodeWithTag("workspace-folder-modal-scrim").performTouchInput {
            swipe(Offset(width * 0.15f, height * 0.2f), Offset(width * 0.85f, height * 0.2f))
        }
        compose.waitForIdle()

        assertEquals(0, dismissals)
        assertEquals(0, homeClicks)
    }

    @Test
    fun touchesInsideModalDoNotDismissOrReachUnderlyingHome() {
        var dismissals = 0
        var homeClicks = 0
        showFolder(onDismiss = { dismissals++ }, onHomeTileClick = { homeClicks++ })

        compose.onNodeWithTag("workspace-folder-modal-card", useUnmergedTree = true).performTouchInput {
            click(Offset(24f, height - 24f))
        }
        compose.waitForIdle()

        assertEquals(0, dismissals)
        assertEquals(0, homeClicks)
    }

    @Test
    fun backPressDismissesFolderModal() {
        var dismissals = 0
        var homeClicks = 0
        showFolder(onDismiss = { dismissals++ }, onHomeTileClick = { homeClicks++ })

        val dialog = ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog
        compose.runOnUiThread {
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()

        assertEquals(1, dismissals)
        assertEquals(0, homeClicks)
    }

    @Test
    fun folderActionsLiveBehindOneOptionsButtonInsteadOfHeaderClutter() {
        showFolder()

        compose.onNodeWithContentDescription("Folder options").assertIsDisplayed()
        assertTrue(
            "Rename should not be a standalone header icon",
            compose.onAllNodesWithContentDescription("Rename folder").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Remove should not be a standalone header icon",
            compose.onAllNodesWithContentDescription("Remove folder").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun folderOptionsMenuExposesRenameAndRemove() {
        showFolder()

        compose.onNodeWithContentDescription("Folder options").performClick()
        compose.onNodeWithText("Rename folder").assertIsDisplayed()
        compose.onNodeWithText("Remove folder").assertIsDisplayed()
    }

    @Test
    fun folderGridWrapsAtThreeColumns() {
        val apps = (1..4).map { index ->
            AppInfo(
                packageName = "com.example.app$index",
                activityName = "Main",
                label = "App $index",
            )
        }
        showFolder(
            folder = HomeItem.Folder(
                itemId = "folder-1",
                name = "TestFolder",
                apps = apps.map { it.ref },
            ),
            appsByKey = apps.associateBy { it.key },
            allApps = apps,
        )

        val first = compose.onNodeWithText("App 1").getUnclippedBoundsInRoot()
        val fourth = compose.onNodeWithText("App 4").getUnclippedBoundsInRoot()
        assertTrue(
            "With 3 columns the 4th app should wrap below the 1st; first=$first fourth=$fourth",
            fourth.top > first.top + 20.dp,
        )
    }

    @Test
    fun draggingAppOutOfFolderMovesItHomeAndClosesFolder() {
        val app = AppInfo(
            packageName = "com.example.demo",
            activityName = "Main",
            label = "Demo",
        )
        val folderWithApp = HomeItem.Folder(
            itemId = "folder-1",
            name = "TestFolder",
            apps = listOf(app.ref),
        )
        var moved: AppRef? = null
        var movedAt: Offset? = null
        var dismissals = 0
        showFolder(
            folder = folderWithApp,
            appsByKey = mapOf(app.key to app),
            allApps = listOf(app),
            onDismiss = { dismissals++ },
            onMoveAppToHome = { ref, position ->
                moved = ref
                movedAt = position
            },
        )

        compose.onNodeWithText("Demo").performTouchInput {
            down(center)
            advanceEventTime(500)
            moveTo(Offset(-2000f, -2000f))
            up()
        }
        compose.waitForIdle()

        assertEquals(app.ref, moved)
        assertTrue("Drop position should be reported for sticky placement", movedAt != null && movedAt != Offset.Zero)
        assertEquals(1, dismissals)
    }
    @Test
    fun manageAppsNeverAddsDuplicateAppWhenFolderStateIsStale() {
        val app = AppInfo(
            packageName = "com.example.demo",
            activityName = "Main",
            label = "Demo",
        )
        val updates = mutableListOf<List<AppRef>>()
        showFolder(
            allApps = listOf(app),
            onChangeApps = { updates.add(it) },
        )

        compose.onNodeWithText("Manage apps").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Demo").performClick()
        compose.onNodeWithText("Demo").performClick()
        compose.waitForIdle()

        assertTrue("Tapping the app should emit folder updates", updates.isNotEmpty())
        updates.forEach { update ->
            assertEquals(listOf(app.ref.key), update.map { it.key })
        }
    }
    @Test
    fun draggingAppOutAndBackOverOriginalFolderStillMovesToHome() {
        val app = AppInfo(
            packageName = "com.example.demo",
            activityName = "Main",
            label = "Demo",
        )
        val folderWithApp = HomeItem.Folder(
            itemId = "folder-1",
            name = "TestFolder",
            apps = listOf(app.ref),
        )
        var moved: AppRef? = null
        var dismissals = 0
        showFolder(
            folder = folderWithApp,
            appsByKey = mapOf(app.key to app),
            allApps = listOf(app),
            onDismiss = { dismissals++ },
            onMoveAppToHome = { ref, _ -> moved = ref },
        )

        compose.onNodeWithText("Demo").performTouchInput {
            down(center)
            advanceEventTime(500)
            moveTo(Offset(-2000f, -2000f))
            moveTo(center)
            up()
        }
        compose.waitForIdle()

        assertEquals(app.ref, moved)
        assertEquals(1, dismissals)
    }
}
