package top.ntutn.sonovelreader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ptq.mpga.ptqbookpageview.widget.PTQBookPageView
import ptq.mpga.ptqbookpageview.widget.PTQBookPageViewState
import ptq.mpga.ptqbookpageview.widget.rememberPTQBookPageViewConfig
import top.ntutn.sonovelreader.data.ReaderContent
import top.ntutn.sonovelreader.data.ReaderPageItem
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.tts.TtsSentenceLocator

private data class FlipTextSelection(val entry: ChapterPage, val range: TextRange)

@Composable
internal fun FlipReader(
    content: ReaderContent,
    settings: ReaderSettings,
    palette: ReaderPalette,
    chapterTitle: String,
    initialFraction: Float,
    fragment: String?,
    jumpToken: Int,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onToggleControls: () -> Unit,
    onProgress: (Float) -> Unit,
    onFragmentConsumed: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    previousChapter: ReaderChapterContent? = null,
    nextChapter: ReaderChapterContent? = null,
    chapterKey: String = chapterTitle,
    navigationEnabled: Boolean = true,
    activeSentence: TtsSentenceLocator? = null,
    onManualNavigation: () -> Unit = {},
    onDisplayInfo: (ReaderDisplayInfo) -> Unit = {},
    onMessage: (String) -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val haptics = LocalHapticFeedback.current
        val shareText = rememberReaderTextShareHandler(onMessage)
        val indentStyle = readerTextStyle(settings, palette.foreground, applyIndent = true)
        val noIndentStyle = readerTextStyle(settings, palette.foreground, applyIndent = false)
        val titleStyle = readerChapterTitleStyle(settings, palette.foreground)
        val padding = LocalReaderPadding.current
        val direction = LocalLayoutDirection.current
        val paddingStartPx = with(density) { padding.calculateStartPadding(direction).toPx() }
        val paddingTopPx = with(density) { padding.calculateTopPadding().toPx() }
        val widthPx = with(density) { (maxWidth - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction)).roundToPx().coerceAtLeast(1) }
        val heightPx = with(density) { (maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding()).roundToPx().coerceAtLeast(1) }
        val spacingPx = with(density) { settings.paragraphSpacingDp.dp.roundToPx() }
        val lineHeightPx = with(density) { (settings.fontSizeSp * settings.lineHeight).sp.roundToPx().coerceAtLeast(1) }
        val pages = rememberChapterPages(content, chapterTitle, settings, widthPx, heightPx, spacingPx,
            lineHeightPx, indentStyle, noIndentStyle, textMeasurer)
        val previousPages = previousChapter?.let {
            rememberChapterPages(it.content, it.title, settings, widthPx, heightPx, spacingPx,
                lineHeightPx, indentStyle, noIndentStyle, textMeasurer)
        }.orEmpty()
        val nextPages = nextChapter?.let {
            rememberChapterPages(it.content, it.title, settings, widthPx, heightPx, spacingPx,
                lineHeightPx, indentStyle, noIndentStyle, textMeasurer)
        }.orEmpty()
        val window = remember(pages, previousPages, nextPages, chapterTitle, previousChapter, nextChapter) {
            chapterPageWindow(pages, chapterTitle, previousPages, previousChapter?.title, nextPages, nextChapter?.title)
        }
        val pageOffset = if (previousPages.isEmpty()) 0 else 1
        val targetProgress = fragment?.let(content.anchors::get)?.let {
            content.progressAt(it.blockIndex, it.fractionInBlock)
        } ?: initialFraction
        val initialPage = pageOffset + pages.pageForProgress(targetProgress)
        var currentPage by remember(chapterKey, content, pages, pageOffset, window.size, jumpToken) { mutableIntStateOf(initialPage) }
        var ptqStateHolder by remember(chapterKey, content, pages, pageOffset, window.size, jumpToken) {
            mutableStateOf(
                PTQBookPageViewState(
                    pageCount = window.size,
                    currentPage = initialPage,
                )
            )
        }
        var textSelection by remember(chapterKey, content, pages, pageOffset, window.size, jumpToken) {
            mutableStateOf<FlipTextSelection?>(null)
        }

        LaunchedEffect(chapterKey, pages, jumpToken) {
            currentPage = initialPage
            if (fragment != null) onFragmentConsumed()
        }
        LaunchedEffect(chapterKey, currentPage, window, onDisplayInfo) {
            window.getOrNull(currentPage)?.let { onDisplayInfo(it.displayInfo()) }
            window.getOrNull(currentPage)?.takeIf { it.chapterOffset == 0 }?.let { onProgress(it.page.startProgress) }
        }
        LaunchedEffect(activeSentence, pages) {
            val sentence = activeSentence ?: return@LaunchedEffect
            val targetPage = pages.indexOfFirst { page ->
                page.items.filterIsInstance<ReaderPageItem.Text>().any { item ->
                    item.blockIndex == sentence.blockIndex &&
                        sentence.startOffset in item.startOffset until item.endOffset
                }
            }
            if (targetPage >= 0 && targetPage + pageOffset != currentPage) {
                currentPage = targetPage + pageOffset
                ptqStateHolder = ptqStateHolder.copy(
                    pageCount = window.size,
                    currentPage = targetPage + pageOffset,
                )
            }
        }
        LaunchedEffect(chapterKey, currentPage, pages, jumpToken) {
            textSelection = null
        }

        val handleTextLongPress by rememberUpdatedState<(Offset) -> Unit> { position ->
            if (textSelection == null) {
                val entry = window.getOrNull(currentPage)
                if (entry != null) {
                    val range = readerSelectionRangeAt(
                        entry = entry,
                        press = position,
                        textMeasurer = textMeasurer,
                        widthPx = widthPx,
                        paddingStartPx = paddingStartPx,
                        paddingTopPx = paddingTopPx,
                        spacingPx = spacingPx.toFloat(),
                        titleStyle = titleStyle,
                        indentStyle = indentStyle,
                        noIndentStyle = noIndentStyle,
                    )
                    if (range != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        textSelection = FlipTextSelection(entry, range)
                    }
                }
            }
        }

        val config by rememberPTQBookPageViewConfig(
            pageColor = palette.background,
            disabled = false,
        )

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectReaderTextLongPress { position -> handleTextLongPress(position) }
                }
            ) {
                key(chapterKey, pages, pageOffset, window.size, jumpToken) {
                    PTQBookPageView(
                        modifier = Modifier.fillMaxSize(),
                        state = ptqStateHolder,
                        pageTurnController = rememberFlipPageNavigation(),
                        config = config.copy(pageColor = palette.background, disabled = !navigationEnabled),
                    ) {
                        onTurnPageRequest { _, isNextOrPrevious, success ->
                            onManualNavigation()
                            if (!success) {
                                if (isNextOrPrevious && hasNextChapter && nextChapter == null) onNextChapter()
                                if (!isNextOrPrevious && hasPreviousChapter && previousChapter == null) onPreviousChapter()
                                return@onTurnPageRequest
                            }
                            val targetPage = currentPage + if (isNextOrPrevious) 1 else -1
                            val entry = window.getOrNull(targetPage) ?: return@onTurnPageRequest
                            currentPage = targetPage
                            ptqStateHolder = ptqStateHolder.copy(currentPage = targetPage)
                            // PTQ calls this after the curl animation has finished.
                            when (entry.chapterOffset) {
                                -1 -> onPreviousChapter()
                                1 -> onNextChapter()
                            }
                        }
                        tapBehavior { leftUp, rightDown, touchPoint ->
                            val w = rightDown.x - leftUp.x
                            when {
                                touchPoint.x < w * 0.32f -> false
                                touchPoint.x > w * 0.68f -> true
                                else -> {
                                    onToggleControls()
                                    null
                                }
                            }
                        }
                        contents { page, refresh ->
                            val entry = window.getOrNull(page) ?: window[initialPage]
                            // Observe here so device/visibility updates also invoke the texture refresh below.
                            val decoration = LocalReaderPageDecoration.current
                            Box(
                                Modifier.fillMaxSize().background(palette.background)
                            ) {
                                ReaderPageContent(
                                    entry = entry,
                                    settings = settings,
                                    palette = palette,
                                    indentStyle = indentStyle,
                                    noIndentStyle = noIndentStyle,
                                    density = density,
                                    activeSentence = activeSentence,
                                    modifier = Modifier.fillMaxSize().padding(LocalReaderPadding.current),
                                )
                                // Cached curl pages are drawn, but only the active page is accessible.
                                ReaderPageInfo(entry, accessible = page == currentPage, decoration = decoration)
                            }
                            refresh()
                        }
                    }
                }
            }
            textSelection?.let { selected ->
                FlipTextSelectionOverlay(
                    entry = selected.entry,
                    initialRange = selected.range,
                    settings = settings,
                    palette = palette,
                    indentStyle = indentStyle,
                    noIndentStyle = noIndentStyle,
                    density = density,
                    activeSentence = activeSentence,
                    onMessage = onMessage,
                    onDismiss = { textSelection = null },
                )
            }
        }
    }
}

