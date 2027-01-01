package top.ntutn.sonovelreader.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReaderTheme
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.data.fonts.FontCatalogState
import top.ntutn.sonovelreader.tts.TtsPlaybackState
import top.ntutn.sonovelreader.tts.TtsPlaybackStatus
import top.ntutn.sonovelreader.tts.TtsVoiceCatalogState

internal enum class ReaderControlPanel {
    TYPOGRAPHY,
    THEME,
    TTS,
}

internal fun readerPanelColorScheme(palette: ReaderPalette): ColorScheme {
    val dark = palette.background.luminance() < 0.5f
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = palette.foreground,
        onPrimary = palette.background,
        secondaryContainer = palette.placeholder,
        onSecondaryContainer = palette.foreground,
        background = palette.background,
        onBackground = palette.foreground,
        surface = palette.background,
        onSurface = palette.foreground,
        surfaceVariant = palette.placeholder,
        onSurfaceVariant = palette.muted,
        surfaceContainerLowest = palette.background,
        surfaceContainerLow = palette.background,
        surfaceContainer = palette.placeholder,
        surfaceContainerHigh = palette.placeholder,
        surfaceContainerHighest = palette.placeholder,
        outline = palette.muted,
        outlineVariant = palette.placeholder,
    )
}

@Composable
internal fun ReaderControlsBar(
    bookId: String,
    chapterIndex: Int,
    chapterCount: Int,
    settings: ReaderSettings,
    palette: ReaderPalette,
    fontCatalog: FontCatalogState,
    selectingFontId: String?,
    ttsPlayback: TtsPlaybackState,
    ttsVoices: TtsVoiceCatalogState,
    activePanel: ReaderControlPanel?,
    onActivePanelChange: (ReaderControlPanel?) -> Unit,
    onOpenToc: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onModeChange: (ReadingMode) -> Unit,
    onFontSelect: (String) -> Unit,
    onOpenFonts: () -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onFirstLineIndentChange: (Boolean) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onThemeChange: (ReaderTheme) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onToggleTts: () -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onTtsVoiceChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxPanelHeight = (LocalConfiguration.current.screenHeightDp * 0.46f).dp.coerceIn(220.dp, 380.dp)
    val isCurrentBook = ttsPlayback.bookId == bookId
    val isPreparing = isCurrentBook && ttsPlayback.status == TtsPlaybackStatus.PREPARING
    val isPlaying = isCurrentBook && ttsPlayback.status == TtsPlaybackStatus.PLAYING
    val isPaused = isCurrentBook && ttsPlayback.status == TtsPlaybackStatus.PAUSED

    MaterialTheme(colorScheme = readerPanelColorScheme(palette)) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("reader-controls-bar")
                .pointerInput(Unit) {
                    // Absorb hit-testing so unhandled touches on the control panel never leak to the reader.
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                },
            color = palette.background,
            contentColor = palette.foreground,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                AnimatedContent(targetState = activePanel, label = "reader-control-panel") { panel ->
                    when (panel) {
                        null -> ChapterNavRow(
                            chapterIndex = chapterIndex,
                            chapterCount = chapterCount,
                            onPreviousChapter = onPreviousChapter,
                            onNextChapter = onNextChapter,
                        )
                        ReaderControlPanel.TYPOGRAPHY -> TypographyPanel(
                            settings = settings,
                            fontCatalog = fontCatalog,
                            selectingFontId = selectingFontId,
                            onModeChange = onModeChange,
                            onFontSelect = onFontSelect,
                            onOpenFonts = onOpenFonts,
                            onFontSizeChange = onFontSizeChange,
                            onLineHeightChange = onLineHeightChange,
                            onFirstLineIndentChange = onFirstLineIndentChange,
                            onParagraphSpacingChange = onParagraphSpacingChange,
                            onKeepScreenOnChange = onKeepScreenOnChange,
                            modifier = Modifier.heightIn(max = maxPanelHeight),
                        )
                        ReaderControlPanel.THEME -> ThemePanel(
                            selected = settings.theme,
                            onThemeChange = onThemeChange,
                            modifier = Modifier.heightIn(max = maxPanelHeight),
                        )
                        ReaderControlPanel.TTS -> TtsPanel(
                            settings = settings,
                            isPreparing = isPreparing,
                            isPlaying = isPlaying,
                            isPaused = isPaused,
                            ttsVoices = ttsVoices,
                            onToggleTts = onToggleTts,
                            onTtsRateChange = onTtsRateChange,
                            onTtsPitchChange = onTtsPitchChange,
                            onTtsVoiceChange = onTtsVoiceChange,
                            modifier = Modifier.heightIn(max = maxPanelHeight),
                        )
                    }
                }
                HorizontalDivider(color = palette.placeholder)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReaderControlTab(
                        label = "目录",
                        selected = false,
                        palette = palette,
                        testTag = "reader-control-toc",
                        contentDescription = "目录",
                        onClick = {
                            onActivePanelChange(null)
                            onOpenToc()
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = null)
                    }
                    ReaderControlTab(
                        label = "排版",
                        selected = activePanel == ReaderControlPanel.TYPOGRAPHY,
                        palette = palette,
                        testTag = "reader-control-typography",
                        onClick = {
                            onActivePanelChange(
                                if (activePanel == ReaderControlPanel.TYPOGRAPHY) null else ReaderControlPanel.TYPOGRAPHY,
                            )
                        },
                    ) {
                        Icon(Icons.Default.TextFields, contentDescription = null)
                    }
                    ReaderControlTab(
                        label = "主题",
                        selected = activePanel == ReaderControlPanel.THEME,
                        palette = palette,
                        testTag = "reader-control-theme",
                        onClick = {
                            onActivePanelChange(
                                if (activePanel == ReaderControlPanel.THEME) null else ReaderControlPanel.THEME,
                            )
                        },
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null)
                    }
                    ReaderControlTab(
                        label = if (isPlaying) "朗读中" else "朗读",
                        selected = activePanel == ReaderControlPanel.TTS,
                        palette = palette,
                        testTag = "reader-control-tts",
                        onClick = {
                            onActivePanelChange(
                                if (activePanel == ReaderControlPanel.TTS) null else ReaderControlPanel.TTS,
                            )
                        },
                    ) {
                        when {
                            isPreparing -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            isPlaying -> Icon(Icons.Default.GraphicEq, contentDescription = null)
                            else -> Icon(Icons.Default.Headphones, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterNavRow(
    chapterIndex: Int,
    chapterCount: Int,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onPreviousChapter,
            enabled = chapterIndex > 0,
            modifier = Modifier.semantics { contentDescription = "上一章" },
        ) {
            Icon(Icons.Default.ChevronLeft, contentDescription = null)
            Text("上一章")
        }
        Text(
            text = "${chapterIndex + 1} / $chapterCount",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onNextChapter,
            enabled = chapterIndex < chapterCount - 1,
            modifier = Modifier.semantics { contentDescription = "下一章" },
        ) {
            Text("下一章")
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun RowScope.ReaderControlTab(
    label: String,
    selected: Boolean,
    palette: ReaderPalette,
    testTag: String,
    contentDescription: String? = null,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val tint = if (selected) palette.foreground else palette.muted
    val container = if (selected) palette.foreground.copy(alpha = 0.12f) else Color.Transparent
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .testTag(testTag)
            .semantics(mergeDescendants = true) {
                if (contentDescription != null) this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides tint) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}
