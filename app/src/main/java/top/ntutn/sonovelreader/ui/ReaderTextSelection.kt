package top.ntutn.sonovelreader.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import top.ntutn.sonovelreader.data.ReaderPageItem

internal data object ReaderShareTextMenuKey

/** 合并选区文本，跨多个文本块时以换行分隔，与 Compose 默认复制结果保持一致。 */
internal fun joinSelectedTexts(texts: List<AnnotatedString>): String =
    texts.joinToString("\n") { it.text }

/** 打开系统分享面板分享选中的正文；没有可处理应用时返回 false。 */
internal fun shareText(context: Context, text: String): Boolean {
    if (text.isEmpty()) return false
    return try {
        val chooser = Intent.createChooser(shareTextIntent(text), "分享文字")
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

internal fun shareTextIntent(text: String): Intent =
    Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)

@Composable
internal fun rememberReaderTextShareHandler(onMessage: (String) -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val currentOnMessage by rememberUpdatedState(onMessage)
    return remember(context) {
        { text ->
            if (text.isNotBlank() && !shareText(context, text)) {
                currentOnMessage("没有可用的分享应用")
            }
        }
    }
}

/**
 * 可选中文本容器：在系统默认的「复制 / 全选」菜单后追加「分享」，
 * 选中文本统一从 [SelectionState.selectedTexts] 读取，避免依赖外部剪贴板。
 */
@Composable
internal fun ReaderSelectionContainer(
    state: SelectionState,
    modifier: Modifier = Modifier,
    onShare: ((String) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val currentShare by rememberUpdatedState(onShare)
    SelectionContainer(
        state = state,
        modifier = modifier.appendTextContextMenuComponents {
            val selected = joinSelectedTexts(state.selectedTexts)
            if (selected.isNotEmpty() && currentShare != null) {
                separator()
                item(key = ReaderShareTextMenuKey, label = "分享") {
                    close()
                    currentShare?.invoke(selected)
                }
            }
        },
        content = content,
    )
}

/**
 * 根据正文页的排版参数计算长按位置对应的选区。
 *
 * [press] 以页面容器（含内边距）为坐标系；返回值是 [SelectionState.select] 使用的全局字符偏移。
 * 仅正文文本块与章节标题可选中，插图的占位文字不参与偏移累计。
 */
internal fun readerSelectionRangeAt(
    entry: ChapterPage,
    press: Offset,
    textMeasurer: TextMeasurer,
    widthPx: Int,
    paddingStartPx: Float,
    paddingTopPx: Float,
    spacingPx: Float,
    titleStyle: TextStyle,
    indentStyle: TextStyle,
    noIndentStyle: TextStyle,
): TextRange? {
    if (widthPx <= 0 || press.x < paddingStartPx || press.x > paddingStartPx + widthPx) return null
    var nextTop = paddingTopPx
    var prefix = 0
    var hasChild = false
    fun place(heightPx: Float): Float {
        if (hasChild) nextTop += spacingPx
        hasChild = true
        val top = nextTop
        nextTop += heightPx
        return top
    }
    fun measure(text: String, style: TextStyle): TextLayoutResult = textMeasurer.measure(
        text = AnnotatedString(text),
        style = style,
        overflow = TextOverflow.Clip,
        softWrap = true,
        constraints = Constraints(maxWidth = widthPx),
    )

    entry.title?.takeIf { it.isNotEmpty() }?.let { title ->
        val layout = measure(title, titleStyle)
        val height = layout.size.height.toFloat()
        val top = place(height)
        if (height > 0f && press.y >= top && press.y <= top + height) {
            val offset = layout.getOffsetForPosition(Offset(press.x - paddingStartPx, press.y - top))
            return selectionWordRange(layout, offset, prefix)
        }
        prefix += title.length
    }
    entry.page.items.forEach { item ->
        when (item) {
            is ReaderPageItem.Text -> {
                val layout = measure(item.text, if (item.startOffset == 0) indentStyle else noIndentStyle)
                val height = item.heightPx.toFloat()
                val top = place(height)
                if (height > 0f && press.y >= top && press.y <= top + height) {
                    val offset = layout.getOffsetForPosition(Offset(press.x - paddingStartPx, press.y - top))
                    return selectionWordRange(layout, offset, prefix)
                }
                prefix += item.text.length
            }
            is ReaderPageItem.Image -> place(item.heightPx.toFloat())
        }
    }
    return null
}

private fun selectionWordRange(layout: TextLayoutResult, offset: Int, prefix: Int): TextRange? {
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    val safeOffset = offset.coerceIn(0, length)
    val word = layout.getWordBoundary(safeOffset)
    val start = word.start.coerceIn(0, length)
    val end = word.end.coerceIn(0, length)
    if (start < end) return TextRange(prefix + start, prefix + end)
    // 长按落在标点或行尾时退化为选中单个字符，避免出现空选区。
    return when {
        safeOffset < length -> TextRange(prefix + safeOffset, prefix + safeOffset + 1)
        safeOffset > 0 -> TextRange(prefix + safeOffset - 1, prefix + safeOffset)
        else -> null
    }
}
