package top.ntutn.sonovelreader.ui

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
import top.ntutn.sonovelreader.data.GroupShelfUiState
import top.ntutn.sonovelreader.data.MoveBookState

// =====================================
// 分组详情 ViewModel
// =====================================

class GroupShelfViewModel(
    private val groupId: String,
    private val groupNameInit: String,
    private val container: AppContainer,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        GroupShelfUiState(groupId = groupId, groupName = groupNameInit)
    )
    val state: StateFlow<GroupShelfUiState> = mutableState.asStateFlow()

    private val eventChannel = Channel<LibraryEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()
    private var groupNamesById: Map<String, String> = emptyMap()

    init {
        viewModelScope.launch {
            container.bookRepository.observeGroupShelf(groupId).collect { books ->
                val validIds = books.mapTo(HashSet()) { it.id }
                mutableState.update { current ->
                    val pruned = current.selectedBookIds.filterTo(LinkedHashSet()) { it in validIds }
                    val stillSelecting = current.selectionMode && books.isNotEmpty()
                    current.copy(
                        books = books,
                        selectionMode = stillSelecting,
                        selectedBookIds = if (stillSelecting) pruned else emptySet(),
                    )
                }
            }
        }
        viewModelScope.launch {
            container.bookRepository.observeGroups().collect { groups ->
                groupNamesById = groups.associate { it.id to it.name }
                // 如果分组被重命名，也要同步更新 groupName
                val current = groups.find { it.id == groupId }
                if (current == null) {
                    // 分组被删掉了，通知上层回退
                    eventChannel.send(LibraryEvent.PopBackStack)
                } else {
                    mutableState.update {
                        if (it.groupName != current.name) it.copy(groupName = current.name)
                        else it
                    }
                }
            }
        }
    }

    // ===== 批量选择 =====

    fun enterSelectionMode(initialBookId: String? = null) {
        mutableState.update { current ->
            if (current.organizing || current.books.isEmpty()) return@update current
            val initial = initialBookId?.takeIf { id -> current.books.any { it.id == id } }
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
            if (!current.selectionMode || current.organizing) return@update current
            if (current.books.none { it.id == bookId }) return@update current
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
            if (!current.selectionMode || current.organizing) return@update current
            val allIds = current.books.mapTo(LinkedHashSet()) { it.id }
            val next = if (allIds.isNotEmpty() && current.selectedBookIds.size == allIds.size) {
                emptySet()
            } else {
                allIds
            }
            current.copy(selectedBookIds = next)
        }
    }

    // ===== 管理分组（从详情页顶栏也能重命名/删除）=====

    suspend fun getCurrentGroupName(): String? =
        container.bookRepository.getGroups().find { it.id == groupId }?.name

    fun requestDelete(bookId: String) = mutableState.update { it.copy(deletingBookIds = listOf(bookId)) }

    fun requestDeleteSelected() {
        mutableState.update { current ->
            if (current.organizing || current.selectedBookIds.isEmpty()) return@update current
            current.copy(deletingBookIds = current.selectedBookIds.toList())
        }
    }

    fun cancelDelete() = mutableState.update { it.copy(deletingBookIds = emptyList()) }

    fun confirmDelete() = viewModelScope.launch {
        val current = mutableState.value
        val ids = current.deletingBookIds
        if (ids.isEmpty() || current.organizing) return@launch
        val wasSelection = current.selectionMode
        mutableState.update { it.copy(deletingBookIds = emptyList(), organizing = true) }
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

    fun requestMoveBook(bookId: String, bookTitle: String) =
        mutableState.update {
            it.copy(movingBook = MoveBookState(bookId, bookTitle, groupId))
        }

    fun requestMoveSelected() {
        mutableState.update { current ->
            if (current.organizing || current.selectedBookIds.isEmpty()) return@update current
            current.copy(
                movingBook = MoveBookState(
                    bookIds = current.selectedBookIds.toList(),
                    singleBookTitle = null,
                    currentGroupId = groupId,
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
        val targetGroupName = targetGroupId?.let { groupNamesById[it] }
        mutableState.update { it.copy(movingBook = null, organizing = true) }
        val message = try {
            if (targetGroupId == groupId) {
                if (wasSelection) {
                    mutableState.update { it.copy(selectionMode = false, selectedBookIds = emptySet()) }
                }
                "已保留在当前分组"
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
                    else -> "已移动"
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

    fun requestMoveToNewGroup(bookIds: List<String>) {
        if (bookIds.isEmpty()) return
        mutableState.update {
            it.copy(movingBook = null, creatingGroupForMove = true, pendingMoveBookIds = bookIds)
        }
    }

    fun dismissCreateGroupForMove() {
        mutableState.update { it.copy(creatingGroupForMove = false, pendingMoveBookIds = emptyList()) }
    }

    fun confirmCreateGroupForMove(name: String) = viewModelScope.launch {
        val current = mutableState.value
        val pendingIds = current.pendingMoveBookIds
        if (!current.creatingGroupForMove || pendingIds.isEmpty() || current.organizing) return@launch
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            eventChannel.send(LibraryEvent.Message("分组名不能为空"))
            return@launch
        }
        val wasSelection = current.selectionMode
        mutableState.update { it.copy(organizing = true) }
        try {
            val (_, moved) = container.bookRepository.createGroupAndMoveBooks(trimmed, pendingIds)
            mutableState.update {
                it.copy(
                    creatingGroupForMove = false,
                    pendingMoveBookIds = emptyList(),
                    selectionMode = false,
                    selectedBookIds = emptySet(),
                )
            }
            eventChannel.send(
                LibraryEvent.Message(
                    if (wasSelection || pendingIds.size > 1) "已创建『${trimmed}』并移入 ${moved} 本书"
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
    }
}
