package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReaderTheme
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.data.fonts.FontCatalogState
import top.ntutn.sonovelreader.tts.TtsVoiceCatalogState

@Composable
internal fun TypographyPanel(
    settings: ReaderSettings,
    fontCatalog: FontCatalogState,
    selectingFontId: String?,
    onModeChange: (ReadingMode) -> Unit,
    onFontSelect: (String) -> Unit,
    onOpenFonts: () -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onFirstLineIndentChange: (Boolean) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader-panel-typography")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReadingModeSection(selected = settings.readingMode, onModeChange = onModeChange)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SettingTitle("阅读字体", Modifier.weight(1f))
            TextButton(onClick = onOpenFonts, modifier = Modifier.testTag("reader-manage-fonts")) {
                Text("管理字体")
            }
        }
        if (fontCatalog.entries.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fontCatalog.entries, key = { it.id }) { entry ->
                    FilterChip(
                        selected = settings.fontId == entry.id,
                        onClick = { onFontSelect(entry.id) },
                        label = { Text(entry.displayName) },
                        trailingIcon = if (selectingFontId == entry.id) {
                            { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp) }
                        } else {
                            null
                        },
                        modifier = Modifier.testTag("reader-font-${entry.id}"),
                    )
                }
            }
        } else if (fontCatalog.loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        HorizontalDivider()
        FontSizeSetting(settings.fontSizeSp, onFontSizeChange)
        LineHeightSetting(settings.lineHeight, onLineHeightChange)
        ParagraphSpacingSetting(settings.paragraphSpacingDp, onParagraphSpacingChange)
        HorizontalDivider()
        FirstLineIndentSetting(settings.firstLineIndent, onFirstLineIndentChange)
        KeepScreenOnSetting(settings.keepScreenOn, onKeepScreenOnChange)
    }
}

@Composable
internal fun ThemePanel(
    selected: ReaderTheme,
    onThemeChange: (ReaderTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader-panel-theme")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReaderThemeSection(
            selected = selected,
            onThemeChange = onThemeChange,
            cardWidth = 104.dp,
            compact = true,
        )
    }
}

@Composable
internal fun TtsPanel(
    settings: ReaderSettings,
    isPreparing: Boolean,
    isPlaying: Boolean,
    isPaused: Boolean,
    ttsVoices: TtsVoiceCatalogState,
    onToggleTts: () -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onTtsVoiceChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader-panel-tts")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("语音朗读", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        isPreparing -> "正在准备朗读…"
                        isPlaying -> "正在朗读当前章节"
                        isPaused -> "朗读已暂停"
                        else -> "使用系统语音朗读正文"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onToggleTts, modifier = Modifier.testTag("reader-tts-toggle")) {
                if (isPreparing) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "暂停朗读" else "开始朗读",
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        isPreparing -> "准备中…"
                        isPlaying -> "暂停朗读"
                        isPaused -> "继续朗读"
                        else -> "开始朗读"
                    },
                )
            }
        }
        HorizontalDivider()
        ReaderTtsSettingsSection(
            settings = settings,
            ttsVoices = ttsVoices,
            onTtsRateChange = onTtsRateChange,
            onTtsPitchChange = onTtsPitchChange,
            onTtsVoiceChange = onTtsVoiceChange,
        )
    }
}
