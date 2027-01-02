package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.ntutn.sonovelreader.data.ReaderBlock
import top.ntutn.sonovelreader.data.ReaderContent
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReadingMode

class ReaderTextSelectionUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val palette = ReaderPalette(
        background = Color.White,
        foreground = Color.Black,
        muted = Color.Gray,
        placeholder = Color.LightGray,
    )

    @Test
    fun selectionContainerAppendsShareActionAndSharesSelectedText() {
        val provider = RecordingToolbarProvider()
        var shared: String? = null
        rule.setContent {
            SelectionToolbar(provider) {
                ReaderSelectionContainer(
                    state = rememberSelectionState(),
                    modifier = Modifier.fillMaxSize(),
                    onShare = { shared = it },
                ) {
                    Text("天地玄黄宇宙洪荒", Modifier.testTag("selectable-text"))
                }
            }
        }

        rule.onNodeWithTag("selectable-text").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { provider.labels().contains("分享") }
        assertTrue(provider.labels().contains("复制"))
        provider.shareItem()?.onClick?.invoke(NoOpSession)
        rule.runOnIdle {
            val text = shared
            assertNotNull(text)
            assertTrue(text!!.isNotEmpty())
            assertTrue("天地玄黄宇宙洪荒".contains(text))
        }
    }

    @Test
    fun tapStillReachesParentGestureAroundSelectionContainer() {
        var taps = 0
        rule.setContent {
            Box(
                Modifier.fillMaxSize().testTag("tap-area").pointerInput(Unit) {
                    detectTapGestures { taps++ }
                },
            ) {
                ReaderSelectionContainer(state = rememberSelectionState()) {
                    LazyColumn(Modifier.fillMaxSize()) {
                        item { Text("原生纵向正文") }
                        item { Text("缺失插图") }
                    }
                }
            }
        }
        rule.onNodeWithTag("tap-area").performTouchInput { click(center) }
        rule.runOnIdle { assertEquals(1, taps) }
    }

    @Test
    fun verticalReaderLongPressSelectsTextWithoutTogglingControls() {
        val provider = RecordingToolbarProvider()
        var toggles = 0
        rule.setContent {
            SelectionToolbar(provider) {
                VerticalReader(
                    content = ReaderContent(listOf(ReaderBlock.Text("滚动模式长按选中这段正文"))),
                    settings = ReaderSettings(),
                    palette = palette,
                    chapterTitle = "测试章节",
                    initialFraction = 0f,
                    fragment = null,
                    jumpToken = 0,
                    hasPreviousChapter = false,
                    hasNextChapter = false,
                    onToggleControls = { toggles++ },
                    onProgress = {},
                    onFragmentConsumed = {},
                    onPreviousChapter = {},
                    onNextChapter = {},
                )
            }
        }

        rule.onNodeWithText("滚动模式长按选中这段正文").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { provider.labels().contains("分享") }
        rule.runOnIdle { assertEquals(0, toggles) }
    }

    @Test
    fun pagedReaderLongPressSelectsTextWithoutTurningPageOrTogglingControls() {
        val provider = RecordingToolbarProvider()
        var toggles = 0
        var chapterTurns = 0
        rule.setContent {
            SelectionToolbar(provider) {
                PagedReader(
                    content = ReaderContent(listOf(ReaderBlock.Text("分页模式长按选中这段正文"))),
                    settings = ReaderSettings(readingMode = ReadingMode.PAGED),
                    palette = palette,
                    chapterTitle = "测试章节",
                    initialFraction = 0f,
                    fragment = null,
                    jumpToken = 0,
                    hasPreviousChapter = false,
                    hasNextChapter = true,
                    onToggleControls = { toggles++ },
                    onProgress = {},
                    onFragmentConsumed = {},
                    onPreviousChapter = { chapterTurns++ },
                    onNextChapter = { chapterTurns++ },
                )
            }
        }

        rule.onNodeWithText("分页模式长按选中这段正文").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { provider.labels().contains("分享") }
        rule.runOnIdle {
            assertEquals(0, toggles)
            assertEquals(0, chapterTurns)
        }
    }

    @Test
    fun flipReaderLongPressOpensSelectableOverlayForThePressedWord() {
        val provider = RecordingToolbarProvider()
        val body = "天地玄黄宇宙洪荒日月盈昃辰宿列张寒来暑往秋收冬藏".repeat(30)
        var toggles = 0
        var chapterTurns = 0
        rule.setContent {
            SelectionToolbar(provider) {
                FlipReader(
                    content = ReaderContent(listOf(ReaderBlock.Text(body))),
                    settings = ReaderSettings(readingMode = ReadingMode.FLIP),
                    palette = palette,
                    chapterTitle = "测试章节",
                    initialFraction = 0f,
                    fragment = null,
                    jumpToken = 0,
                    hasPreviousChapter = false,
                    hasNextChapter = false,
                    onToggleControls = { toggles++ },
                    onProgress = {},
                    onFragmentConsumed = {},
                    onPreviousChapter = { chapterTurns++ },
                    onNextChapter = { chapterTurns++ },
                )
            }
        }
        rule.waitForIdle()

        // 仿真翻页内部的 Compose 渲染根不会命中触摸，取主界面根节点注入长按。
        rule.onAllNodes(isRoot())[0].performTouchInput { longClick(Offset(center.x, height * 0.4f)) }
        rule.waitUntil(timeoutMillis = 5_000) { provider.labels().contains("分享") }
        rule.runOnIdle {
            assertEquals(0, toggles)
            assertEquals(0, chapterTurns)
            assertTrue(provider.labels().contains("复制"))
        }
    }
}

@Composable
private fun SelectionToolbar(
    provider: TextContextMenuProvider,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides provider) {
        MaterialTheme { content() }
    }
}

private class RecordingToolbarProvider : TextContextMenuProvider {
    private val menus = mutableStateListOf<TextContextMenuData>()

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        menus += dataProvider.data()
        awaitCancellation()
    }

    fun labels(): List<String> = latestItems().map { it.label }

    fun shareItem(): TextContextMenuItem? = latestItems().firstOrNull { it.label == "分享" }

    private fun latestItems(): List<TextContextMenuItem> =
        menus.lastOrNull()?.components?.filterIsInstance<TextContextMenuItem>().orEmpty()
}

private object NoOpSession : TextContextMenuSession {
    override fun close() = Unit
}
