package top.ntutn.sonovelreader.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.ntutn.sonovelreader.AppContainer
import top.ntutn.sonovelreader.data.EditGroupState
import top.ntutn.sonovelreader.data.ImportBatchResult
import top.ntutn.sonovelreader.data.MoveBookState
import top.ntutn.sonovelreader.data.ShelfBook
import top.ntutn.sonovelreader.data.ShelfGroup

data class LibraryUiState(
    val groups: List<ShelfGroup> = emptyList(),
    val ungroupedBooks: List<ShelfBook> = emptyList(),
    val importing: Boolean = false,
    val organizing: Boolean = false,
    val selectionMode: Boolean = false,
    val selectedBookIds: Set<String> = emptySet(),
    val deletingBookIds: List<String> = emptyList(),
    val deletingGroupId: String? = null,
    val editingGroup: EditGroupState? = null,
    val movingBook: MoveBookState? = null,
    /** 当从「移动书籍」对话框中点击「新建分组」时，记录待移动的书籍 ID 列表；分组创建完成后自动把书移入。 */
    val pendingMoveBookIds: List<String> = emptyList(),
)

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    private val mutableState = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = mutableState.asStateFlow()
    private val eventChannel = Channel<LibraryEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            container.bookRepository.observeTopLevelShelf()
                .collect { (groups, books) ->
                    val validIds = books.mapTo(HashSet()) { it.id }
                    mutableState.update { current ->
                        val pruned = current.selectedBookIds.filterTo(LinkedHashSet()) { it in validIds }
                        val stillSelecting = current.selectionMode && books.isNotEmpty()
                        current.copy(
                            groups = groups,
                            ungroupedBooks = books,
                            selectionMode = stillSelecting,
                            selectedBookIds = if (stillSelecting) pruned else emptySet(),
                        )
                    }
                }
        }
    }

    // ===== 批量选择 =====

    fun enterSelectionMode(initialBookId: String? = null) {
        mutableState.update { current ->
            if (current.organizing || current.importing || current.ungroupedBooks.isEmpty()) return@update current
            val initial = initialBookId?.takeIf { id -> current.ungroupedBooks.any { it.id == id } }
            current.copy(
                selectionMode = true,
                selectedBookIds = if (initial != null) setOf(initial) else emptySet(),
            )
        }
    }

    fun exitSelectionMode() {
        mutableState.update { it.copy(selectionMode = false, selectedBookIds = emptySet()) }
    }

    fun toggleBookSelection(bookId: String) {
        mutableState.update { current ->
            if (!current.selectionMode || current.organizing || current.importing) return@update current
            if (current.ungroupedBooks.none { it.id == bookId }) return@update current
            val next = if (bookId in current.selectedBookIds) {
                current.selectedBookIds - bookId
            } else {
                current.selectedBookIds + bookId
            }
            current.copy(selectedBookIds = next)
        }
    }

    fun toggleSelectAll() {
        mutableState.update { current ->
            if (!current.selectionMode || current.organizing || current.importing) return@update current
            val allIds = current.ungroupedBooks.mapTo(LinkedHashSet()) { it.id }
            val next = if (allIds.isNotEmpty() && current.selectedBookIds.size == allIds.size) {
                emptySet()
            } else {
                allIds
            }
            current.copy(selectedBookIds = next)
        }
    }

    fun dropBook(bookId: String, target: ShelfDropTarget) {
        if (mutableState.value.organizing || mutableState.value.importing || mutableState.value.selectionMode) return
        mutableState.update { it.copy(organizing = true) }
        viewModelScope.launch {
            val message = try {
                when (target) {
                    is ShelfDropTarget.Group -> "已移入『${container.bookRepository.dropBookIntoGroup(bookId, target.id)}』"
                    is ShelfDropTarget.Book -> "已创建『${container.bookRepository.groupTwoBooks(bookId, target.id)}』，并移入 2 本书"
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: top.ntutn.sonovelreader.data.local.ShelfChangedException) {
                error.message!!
            } catch (error: Exception) {
                "整理失败，请重试"
            } finally {
                mutableState.update { it.copy(organizing = false) }
            }
            eventChannel.send(LibraryEvent.Message(message))
        }
    }

    // ===== 导入 EPUB =====

    fun importBooks(uris: List<Uri>) {
        if (uris.isEmpty() || mutableState.value.importing) return
        viewModelScope.launch {
            mutableState.update { it.copy(importing = true, selectionMode = false, selectedBookIds = emptySet()) }
            val result = runCatching { container.bookRepository.importBooks(uris) }
                .getOrElse { error ->
                    ImportBatchResult(
                        listOf(
                            top.ntutn.sonovelreader.data.ImportItemResult.Failed(
                                displayName = "共享文件",
                                message = error.message ?: "无法读取共享文件",
                            ),
                        ),
                    )
                }
            mutableState.update { it.copy(importing = false) }
            eventChannel.send(LibraryEvent.ImportFinished(result))
        }
    }

    // ===== 删除书籍 =====

    fun requestDelete(bookId: String) {
        mutableState.update { it.copy(deletingBookIds = listOf(bookId)) }
    }

    fun requestDeleteSelected() {
        mutableState.update { current ->
            if (current.organizing || current.importing || current.selectedBookIds.isEmpty()) return@update current
            current.copy(deletingBookIds = current.selectedBookIds.toList())
        }
    }

    fun cancelDelete() {
        mutableState.update { it.copy(deletingBookIds = emptyList()) }
    }

    fun confirmDelete() {
        val current = mutableState.value
        val ids = current.deletingBookIds
        if (ids.isEmpty() || current.organizing) return
        val wasSelection = current.selectionMode
        mutableState.update { it.copy(deletingBookIds = emptyList(), organizing = true) }
        viewModelScope.launch {
            val message = try {
                val deletedCount = container.bookRepository.deleteBooks(ids)
                if (wasSelection) {
                    mutableState.update { it.copy(selectionMode = false, selectedBookIds = emptySet()) }
                }
                when {
                    deletedCount <= 0 -> "书籍不存在或已删除"
                    wasSelection || ids.size > 1 -> "已删除 ${deletedCount} 本书籍"
                    else -> "书籍已删除"
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                "删除失败，请重试"
            } finally {
                mutableState.update { it.copy(organizing = false) }
            }
            eventChannel.send(LibraryEvent.Message(message))
        }
    }

    // ===== 分组：新建 / 重命名 =====

    fun showCreateGroupDialog() =
        mutableState.update { it.copy(editingGroup = EditGroupState(null, ""), pendingMoveBookIds = emptyList()) }

    fun showRenameGroupDialog(groupId: String) = viewModelScope.launch {
        val name = container.bookRepository.getGroups()
            .find { it.id == groupId }?.name.orEmpty()
        mutableState.update { it.copy(editingGroup = EditGroupState(groupId, name)) }
    }

    fun dismissEditGroupDialog() =
        mutableState.update { it.copy(editingGroup = null, pendingMoveBookIds = emptyList()) }

    /**
     * 从「移动书籍」对话框中点击「新建分组」时调用：
     * 记住待移动的书籍，关闭移动对话框，打开新建分组对话框。
     */
    fun requestMoveToNewGroup(bookIds: List<String>) {
        if (bookIds.isEmpty()) return
        mutableState.update {
            it.copy(movingBook = null, editingGroup = EditGroupState(null, ""), pendingMoveBookIds = bookIds)
        }
    }

    fun confirmEditGroup(name: String) {
        val st = mutableState.value.editingGroup ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch { eventChannel.send(LibraryEvent.Message("分组名不能为空")) }
            return
        }
        viewModelScope.launch {
            val pendingBookIds = mutableState.value.pendingMoveBookIds
            if (st.editingId == null && pendingBookIds.isNotEmpty()) {
                mutableState.update { it.copy(organizing = true) }
                try {
                    val (_, moved) = container.bookRepository.createGroupAndMoveBooks(trimmed, pendingBookIds)
                    mutableState.update {
                        it.copy(
                            editingGroup = null,
                            pendingMoveBookIds = emptyList(),
                            selectionMode = false,
                            selectedBookIds = emptySet(),
                        )
                    }
                    eventChannel.send(
                        LibraryEvent.Message(
                            if (pendingBookIds.size > 1) "已创建『${trimmed}』并移入 ${moved} 本书"
                            else "已创建分组并移入",
                        ),
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    eventChannel.send(LibraryEvent.Message("分组名已存在"))
                } finally {
                    mutableState.update { it.copy(organizing = false) }
                }
                return@launch
            }
            runCatching {
                if (st.editingId == null) {
                    container.bookRepository.createGroup(trimmed)
                    mutableState.update { it.copy(editingGroup = null, pendingMoveBookIds = emptyList()) }
                } else {
                    container.bookRepository.renameGroup(st.editingId, trimmed)
                    mutableState.update { it.copy(editingGroup = null) }
                }
            }.onFailure {
                eventChannel.send(LibraryEvent.Message("分组名已存在"))
            }
        }
    }

    // ===== 分组：删除 =====

    fun requestDeleteGroup(groupId: String) =
        mutableState.update { it.copy(deletingGroupId = groupId) }

    fun cancelDeleteGroup() = mutableState.update { it.copy(deletingGroupId = null) }

    fun confirmDeleteGroup() = viewModelScope.launch {
        val id = mutableState.value.deletingGroupId ?: return@launch
        val bookCount = mutableState.value.groups.find { it.id == id }?.bookCount ?: 0
        container.bookRepository.deleteGroup(id)
        mutableState.update { it.copy(deletingGroupId = null) }
        eventChannel.send(
            LibraryEvent.Message(
                if (bookCount > 0) "分组已删除，组内 ${bookCount} 本书回到书架顶层"
                else "分组已删除"
            )
        )
    }

    // ===== 移动书籍到分组 =====

    fun requestMoveBook(bookId: String, bookTitle: String, currentGroupId: String?) =
        mutableState.update {
            it.copy(movingBook = MoveBookState(bookId, bookTitle, currentGroupId))
        }

    fun requestMoveSelected() {
        mutableState.update { current ->
            if (current.organizing || current.importing || current.selectedBookIds.isEmpty()) return@update current
            current.copy(
                movingBook = MoveBookState(
                    bookIds = current.selectedBookIds.toList(),
                    singleBookTitle = null,
                    currentGroupId = null,
                ),
            )
        }
    }

    fun cancelMoveBook() = mutableState.update { it.copy(movingBook = null) }

    fun confirmMoveBook(targetGroupId: String?) = viewModelScope.launch {
        val current = mutableState.value
        val mb = current.movingBook ?: return@launch
        if (current.organizing) return@launch
        val wasSelection = current.selectionMode
        val targetGroupName = current.groups.find { it.id == targetGroupId }?.name
        mutableState.update { it.copy(movingBook = null, organizing = true) }
        val message = try {
            if (targetGroupId == mb.currentGroupId) {
                if (wasSelection) {
                    mutableState.update { it.copy(selectionMode = false, selectedBookIds = emptySet()) }
                }
                "已在书架顶层"
            } else {
                val moved = container.bookRepository.moveBooksToGroup(mb.bookIds, targetGroupId)
                if (wasSelection) {
                    mutableState.update { it.copy(selectionMode = false, selectedBookIds = emptySet()) }
                }
                when {
                    targetGroupId == null && (wasSelection || mb.bookIds.size > 1) -> "已将 ${moved} 本书移回书架顶层"
                    targetGroupId == null -> "已移回书架顶层"
                    (wasSelection || mb.bookIds.size > 1) && targetGroupName != null ->
                        "已将 ${moved} 本书移入『${targetGroupName}』"
                    wasSelection || mb.bookIds.size > 1 -> "已将 ${moved} 本书移入分组"
                    else -> "已移入分组"
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IllegalStateException) {
            error.message ?: "移动失败，请重试"
        } catch (_: Exception) {
            "移动失败，请重试"
        } finally {
            mutableState.update { it.copy(organizing = false) }
        }
        eventChannel.send(LibraryEvent.Message(message))
    }
}

sealed interface LibraryEvent {
    data class ImportFinished(val result: ImportBatchResult) : LibraryEvent
    data class Message(val text: String) : LibraryEvent
    data object PopBackStack : LibraryEvent
}
