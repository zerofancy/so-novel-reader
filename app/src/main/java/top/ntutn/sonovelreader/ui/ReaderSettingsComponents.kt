package top.ntutn.sonovelreader.ui

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.ntutn.sonovelreader.data.ReaderSettings
import top.ntutn.sonovelreader.data.ReaderTheme
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.tts.TtsVoiceCatalogState

@Composable
internal fun SettingTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 8.dp))
}

@Composable
internal fun ChoiceRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun ReadingModeSection(
    selected: ReadingMode,
    onModeChange: (ReadingMode) -> Unit,
) {
    SettingTitle("阅读方式")
    ChoiceRow {
        FilterChip(
            selected = selected == ReadingMode.SCROLL,
            onClick = { onModeChange(ReadingMode.SCROLL) },
            label = { Text("上下滚动") },
        )
        FilterChip(
            selected = selected == ReadingMode.PAGED,
            onClick = { onModeChange(ReadingMode.PAGED) },
            label = { Text("左右分页") },
        )
        FilterChip(
            selected = selected == ReadingMode.FLIP,
            onClick = { onModeChange(ReadingMode.FLIP) },
            label = { Text("仿真翻页") },
        )
    }
}

@Composable
internal fun FontSizeSetting(
    fontSizeSp: Int,
    onFontSizeChange: (Int) -> Unit,
) {
    SettingTitle("字号  $fontSizeSp sp")
    Slider(
        value = fontSizeSp.toFloat(),
        onValueChange = { onFontSizeChange(it.roundToInt()) },
        valueRange = 14f..32f,
        steps = 17,
    )
}

@Composable
internal fun LineHeightSetting(
    lineHeight: Float,
    onLineHeightChange: (Float) -> Unit,
) {
    SettingTitle("行距  ${"%.1f".format(lineHeight)}")
    Slider(
        value = lineHeight,
        onValueChange = { onLineHeightChange((it * 10).roundToInt() / 10f) },
        valueRange = 1.2f..2.2f,
        steps = 9,
    )
}

@Composable
internal fun FirstLineIndentSetting(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingSwitchRow(
        title = "首行缩进",
        subtitle = "首行缩进两个汉字宽度",
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
internal fun ParagraphSpacingSetting(
    paragraphSpacingDp: Int,
    onParagraphSpacingChange: (Int) -> Unit,
) {
    SettingTitle("段间距  $paragraphSpacingDp dp")
    Slider(
        value = paragraphSpacingDp.toFloat(),
        onValueChange = { onParagraphSpacingChange(it.roundToInt()) },
        valueRange = 4f..48f,
        steps = 21,
    )
}

@Composable
internal fun KeepScreenOnSetting(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingSwitchRow(
        title = "保持屏幕常亮",
        subtitle = "仅在阅读界面生效",
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
internal fun ReaderThemeSection(
    selected: ReaderTheme,
    onThemeChange: (ReaderTheme) -> Unit,
    cardWidth: Dp = 140.dp,
    compact: Boolean = false,
) {
    SettingTitle("阅读主题")
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeChoice("跟随系统", ReaderTheme.SYSTEM, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("浅色", ReaderTheme.LIGHT, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("深色", ReaderTheme.DARK, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("米黄纸", ReaderTheme.SEPIA, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("亚麻纸", ReaderTheme.LINEN, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("淡绿", ReaderTheme.GREEN, selected, onThemeChange, cardWidth, compact)
        ThemeChoice("柔灰", ReaderTheme.GRAY, selected, onThemeChange, cardWidth, compact)
    }
}

@Composable
internal fun ReaderTtsSettingsSection(
    settings: ReaderSettings,
    ttsVoices: TtsVoiceCatalogState,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onTtsVoiceChange: (String?) -> Unit,
) {
    val context = LocalContext.current
    var rate by remember(settings.ttsRate) { mutableFloatStateOf(settings.ttsRate) }
    var pitch by remember(settings.ttsPitch) { mutableFloatStateOf(settings.ttsPitch) }
    var voiceMenuExpanded by remember { mutableStateOf(false) }

    SettingTitle("朗读语速  ${"%.1f".format(rate)}×")
    Slider(
        value = rate,
        onValueChange = { rate = (it * 10).roundToInt() / 10f },
        onValueChangeFinished = { onTtsRateChange(rate) },
        valueRange = 0.5f..2f,
        steps = 14,
    )
    SettingTitle("朗读音调  ${"%.1f".format(pitch)}×")
    Slider(
        value = pitch,
        onValueChange = { pitch = (it * 10).roundToInt() / 10f },
        onValueChangeFinished = { onTtsPitchChange(pitch) },
        valueRange = 0.5f..2f,
        steps = 14,
    )
    SettingTitle("系统语音")
    Box {
        val selectedVoice = ttsVoices.voices.firstOrNull { it.name == settings.ttsVoiceName }
        OutlinedButton(
            onClick = { voiceMenuExpanded = true },
            enabled = !ttsVoices.loading && ttsVoices.voices.isNotEmpty(),
        ) {
            Text(
                when {
                    ttsVoices.loading -> "正在读取系统语音…"
                    selectedVoice != null -> selectedVoice.label
                    settings.ttsVoiceName != null -> "语音已不可用 · 自动匹配"
                    else -> "自动匹配（推荐）"
                },
            )
        }
        DropdownMenu(expanded = voiceMenuExpanded, onDismissRequest = { voiceMenuExpanded = false }) {
            DropdownMenuItem(
                text = { Text("自动匹配（推荐）") },
                onClick = {
                    onTtsVoiceChange(null)
                    voiceMenuExpanded = false
                },
            )
            ttsVoices.voices.forEach { voice ->
                DropdownMenuItem(
                    text = { Text(voice.label) },
                    onClick = {
                        onTtsVoiceChange(voice.name)
                        voiceMenuExpanded = false
                    },
                )
            }
        }
    }
    ttsVoices.error?.let { error ->
        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) },
        ) { Text("安装系统语音数据") }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    value: ReaderTheme,
    selected: ReaderTheme,
    onSelected: (ReaderTheme) -> Unit,
    cardWidth: Dp,
    compact: Boolean,
) {
    val palette = readerPalette(value)
    val isSelected = value == selected
    Surface(
        modifier = Modifier.width(cardWidth),
        shape = RoundedCornerShape(12.dp),
        color = palette.background,
        contentColor = palette.foreground,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) palette.foreground else palette.muted),
    ) {
        Column(
            modifier = Modifier
                .testTag("reader-theme-${value.name}")
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelected(value) })
                .padding(if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (isSelected) {
                    Icon(Icons.Default.Check, contentDescription = null)
                }
            }
            Text("春风拂过书页", style = MaterialTheme.typography.bodyMedium)
            if (!compact) {
                Text("阅读配色", color = palette.muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
