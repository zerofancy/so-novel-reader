package top.ntutn.sonovelreader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderTextSelectionTest {
    @Test
    fun joinsMultipleSelectedBlocksWithNewline() {
        val selected = listOf(AnnotatedString("第一段选中文字"), AnnotatedString("第二段选中文字"))
        assertEquals("第一段选中文字\n第二段选中文字", joinSelectedTexts(selected))
    }

    @Test
    fun emptySelectionProducesEmptyString() {
        assertEquals("", joinSelectedTexts(emptyList()))
    }

    @Test
    fun dropsHighlightSpanStylesWhenSharing() {
        val highlighted = buildAnnotatedString {
            append("高亮正文")
            addStyle(SpanStyle(color = Color.Red), 0, 2)
        }
        assertEquals("高亮正文", joinSelectedTexts(listOf(highlighted)))
    }
}
