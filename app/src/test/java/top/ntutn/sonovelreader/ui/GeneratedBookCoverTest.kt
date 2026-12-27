package top.ntutn.sonovelreader.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratedBookCoverTest {
    @Test
    fun sameTitleAlwaysProducesSameStyle() {
        assertEquals(generatedCoverStyle("三体"), generatedCoverStyle("三体"))
        assertEquals(generatedCoverStyle("  三体  "), generatedCoverStyle("三体"))
    }

    @Test
    fun representativeTitlesProduceDifferentBackgrounds() {
        val backgrounds = listOf("三体", "活着", "1984", "The Hobbit")
            .map { generatedCoverStyle(it).background }

        assertEquals(backgrounds.size, backgrounds.distinct().size)
        assertNotEquals(generatedCoverStyle("三体").background, generatedCoverStyle("活着").background)
    }

    @Test
    fun backgroundHslComponentsStayWithinClothBindingRanges() {
        listOf("三体", "活着", "1984", "The Hobbit", "百年孤独", "局外人").forEach { title ->
            val style = generatedCoverStyle(title)
            val bgHsl = style.background.toHsl()
            val bandHsl = style.band.toHsl()
            val spineHsl = style.spine.toHsl()

            assertTrue("saturation for $title was ${bgHsl[1]}", bgHsl[1] in 0.355f..0.545f)
            assertTrue("lightness for $title was ${bgHsl[2]}", bgHsl[2] in 0.115f..0.345f)
            assertTrue("band should be lighter than background for $title", bandHsl[2] > bgHsl[2])
            assertTrue("spine should be darker than background for $title", spineHsl[2] < bgHsl[2])
        }
    }

    @Test
    fun generatedColorsAlwaysMeetMinimumTextContrast() {
        repeat(10_000) { index ->
            val style = generatedCoverStyle("书名-$index-${index * 31}")
            assertTrue(
                "title contrast on band for $index was ${contrastRatio(style.band, style.foreground)}",
                contrastRatio(style.band, style.foreground) >= 4.5f,
            )
            assertTrue(
                "title contrast on background for $index was ${contrastRatio(style.background, style.foreground)}",
                contrastRatio(style.background, style.foreground) >= 4.5f,
            )
        }
    }

    @Test
    fun coverDisplayTitleTrimsAndFallsBackWhenBlank() {
        assertEquals("三体", coverDisplayTitle("  三体  "))
        assertEquals("The Hobbit", coverDisplayTitle("The Hobbit"))
        assertEquals("无题", coverDisplayTitle("   \n\t"))
        assertEquals("无题", coverDisplayTitle(""))
    }
}

private fun Color.toHsl(): FloatArray {
    val redComponent = red
    val greenComponent = green
    val blueComponent = blue
    val maximum = maxOf(redComponent, greenComponent, blueComponent)
    val minimum = minOf(redComponent, greenComponent, blueComponent)
    val delta = maximum - minimum
    val lightness = (maximum + minimum) / 2f
    val saturation = if (delta == 0f) {
        0f
    } else {
        delta / (1f - kotlin.math.abs(2f * lightness - 1f))
    }

    return floatArrayOf(0f, saturation, lightness)
}
