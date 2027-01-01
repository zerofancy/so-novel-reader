package top.ntutn.sonovelreader.ui

import android.app.Application
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import io.documentnode.epub4j.domain.Book
import io.documentnode.epub4j.domain.Resource
import io.documentnode.epub4j.epub.EpubWriter
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.ntutn.sonovelreader.AppContainer
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReaderTheme
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.data.fonts.FontCatalogState
import top.ntutn.sonovelreader.data.fonts.FontEntry
import top.ntutn.sonovelreader.data.fonts.FontSource
import top.ntutn.sonovelreader.tts.TtsPlaybackState
import top.ntutn.sonovelreader.tts.TtsVoiceCatalogState

class ReaderControlsUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun bottomBarPlacesMenuAtBottomLeftAndSwitchesInlineSettingPanels() {
        val settings = mutableStateOf(ReaderSettings())
        val activePanel = mutableStateOf<ReaderControlPanel?>(null)
        var tocOpened = 0
        var fontsOpened = 0
        var ttsToggled = 0
        val catalog = FontCatalogState(
            entries = listOf(
                FontEntry("system", "系统默认", FontSource.SYSTEM),
                FontEntry("builtin:zhuque", "朱雀仿宋", FontSource.BUILTIN),
            ),
        )

        rule.setContent {
            MaterialTheme {
                ReaderControlsBar(
                    bookId = "book-1",
                    chapterIndex = 1,
                    chapterCount = 5,
                    settings = settings.value,
                    palette = readerPalette(settings.value.theme, darkSystem = false),
                    fontCatalog = catalog,
                    selectingFontId = null,
                    ttsPlayback = TtsPlaybackState(),
                    ttsVoices = TtsVoiceCatalogState(),
                    activePanel = activePanel.value,
                    onActivePanelChange = { activePanel.value = it },
                    onOpenToc = { tocOpened++ },
                    onPreviousChapter = {},
                    onNextChapter = {},
                    onModeChange = { settings.value = settings.value.copy(readingMode = it) },
                    onFontSelect = { settings.value = settings.value.copy(fontId = it) },
                    onOpenFonts = { fontsOpened++ },
                    onFontSizeChange = { settings.value = settings.value.copy(fontSizeSp = it) },
                    onLineHeightChange = { settings.value = settings.value.copy(lineHeight = it) },
                    onFirstLineIndentChange = { settings.value = settings.value.copy(firstLineIndent = it) },
                    onParagraphSpacingChange = { settings.value = settings.value.copy(paragraphSpacingDp = it) },
                    onThemeChange = { settings.value = settings.value.copy(theme = it) },
                    onKeepScreenOnChange = { settings.value = settings.value.copy(keepScreenOn = it) },
                    onToggleTts = { ttsToggled++ },
                    onTtsRateChange = {},
                    onTtsPitchChange = {},
                    onTtsVoiceChange = {},
                )
            }
        }

        val tocBounds = rule.onNodeWithTag("reader-control-toc").getUnclippedBoundsInRoot()
        val typographyBounds = rule.onNodeWithTag("reader-control-typography").getUnclippedBoundsInRoot()
        val themeBounds = rule.onNodeWithTag("reader-control-theme").getUnclippedBoundsInRoot()
        val ttsBounds = rule.onNodeWithTag("reader-control-tts").getUnclippedBoundsInRoot()
        assertTrue(tocBounds.left < typographyBounds.left)
        assertTrue(typographyBounds.left < themeBounds.left)
        assertTrue(themeBounds.left < ttsBounds.left)
        rule.onNodeWithContentDescription("阅读设置").assertDoesNotExist()
        rule.onNodeWithText("2 / 5").assertExists()

        // Typography panel
        rule.onNodeWithTag("reader-control-typography").performClick()
        rule.onNodeWithTag("reader-panel-typography").assertExists()
        rule.onNodeWithText("左右分页").performClick()
        rule.runOnIdle { assertEquals(ReadingMode.PAGED, settings.value.readingMode) }
        rule.onNodeWithTag("reader-font-builtin:zhuque").performClick()
        rule.runOnIdle { assertEquals("builtin:zhuque", settings.value.fontId) }
        rule.onNodeWithTag("reader-manage-fonts").performClick()
        rule.runOnIdle { assertEquals(1, fontsOpened) }

