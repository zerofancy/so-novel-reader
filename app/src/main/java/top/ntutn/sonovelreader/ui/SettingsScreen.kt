package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReaderTheme
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.tts.TtsVoiceCatalogState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    updateViewModel: UpdateViewModel,
    onModeChange: (ReadingMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onFirstLineIndentChange: (Boolean) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onThemeChange: (ReaderTheme) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    ttsVoices: TtsVoiceCatalogState,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onTtsVoiceChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
    fontName: String = "系统默认",
    onOpenFonts: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(title = { Text("阅读设置", fontWeight = FontWeight.SemiBold) })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UpdateSettingsSection(updateViewModel)
            HorizontalDivider()
            ReadingModeSection(selected = settings.readingMode, onModeChange = onModeChange)
            HorizontalDivider()
            SettingsNavigationRow("阅读字体", fontName, onOpenFonts)
            SettingsNavigationRow("关于", "字体及第三方库 · 作者、LICENSE 与链接", onOpenAbout)
            HorizontalDivider()
            FontSizeSetting(settings.fontSizeSp, onFontSizeChange)
            LineHeightSetting(settings.lineHeight, onLineHeightChange)
            HorizontalDivider()
            FirstLineIndentSetting(settings.firstLineIndent, onFirstLineIndentChange)
            HorizontalDivider()
            ParagraphSpacingSetting(settings.paragraphSpacingDp, onParagraphSpacingChange)
            HorizontalDivider()
            ReaderThemeSection(selected = settings.theme, onThemeChange = onThemeChange)
            HorizontalDivider()
            KeepScreenOnSetting(settings.keepScreenOn, onKeepScreenOnChange)
            HorizontalDivider()
            ReaderTtsSettingsSection(
                settings = settings,
                ttsVoices = ttsVoices,
                onTtsRateChange = onTtsRateChange,
                onTtsPitchChange = onTtsPitchChange,
                onTtsVoiceChange = onTtsVoiceChange,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
