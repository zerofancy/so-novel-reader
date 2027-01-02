package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import top.ntutn.sonovelreader.data.ReaderPageItem
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.tts.TtsSentenceLocator

/**
 * 分页与仿真翻页共用的单页正文排版。
 * 渲染顺序（标题、文本块、插图）同时决定文字选区的全局偏移顺序。
 */
@Composable
internal fun ReaderPageContent(
    entry: ChapterPage,
    settings: ReaderSettings,
    palette: ReaderPalette,
    indentStyle: TextStyle,
    noIndentStyle: TextStyle,
    density: Density,
    activeSentence: TtsSentenceLocator?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp)) {
        val title = entry.title?.takeIf { it.isNotEmpty() }
        if (title != null) {
            Text(
                text = title,
                style = readerChapterTitleStyle(settings, palette.foreground),
                color = palette.foreground,
            )
        }
        entry.page.items.forEach { item ->
            when (item) {
                is ReaderPageItem.Text -> {
                    val activeRange = activeRangeInSlice(activeSentence.takeIf { entry.chapterOffset == 0 }, item)
                    Text(
                        text = highlightedText(item.text, activeRange, palette),
                        style = if (item.startOffset == 0) indentStyle else noIndentStyle,
                        color = palette.foreground,
                        modifier = Modifier.height(with(density) { item.heightPx.toDp() })
                            .semantics { selected = activeRange != null },
                    )
                }
                is ReaderPageItem.Image -> ReaderImage(
                    image = item.block,
                    palette = palette,
                    height = with(density) { item.heightPx.toDp() },
                )
            }
        }
    }
}