        // Theme panel
        rule.onNodeWithTag("reader-control-theme").performClick()
        rule.onNodeWithTag("reader-panel-theme").assertExists()
        rule.onNodeWithTag("reader-theme-SEPIA").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(ReaderTheme.SEPIA, settings.value.theme) }
        rule.onNodeWithTag("reader-theme-SEPIA").assertIsSelected()

        // TTS panel
        rule.onNodeWithTag("reader-control-tts").performClick()
        rule.onNodeWithTag("reader-panel-tts").assertExists()
        rule.onNodeWithTag("reader-tts-toggle").performClick()
        rule.runOnIdle { assertEquals(1, ttsToggled) }

        // Clicking 目录 collapses panel and opens TOC
        rule.onNodeWithContentDescription("目录").performClick()
        rule.runOnIdle {
            assertNull(activePanel.value)
            assertEquals(1, tocOpened)
        }
    }

    @Test
    fun readerScreenMovesMenuToBottomLeftAndAppliesInlineSettingsDirectly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val container = AppContainer(app)
        val initialSettings = runBlocking { container.settingsRepository.settings.first() }
        val epub = File(app.cacheDir, "reader-controls-${System.nanoTime()}.epub")
        val book = Book().apply {
            metadata.addTitle("阅读控件改造测试")
            addSection(
                "第一章",
                Resource(
                    "<html xmlns=\"http://www.w3.org/1999/xhtml\"><body><p>测试正文内容。</p></body></html>".toByteArray(),
                    "ch1.xhtml",
                ),
            )
        }
        epub.outputStream().use { EpubWriter().write(book, it) }
        val id = runBlocking {
            container.bookRepository.importBooks(listOf(Uri.fromFile(epub))).successfulBookIds.single()
        }
        val store = ViewModelStore()
        lateinit var vm: ReaderViewModel
        rule.runOnIdle {
            vm = ReaderViewModel(id, container)
            store.put("reader", vm)
        }
        try {
            rule.waitUntil(10_000) { vm.state.value.content != null && vm.state.value.font != null && !vm.state.value.contentLoading }
            rule.setContent { MaterialTheme { ReaderScreen(vm, {}, {}, {}) } }
            rule.waitForIdle()

            // Menu button removed from top bar, placed in bottom-left control bar, no jump-to-settings button.
            rule.onNode(hasContentDescription("目录") and hasAnyAncestor(hasTestTag("reader-top-bar"))).assertDoesNotExist()
            rule.onNode(hasContentDescription("目录") and hasAnyAncestor(hasTestTag("reader-controls-bar"))).assertExists()
            rule.onNodeWithContentDescription("阅读设置").assertDoesNotExist()

            val topBar = rule.onNodeWithTag("reader-top-bar").getUnclippedBoundsInRoot()
            val tocButton = rule.onNodeWithTag("reader-control-toc").getUnclippedBoundsInRoot()
            val controlsBar = rule.onNodeWithTag("reader-controls-bar").getUnclippedBoundsInRoot()
            assertTrue("Expected 目录 in bottom bar below top bar", tocButton.top > topBar.bottom)
            assertTrue(
                "Expected 目录 on the left half of bottom bar",
                tocButton.left < (controlsBar.left + controlsBar.right) / 2f,
            )

            // Adjust theme directly inside reader
            rule.onNodeWithTag("reader-control-theme").performClick()
            rule.onNodeWithTag("reader-theme-SEPIA").performScrollTo().performClick()
            rule.waitUntil(5_000) { vm.state.value.settings.theme == ReaderTheme.SEPIA }

            // Adjust reading mode directly inside reader
            rule.onNodeWithTag("reader-control-typography").performClick()
            rule.onNodeWithText("仿真翻页").performClick()
            rule.waitUntil(5_000) { vm.state.value.settings.readingMode == ReadingMode.FLIP }
        } finally {
            rule.runOnIdle { store.clear() }
            runBlocking {
                container.settingsRepository.setTheme(initialSettings.theme)
                container.settingsRepository.setReadingMode(initialSettings.readingMode)
                container.bookRepository.deleteBook(id)
            }
            epub.delete()
            container.close()
        }
    }
}
