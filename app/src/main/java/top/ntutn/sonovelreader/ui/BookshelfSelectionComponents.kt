package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShelfSelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    enabled: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
) {
    val allSelected = totalCount > 0 && selectedCount == totalCount
    TopAppBar(
        modifier = Modifier.testTag("shelf-selection-top-bar"),
        navigationIcon = {
            IconButton(
                onClick = onClose,
                enabled = enabled,
                modifier = Modifier.testTag("shelf-selection-close"),
            ) {
                Icon(Icons.Default.Close, contentDescription = "退出编辑")
            }
        },
        title = {
            Text(
                "已选 $selectedCount 本",
                fontWeight = FontWeight.SemiBold,
            )
        },
        actions = {
            if (totalCount > 0) {
                TextButton(
                    onClick = onToggleSelectAll,
                    enabled = enabled,
                    modifier = Modifier.testTag("shelf-selection-select-all"),
                ) {
                    Text(if (allSelected) "取消全选" else "全选")
                }
            }
        },
    )
}

@Composable
internal fun ShelfSelectionBottomBar(
    selectedCount: Int,
    enabled: Boolean,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionEnabled = enabled && selectedCount > 0
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shelf-selection-bottom-bar"),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onMove,
                enabled = actionEnabled,
                modifier = Modifier
                    .weight(1f)
                    .testTag("shelf-batch-move"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.DriveFileMove,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("移动到分组")
            }
            FilledTonalButton(
                onClick = onDelete,
                enabled = actionEnabled,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("shelf-batch-delete"),
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("删除")
            }
        }
    }
}

@Composable
internal fun BookSelectionBadge(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(containerColor)
            .border(width = 2.dp, color = borderColor, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "已选中",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun DeleteBooksConfirmDialog(
    bookCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isBatch = bookCount > 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBatch) "删除 ${bookCount} 本书籍？" else "删除书籍？") },
        text = {
            Text(
                if (isBatch) {
                    "所选 ${bookCount} 本书的文件、阅读进度和书签都会从本机删除，此操作无法撤销。"
                } else {
                    "书籍文件和阅读进度都会从本机删除，此操作无法撤销。"
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text("删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
    )
}

@Composable
internal fun ShelfOrganizingOverlay() {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = .12f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(12.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("正在整理…")
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitStationaryLongPress(
    down: PointerInputChange,
): PointerInputChange? {
    var latest = down
    val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.size != 1) return@withTimeoutOrNull true
            val change = event.changes.single()
            if (change.id != down.id || !change.pressed || change.isConsumed ||
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            ) {
                return@withTimeoutOrNull true
            }
            latest = change
            if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) {
                return@withTimeoutOrNull true
            }
        }
    }
    return if (interrupted == null) latest else null
}

/**
 * 长按并松手触发回调：
 * - 按住达到系统长按时长后触发震动并轻微缩放反馈；
 * - 若松手前未移动超过 touchSlop 且未出现多指或取消，则在松手时触发 [onLongPressRelease]；
 * - 消费后续事件以避免松手触发点击。
 */
@Composable
internal fun Modifier.shelfLongPressSelect(
    enabled: Boolean,
    excludedBoundsInRoot: () -> Rect?,
    onLongPressRelease: () -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentExcluded by rememberUpdatedState(excludedBoundsInRoot)
    val currentOnRelease by rememberUpdatedState(onLongPressRelease)
    var originInRoot by remember { mutableStateOf(Offset.Zero) }
    var holding by remember { mutableStateOf(false) }

    return this
        .onGloballyPositioned { originInRoot = it.positionInRoot() }
        .graphicsLayer {
            val scale = if (holding) 0.96f else 1f
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled) return@awaitEachGesture
                val downInRoot = down.position + originInRoot
                if (currentExcluded()?.contains(downInRoot) == true) return@awaitEachGesture
                val pressed = awaitStationaryLongPress(down) ?: return@awaitEachGesture
                if (!currentEnabled) return@awaitEachGesture
                holding = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                var cancelled = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1 ||
                            event.changes.any { it.id != down.id && it.pressed }
                        ) {
                            cancelled = true
                        }
                        val change = event.changes.find { it.id == down.id }
                        if (change != null &&
                            (change.position - pressed.position).getDistance() > viewConfiguration.touchSlop
                        ) {
                            cancelled = true
                        }
                        if (event.changes.any { it.isConsumed }) {
                            cancelled = true
                        }
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) {
                            if (!cancelled && currentEnabled) {
                                currentOnRelease()
                            }
                            break
                        }
                    }
                } finally {
                    holding = false
                }
            }
        }
}
