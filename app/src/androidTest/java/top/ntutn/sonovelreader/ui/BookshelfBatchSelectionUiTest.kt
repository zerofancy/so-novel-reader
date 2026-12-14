package top.ntutn.sonovelreader.ui

import android.app.Application
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import io.documentnode.epub4j.domain.Book
import io.documentnode.epub4j.domain.Resource
import io.documentnode.epub4j.epub.EpubWriter
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.ntutn.sonovelreader.AppContainer
import top.ntutn.sonovelreader.data.GroupShelfUiState
import top.ntutn.sonovelreader.data.ShelfBook
import top.ntutn.sonovelreader.data.ShelfGroup

class BookshelfBatchSelectionUiTest {
    @get:Rule val rule = createComposeRule()

    private val sampleBooks = listOf("a", "b", "c").map {
        ShelfBook(it, "书籍 $it", "作者", null, null, null, 1)
    }
    private val sampleGroups = listOf(ShelfGroup("g1", "科幻", 0))

    @Test
    fun longPressReleaseEntersSelectionAndSupportsMultiSelectToggleAndBack() {
        var opened: String? = null
        var openedGroup: String? = null
        rule.setContent {
            var state by remember {
                mutableStateOf(LibraryUiState(groups = sampleGroups, ungroupedBooks = sampleBooks))
            }
            MaterialTheme {
                BookshelfScreen(
                    state = state,
                    onImport = {},
                    onOpenBook = { opened = it },
                    onDeleteBook = {},
                    onConfirmDelete = {},
                    onCancelDelete = {},
                    onOpenGroup = { openedGroup = it.id },
                    onCreateGroup = {},
                    onRenameGroup = {},
                    onRequestDeleteGroup = {},
                    onCancelDeleteGroup = {},
                    onConfirmDeleteGroup = {},
                    onDismissEditGroup = {},
                    onConfirmEditGroup = {},
                    onRequestMoveBook = { _, _, _ -> },
                    onCancelMoveBook = {},
                    onConfirmMoveBook = {},
                    onRequestMoveToNewGroup = {},
                    onDropBook = { _, _ -> },
                    onEnterSelectionMode = { id ->
                        state = state.copy(selectionMode = true, selectedBookIds = setOfNotNull(id))
                    },
                    onExitSelectionMode = {
                        state = state.copy(selectionMode = false, selectedBookIds = emptySet())
                    },
                    onToggleBookSelection = { id ->
                        val next = if (id in state.selectedBookIds) state.selectedBookIds - id else state.selectedBookIds + id
                        state = state.copy(selectedBookIds = next)
                    },
                    onToggleSelectAll = {
                        val all = state.ungroupedBooks.map { it.id }.toSet()
                        state = state.copy(selectedBookIds = if (state.selectedBookIds == all) emptySet() else all)
                    },
                )
            }
        }

        // 长按并松手进入编辑模式，初始选中 a
        rule.onNodeWithTag("shelf-book-a").performTouchInput { longClick() }
        rule.onNodeWithTag("shelf-selection-top-bar").assertIsDisplayed()
        rule.onNodeWithText("已选 1 本").assertIsDisplayed()
        rule.onNodeWithTag("shelf-book-a").assertIsSelected()
        rule.onNodeWithTag("shelf-book-b").assertIsNotSelected()
        rule.onNodeWithTag("shelf-batch-move").assertIsEnabled()
        rule.onNodeWithTag("shelf-batch-delete").assertIsEnabled()

        // 点击 b 累加选中；点击分组卡片应被禁用
        rule.onNodeWithTag("shelf-book-b").performClick()
        rule.onNodeWithText("已选 2 本").assertIsDisplayed()
        rule.onNodeWithTag("shelf-book-b").assertIsSelected()
        rule.onNodeWithTag("shelf-group-g1", useUnmergedTree = true).performClick()
        assertNull(opened)
        assertNull(openedGroup)

        // 全选 / 取消全选（取消到 0 本仍留在编辑态且按钮禁用）
        rule.onNodeWithTag("shelf-selection-select-all").performClick()
        rule.onNodeWithText("已选 3 本").assertIsDisplayed()
        rule.onNodeWithText("取消全选").assertIsDisplayed()
        rule.onNodeWithTag("shelf-selection-select-all").performClick()
        rule.onNodeWithText("已选 0 本").assertIsDisplayed()
        rule.onNodeWithTag("shelf-batch-move").assertIsNotEnabled()
        rule.onNodeWithTag("shelf-batch-delete").assertIsNotEnabled()

        // 返回键退出编辑态
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNodeWithTag("shelf-selection-top-bar").assertDoesNotExist()
        rule.onNodeWithTag("shelf-book-a").performClick()
        assertEquals("a", opened)
    }

