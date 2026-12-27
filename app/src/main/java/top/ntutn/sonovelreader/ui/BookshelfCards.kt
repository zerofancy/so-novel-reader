package top.ntutn.sonovelreader.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File
import top.ntutn.sonovelreader.data.ShelfBook
import top.ntutn.sonovelreader.data.ShelfGroup

/** 标准书籍封面宽高比（2:3）。 */
internal const val BOOK_COVER_ASPECT_RATIO = 2f / 3f

/** 书架网格最小列宽与卡片圆角，手机竖屏默认展示约 4 列紧凑书籍封面。 */
internal val SHELF_GRID_MIN_COLUMN_WIDTH = 76.dp
internal val BOOK_COVER_CORNER_RADIUS = 8.dp

// ================================================
// 分组卡片
// ================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GroupCard(
    group: ShelfGroup,
    drag: ShelfDragState,
    enabled: Boolean,
    dimmed: Boolean = false,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cardEnabled = enabled && !dimmed
    val target = ShelfDropTarget.Group(group.id)
    LaunchedEffect(cardEnabled) { if (!cardEnabled) menuExpanded = false }
    LaunchedEffect(menuExpanded) { drag.openMenus[target] = menuExpanded }
    Column(
        Modifier.shelfDragCard(drag, ShelfDragItem(target, group.name))
            .alpha(if (dimmed) 0.45f else 1f)
            .fillMaxWidth()
            .combinedClickable(
                enabled = cardEnabled,
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            ),
    ) {
        Box {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(BOOK_COVER_ASPECT_RATIO)
                    .testTag("shelf-group-${group.id}")
                    .shelfDropCover(drag, target),
                shape = RoundedCornerShape(BOOK_COVER_CORNER_RADIUS),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        group.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            // 左上角：数量角标
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .height(18.dp),
            ) {
                Text(
                    "${group.bookCount}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            // 右上角：更多按钮
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
            ) {
                IconButton(
                    enabled = cardEnabled,
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .onGloballyPositioned { drag.menus[target] = it.boundsInRoot() }
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.surface
                                .copy(alpha = 0.78f),
                        ),
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "分组「${group.name}」的更多操作",
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名分组") },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除分组") },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Delete, contentDescription = null)
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // 名字占位：为了与书籍卡片底部的两行标题对齐，保持布局平衡
        Text(
            group.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
        )
        Text(
            "分组 · ${group.bookCount} 本",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ================================================
// "新建分组" 卡片
// ================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AddGroupCard(onClick: () -> Unit, enabled: Boolean, dimmed: Boolean = false) {
    val cardEnabled = enabled && !dimmed
    Column(
        Modifier
            .alpha(if (dimmed) 0.45f else 1f)
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, enabled = cardEnabled),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(BOOK_COVER_ASPECT_RATIO),
            shape = RoundedCornerShape(BOOK_COVER_CORNER_RADIUS),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    )
                    .padding(8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "新建分组",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "新建分组",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            " ", // 占位：保持与书籍/分组卡片相同两行高度
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

// ================================================
// 书籍卡片
// ================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookCard(
    book: ShelfBook,
    drag: ShelfDragState,
    enabled: Boolean,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onPairBook: () -> Unit,
    canPair: Boolean,
    onOpenBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onMoveBook: () -> Unit,
) {
    val target = ShelfDropTarget.Book(book.id)
    Column(
        Modifier.shelfDragCard(drag, ShelfDragItem(target, book.title, book))
            .testTag("shelf-book-${book.id}")
            .semantics {
                if (selectionMode) {
                    this.selected = selected
                } else {
                    customActions = if (!enabled) emptyList() else buildList {
                        add(CustomAccessibilityAction("移动到分组") { onMoveBook(); true })
                        if (canPair) add(CustomAccessibilityAction("与其他书籍创建分类") { onPairBook(); true })
                        add(CustomAccessibilityAction("删除书籍") { onDeleteBook(book.id); true })
                    }
                }
            }
            .fillMaxWidth()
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
                    .testTag("shelf-cover-${book.id}")
                    .shelfDropCover(drag, target)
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
                        .testTag("shelf-book-check-${book.id}"),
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