/**
 * 仿真翻页画面是位图，无法直接命中文字。长按后覆盖一层相同的 Compose 正文页，
 * 自动选中按下的词并复用系统手选与「复制 / 全选 / 分享」菜单。
 */
@Composable
private fun FlipTextSelectionOverlay(
    entry: ChapterPage,
    initialRange: TextRange,
    settings: ReaderSettings,
    palette: ReaderPalette,
    indentStyle: TextStyle,
    noIndentStyle: TextStyle,
    density: Density,
    activeSentence: TtsSentenceLocator?,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val selectionState = rememberSelectionState()
    val shareText = rememberReaderTextShareHandler(onMessage)
    var hadSelection by remember { mutableStateOf(false) }
    LaunchedEffect(selectionState.selectedTexts) {
        if (selectionState.selectedTexts.isNotEmpty()) {
            hadSelection = true
        } else if (hadSelection) {
            onDismiss()
        }
    }
    LaunchedEffect(entry, initialRange) {
        // 等覆盖层完成首次布局与选区注册后再应用长按位置。
        withFrameNanos { }
        selectionState.select(initialRange)
    }
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(palette.background)) {
        ReaderSelectionContainer(
            state = selectionState,
            modifier = Modifier.fillMaxSize(),
            onShare = { text ->
                shareText(text)
                selectionState.clear()
            },
        ) {
            ReaderPageContent(
                entry = entry,
                settings = settings,
                palette = palette,
                indentStyle = indentStyle,
                noIndentStyle = noIndentStyle,
                density = density,
                activeSentence = activeSentence,
                modifier = Modifier.fillMaxSize().padding(LocalReaderPadding.current),
            )
        }
    }
}