    @Test
    fun batchMoveAndDeleteThroughLibraryViewModel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val container = AppContainer(app)
        val stamp = System.nanoTime()
        val files = (1..3).map { index ->
            File(app.cacheDir, "batch-$stamp-$index.epub").also { file ->
                val book = Book().apply {
                    metadata.addTitle("批量测试 $stamp-$index")
                    addSection(
                        "章节",
                        Resource("<html><body><p>批量测试 $stamp $index</p></body></html>".toByteArray(), "chapter.xhtml"),
                    )
                }
                file.outputStream().use { EpubWriter().write(book, it) }
            }
        }
        val ids = runBlocking { container.bookRepository.importBooks(files.map { Uri.fromFile(it) }).successfulBookIds }
        val targetGroupName = "批量分组-$stamp"
        val targetGroupId = runBlocking { container.bookRepository.createGroup(targetGroupName) }
        val store = ViewModelStore()
        lateinit var vm: LibraryViewModel
        try {
            assertEquals(3, ids.size)
            rule.runOnIdle {
                vm = LibraryViewModel(container)
                store.put("library", vm)
            }
            rule.waitUntil(5000) { vm.state.value.ungroupedBooks.count { it.id in ids } == 3 }
            rule.setContent {
                val state by vm.state.collectAsState()
                MaterialTheme {
                    BookshelfScreen(
                        state = state,
                        onImport = {},
                        onOpenBook = {},
                        onDeleteBook = vm::requestDelete,
                        onConfirmDelete = vm::confirmDelete,
                        onCancelDelete = vm::cancelDelete,
                        onOpenGroup = {},
                        onCreateGroup = vm::showCreateGroupDialog,
                        onRenameGroup = vm::showRenameGroupDialog,
                        onRequestDeleteGroup = vm::requestDeleteGroup,
                        onCancelDeleteGroup = vm::cancelDeleteGroup,
                        onConfirmDeleteGroup = vm::confirmDeleteGroup,
                        onDismissEditGroup = vm::dismissEditGroupDialog,
                        onConfirmEditGroup = vm::confirmEditGroup,
                        onRequestMoveBook = vm::requestMoveBook,
                        onCancelMoveBook = vm::cancelMoveBook,
                        onConfirmMoveBook = vm::confirmMoveBook,
                        onRequestMoveToNewGroup = vm::requestMoveToNewGroup,
                        onDropBook = vm::dropBook,
                        onEnterSelectionMode = vm::enterSelectionMode,
                        onExitSelectionMode = vm::exitSelectionMode,
                        onToggleBookSelection = vm::toggleBookSelection,
                        onToggleSelectAll = vm::toggleSelectAll,
                        onRequestMoveSelected = vm::requestMoveSelected,
                        onRequestDeleteSelected = vm::requestDeleteSelected,
                    )
                }
            }

            // 长按松手选中第 1 本，再点选第 2 本，批量移动到目标分组
            rule.onNodeWithTag("shelf-book-${ids[0]}").performTouchInput { longClick() }
            rule.onNodeWithTag("shelf-book-${ids[1]}").performClick()
            rule.onNodeWithTag("shelf-batch-move").performClick()
            rule.onNodeWithText("移动 2 本书到…").assertIsDisplayed()
            rule.onAllNodesWithText(targetGroupName).onLast().performClick()
            rule.waitUntil(5000) {
                !vm.state.value.organizing && !vm.state.value.selectionMode &&
                    vm.state.value.ungroupedBooks.none { it.id == ids[0] || it.id == ids[1] }
            }
            val groupBookIds = runBlocking {
                container.bookRepository.observeGroupShelf(targetGroupId).first().map { it.id }.toSet()
            }
            assertEquals(setOf(ids[0], ids[1]), groupBookIds)

            // 长按松手选中第 3 本，执行批量删除
            rule.onNodeWithTag("shelf-book-${ids[2]}").performTouchInput { longClick() }
            rule.onNodeWithTag("shelf-batch-delete").performClick()
            rule.onAllNodesWithText("删除").onLast().performClick()
            rule.waitUntil(5000) {
                !vm.state.value.organizing && !vm.state.value.selectionMode &&
                    vm.state.value.ungroupedBooks.none { it.id == ids[2] }
            }
            assertFalse(vm.state.value.ungroupedBooks.any { it.id == ids[2] })
        } finally {
            rule.runOnIdle { store.clear() }
            runBlocking {
                ids.forEach { container.bookRepository.deleteBook(it) }
                container.bookRepository.deleteGroup(targetGroupId)
            }
            files.forEach { it.delete() }
        }
    }

    @Test
    fun groupShelfLongPressEntersSelectionAndSupportsMoveToNewGroup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val container = AppContainer(app)
        val stamp = System.nanoTime()
        val files = (1..2).map { index ->
            File(app.cacheDir, "group-batch-$stamp-$index.epub").also { file ->
                val book = Book().apply {
                    metadata.addTitle("组内批量 $stamp-$index")
                    addSection(
                        "章节",
                        Resource("<html><body><p>组内批量 $stamp $index</p></body></html>".toByteArray(), "chapter.xhtml"),
                    )
                }
                file.outputStream().use { EpubWriter().write(book, it) }
            }
        }
        val ids = runBlocking { container.bookRepository.importBooks(files.map { Uri.fromFile(it) }).successfulBookIds }
        val sourceGroupId = runBlocking { container.bookRepository.createGroup("源分组-$stamp") }
        runBlocking { container.bookRepository.moveBooksToGroup(ids, sourceGroupId) }
        val newGroupName = "新分组-$stamp"
        val store = ViewModelStore()
        lateinit var groupVm: GroupShelfViewModel
        var createdGroupId: String? = null
        try {
            rule.runOnIdle {
                groupVm = GroupShelfViewModel(sourceGroupId, "源分组-$stamp", container)
                store.put("group", groupVm)
            }
            rule.waitUntil(5000) { groupVm.state.value.books.size == 2 }
            rule.setContent {
                val state by groupVm.state.collectAsState()
                val groups by container.bookRepository.observeGroups().collectAsState(initial = emptyList())
                MaterialTheme {
                    GroupShelfScreen(
                        state = state,
                        groups = groups,
                        onBack = {},
                        onOpenBook = {},
                        onDeleteBook = groupVm::requestDelete,
                        onConfirmDelete = groupVm::confirmDelete,
                        onCancelDelete = groupVm::cancelDelete,
                        onRenameGroup = {},
                        onRequestDeleteGroup = {},
                        onCancelDeleteGroup = {},
                        onConfirmDeleteGroup = {},
                        onDismissEditGroup = {},
                        onConfirmEditGroup = {},
                        onRequestMoveBook = groupVm::requestMoveBook,
                        onCancelMoveBook = groupVm::cancelMoveBook,
                        onConfirmMoveBook = groupVm::confirmMoveBook,
                        onRequestMoveToNewGroup = groupVm::requestMoveToNewGroup,
                        onDismissCreateGroupForMove = groupVm::dismissCreateGroupForMove,
                        onConfirmCreateGroupForMove = groupVm::confirmCreateGroupForMove,
                        onEnterSelectionMode = groupVm::enterSelectionMode,
                        onExitSelectionMode = groupVm::exitSelectionMode,
                        onToggleBookSelection = groupVm::toggleBookSelection,
                        onToggleSelectAll = groupVm::toggleSelectAll,
                        onRequestMoveSelected = groupVm::requestMoveSelected,
                        onRequestDeleteSelected = groupVm::requestDeleteSelected,
                        showRenameDialog = false,
                    )
                }
            }

            rule.onNodeWithTag("group-book-${ids[0]}").performTouchInput { longClick() }
            rule.onNodeWithText("已选 1 本").assertIsDisplayed()
            rule.onNodeWithTag("group-book-${ids[1]}").performClick()
            rule.onNodeWithText("已选 2 本").assertIsDisplayed()
            rule.onNodeWithTag("shelf-batch-move").performClick()
            rule.onNodeWithText("新建分组").performClick()
            rule.onNodeWithText("分组名").performTextInput(newGroupName)
            rule.onNodeWithText("确定").performClick()

            rule.waitUntil(5000) { !groupVm.state.value.organizing && groupVm.state.value.books.isEmpty() }
            assertFalse(groupVm.state.value.selectionMode)
            val created = runBlocking { container.bookRepository.getGroups().find { it.name == newGroupName } }
            createdGroupId = created?.id
            assertTrue(created != null)
            val movedIds = runBlocking {
                container.bookRepository.observeGroupShelf(created!!.id).first().map { it.id }.toSet()
            }
            assertEquals(ids.toSet(), movedIds)
        } finally {
            rule.runOnIdle { store.clear() }
            runBlocking {
                ids.forEach { container.bookRepository.deleteBook(it) }
                container.bookRepository.deleteGroup(sourceGroupId)
                createdGroupId?.let { container.bookRepository.deleteGroup(it) }
            }
            files.forEach { it.delete() }
        }
    }
}
