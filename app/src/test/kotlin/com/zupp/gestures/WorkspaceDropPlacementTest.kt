package com.zupp.gestures

import com.zupp.gestures.data.AppRef
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.HomePage
import com.zupp.gestures.data.WORKSPACE_CELLS
import com.zupp.gestures.data.WorkspaceRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspaceDropPlacementTest {
    @Test
    fun droppedFolderAppLandsInTheExactRequestedHomeCell() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val ref = AppRef("com.example.drop", "Main")
        val remaining = AppRef("com.example.remaining", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Folder(itemId = "folder-1", name = "Folder", apps = listOf(ref, remaining))
        cells[5] = HomeItem.App(AppRef("com.example.other", "Main"))
        repository.setPages(listOf(HomePage("page-a", cells)))

        val moved = repository.moveFolderAppToHomeCell(
            folderId = "folder-1",
            ref = ref,
            pageId = "page-a",
            cellIndex = 10,
        )

        assertTrue(moved)
        val page = repository.state.value.pages.first()
        assertEquals(HomeItem.App(ref), page.cells[10])
        assertEquals(null, page.cells[1])
        assertEquals(HomeItem.App(remaining), page.cells[0])
    }

    @Test
    fun drawerDropLandsInTheRequestedEmptyCell() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val ref = AppRef("com.example.drawer", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.App(AppRef("com.example.first", "Main"))
        repository.setPages(listOf(HomePage("page-a", cells)))

        val placedPage = repository.addAppToHomeCell(ref, "page-a", 6)

        assertEquals(0, placedPage)
        val page = repository.state.value.pages.first()
        assertEquals(HomeItem.App(ref), page.cells[6])
        assertEquals(null, page.cells[1])
    }

    @Test
    fun drawerDropOnOccupiedCellFallsBackToNearestFreeAndRejectsDuplicates() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val ref = AppRef("com.example.drawer", "Main")
        val occupied = AppRef("com.example.busy", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.App(occupied)
        repository.setPages(listOf(HomePage("page-a", cells)))

        val first = repository.addAppToHomeCell(ref, "page-a", 0)
        assertEquals(0, first)
        val page = repository.state.value.pages.first()
        // Nearest free cell to index 0 is index 1 (index 4 is also adjacent-ish but higher).
        assertEquals(HomeItem.App(ref), page.cells[1])
        assertEquals(HomeItem.App(occupied), page.cells[0])

        assertEquals(-1, repository.addAppToHomeCell(ref, "page-a", 2))
    }

    @Test
    fun singleAppAndEmptyFoldersAreNormalizedAway() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val solo = AppRef("com.example.solo", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Folder(itemId = "folder-solo", name = "Solo", apps = listOf(solo))
        cells[1] = HomeItem.Folder(itemId = "folder-empty", name = "Empty", apps = emptyList())
        repository.setPages(listOf(HomePage("page-a", cells)))

        val page = repository.state.value.pages.first()
        assertEquals(HomeItem.App(solo), page.cells[0])
        assertEquals(null, page.cells[1])
    }

    @Test
    fun addingTheSameAppToFolderTwiceKeepsOneCopy() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val ref = AppRef("com.example.dup", "Main")
        val other = AppRef("com.example.other", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Folder(itemId = "folder-1", name = "Folder", apps = listOf(ref, other))
        repository.setPages(listOf(HomePage("page-a", cells)))

        assertEquals(false, repository.addAppToFolder("folder-1", ref))
        val folder = repository.state.value.pages.first().cells[0] as HomeItem.Folder
        assertEquals(listOf(ref, other), folder.apps)
    }

    @Test
    fun folderContentsAreDeduplicatedOnSetAndDecode() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("zupp_prefs", 0).edit().clear().commit()
        val repository = WorkspaceRepository.get(context)
        val ref = AppRef("com.example.dup", "Main")
        val other = AppRef("com.example.other", "Main")
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        cells[0] = HomeItem.Folder(itemId = "folder-1", name = "Folder", apps = listOf(ref, other))
        repository.setPages(listOf(HomePage("page-a", cells)))

        assertTrue(repository.setFolderApps("folder-1", listOf(ref, ref, other)))
        var folder = repository.state.value.pages.first().cells[0] as HomeItem.Folder
        assertEquals(listOf(ref, other), folder.apps)

        repository.setPages(
            listOf(
                HomePage(
                    "page-a",
                    cells.mapIndexed { index, cell ->
                        if (index == 0) {
                            HomeItem.Folder(itemId = "folder-1", name = "Folder", apps = listOf(ref, ref, other))
                        } else {
                            cell
                        }
                    },
                ),
            ),
        )
        folder = repository.state.value.pages.first().cells[0] as HomeItem.Folder
        assertEquals(listOf(ref, other), folder.apps)
    }
}
