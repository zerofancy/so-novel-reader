package top.ntutn.sonovelreader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File
import top.ntutn.sonovelreader.data.EditGroupState
import top.ntutn.sonovelreader.data.GroupShelfUiState
import top.ntutn.sonovelreader.data.ShelfBook
import top.ntutn.sonovelreader.data.ShelfGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupShelfScreen(
    state: GroupShelfUiState,
    groups: List<ShelfGroup>,    // 用于「移动到分组」对话框
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onRenameGroup: () -> Unit,
    onRequestDeleteGroup: () -> Unit,
    onCancelDeleteGroup: () -> Unit,
    onConfirmDeleteGroup: () -> Unit,
    onDismissEditGroup: () -> Unit,
    onConfirmEditGroup: (String) -> Unit,
    onRequestMoveBook: (bookId: String, bookTitle: String) -> Unit,
    onCancelMoveBook: () -> Unit,
    onConfirmMoveBook: (targetGroupId: String?) -> Unit,
    onRequestMoveToNewGroup: (bookIds: List<String>) -> Unit,
    onDismissCreateGroupForMove: () -> Unit = {},
    onConfirmCreateGroupForMove: (String) -> Unit = {},
    onEnterSelectionMode: (String?) -> Unit = {},
    onExitSelectionMode: () -> Unit = {},
    onToggleBookSelection: (String) -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onRequestMoveSelected: () -> Unit = {},
    onRequestDeleteSelected: () -> Unit = {},
    showRenameDialog: Boolean,
    modifier: Modifier = Modifier,
) {
    val hasDialog = state.deletingBookIds.isNotEmpty() || state.movingBook != null ||
        state.creatingGroupForMove || showRenameDialog
    BackHandler(enabled = state.selectionMode && !state.organizing && !hasDialog) {
        onExitSelectionMode()
    }
    Column(modifier.fillMaxSize()) {
        if (state.selectionMode) {
            ShelfSelectionTopBar(
                selectedCount = state.selectedBookIds.size,
                totalCount = state.books.size,
                enabled = !state.organizing,
                onClose = onExitSelectionMode,
                onToggleSelectAll = onToggleSelectAll,
            )
        } else {
            TopAppBar(
                title = {
                    Text(
                        state.groupName,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.organizing) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回书架")
                    }
                },
                actions = {
                    var menuExpanded by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, enabled = !state.organizing) {
                            Icon(Icons.Default.MoreVert, contentDescription = "分组操作")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("批量管理") },
                                enabled = state.books.isNotEmpty(),
                                onClick = {
                                    menuExpanded = false
                                    onEnterSelectionMode(null)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Checklist, contentDescription = null)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("重命名分组") },
                                onClick = {
                                    menuExpanded = false
                                    onRenameGroup()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除分组") },
                                onClick = {
                                    menuExpanded = false
                                    onRequestDeleteGroup()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                },
                            )
                        }
                    }
                },
            )
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (state.books.isEmpty()) {
                EmptyGroup()
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(SHELF_GRID_MIN_COLUMN_WIDTH),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 8.dp,
                        bottom = 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().testTag("group-shelf-grid"),
                ) {
                    items(state.books, key = ShelfBook::id) { book ->
                        GroupBookCard(
                            book = book,
                            enabled = !state.organizing,
                            selectionMode = state.selectionMode,
                            selected = book.id in state.selectedBookIds,
                            onLongPressSelect = { onEnterSelectionMode(book.id) },
                            onToggleSelect = { onToggleBookSelection(book.id) },
                            onOpenBook = onOpenBook,
                            onDeleteBook = onDeleteBook,
                            onMoveBook = { onRequestMoveBook(book.id, book.title) },
                        )
                    }
                }
            }
            if (state.organizing) {
                ShelfOrganizingOverlay()
            }
        }
        if (state.selectionMode) {
            ShelfSelectionBottomBar(
                selectedCount = state.selectedBookIds.size,
                enabled = !state.organizing,
                onMove = onRequestMoveSelected,
                onDelete = onRequestDeleteSelected,
            )
        }
    }

    // ============ 对话框 ============

    // 删除书籍（单本 / 批量）
    if (state.deletingBookIds.isNotEmpty()) {
        DeleteBooksConfirmDialog(
            bookCount = state.deletingBookIds.size,
            onConfirm = onConfirmDelete,
            onDismiss = onCancelDelete,
        )
    }

    // 重命名分组（由上层透传 LibraryUiState.editingGroup 驱动）
    if (showRenameDialog) {
        EditGroupDialog(
            state = EditGroupState(editingId = state.groupId, initialName = state.groupName),
            onDismiss = onDismissEditGroup,
            onConfirm = onConfirmEditGroup,
        )
    }

    // 移动书籍时新建分组
    if (state.creatingGroupForMove) {
        EditGroupDialog(
            state = EditGroupState(editingId = null, initialName = ""),
            onDismiss = onDismissCreateGroupForMove,
            onConfirm = onConfirmCreateGroupForMove,
        )
    }

    // 移动书籍（复用共享弹窗）
    val mb = state.movingBook
    if (mb != null) {
        BookshelfMoveBookPickerDialog(
            moveState = mb,
            groups = groups,
            onDismiss = onCancelMoveBook,
            onConfirm = onConfirmMoveBook,
            onCreateNewGroup = { onRequestMoveToNewGroup(mb.bookIds) },
        )
    }
}

// ================================================
// 空分组提示
// ================================================

@Composable
private fun EmptyGroup() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Default.Folder,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "这个分组还是空的",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "可以在书架顶层拖拽书籍，或长按多选后点击「移动到分组」。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ================================================
// 分组内的书籍卡片
// ================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupBookCard(
    book: ShelfBook,
    enabled: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onLongPressSelect: () -> Unit,
    onToggleSelect: () -> Unit,
    onOpenBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onMoveBook: () -> Unit,
) {
    Column(
        Modifier
            .testTag("group-book-${book.id}")
            .semantics {
                if (selectionMode) {
                    this.selected = selected
                } else {
                    customActions = if (!enabled) emptyList() else listOf(
                        CustomAccessibilityAction("移动到分组") { onMoveBook(); true },
                        CustomAccessibilityAction("删除书籍") { onDeleteBook(book.id); true },
                    )
                }
            }
            .fillMaxWidth()
            .shelfLongPressSelect(
                enabled = enabled && !selectionMode,
                excludedBoundsInRoot = { null },
                onLongPressRelease = onLongPressSelect,
            )
            .combinedClickable(
                enabled = enabled,
                onClick = {
                    if (selectionMode) onToggleSelect() else onOpenBook(book.id)
                },
            ),
    ) {
        Box {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(BOOK_COVER_ASPECT_RATIO)
                    .testTag("group-shelf-cover-${book.id}")
                    .then(
                        if (selectionMode && selected) {
                            Modifier.border(
                                2.5.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(BOOK_COVER_CORNER_RADIUS),
                            )
                        } else {
                            Modifier
                        },
                    ),
                shape = RoundedCornerShape(BOOK_COVER_CORNER_RADIUS),
            ) {
                if (book.coverPath != null) {
                    AsyncImage(
                        model = File(book.coverPath),
                        contentDescription = "${book.title}封面",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    GeneratedBookCover(
                        title = book.title,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            if (selectionMode) {
                BookSelectionBadge(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .testTag("group-book-check-${book.id}"),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
        )
        Text(
            book.authors,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
