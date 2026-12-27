package top.ntutn.sonovelreader.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MinimumTextContrast = 4.5f
private const val DefaultCoverTitle = "无题"

private const val SpineWidthFraction = 0.042f
private const val SpineGrooveFraction = 0.052f
private const val FrameLeftFraction = 0.115f
private const val FrameRightFraction = 0.915f
private const val TopRuleOuterFraction = 0.072f
private const val TopRuleInnerFraction = 0.095f
private const val BottomRuleInnerFraction = 0.905f
private const val BottomRuleOuterFraction = 0.928f
private const val BandTopFraction = 0.19f
private const val BandBottomFraction = 0.54f
private const val EmblemCenterYFraction = 0.73f
private const val EmblemOuterRadiusFraction = 0.145f
private const val EmblemInnerRadiusFraction = 0.046f

internal data class GeneratedCoverStyle(
    val title: String,
    val background: Color,
    val band: Color,
    val spine: Color,
    val accent: Color,
    val foreground: Color,
)

@Composable
internal fun GeneratedBookCover(title: String, modifier: Modifier = Modifier) {
    val style = remember(title) { generatedCoverStyle(title) }

    BoxWithConstraints(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "${style.title}封面"
        },
    ) {
        val coverWidth = maxWidth
        val coverHeight = maxHeight
        val density = LocalDensity.current

        ComposeCanvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minSide = min(w, h)
            val strokeHeavy = max(1f, minSide * 0.012f)
            val strokeLight = max(0.75f, minSide * 0.007f)

            // 1. 书皮底色
            drawRect(style.background)

            // 2. 左侧书脊阴影与压槽线
            val spineW = w * SpineWidthFraction
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(style.spine, style.background),
                    startX = 0f,
                    endX = spineW,
                ),
                size = Size(spineW, h),
            )
            val grooveX = w * SpineGrooveFraction
            drawLine(
                color = style.accent.copy(alpha = 0.5f),
                start = Offset(grooveX, 0f),
                end = Offset(grooveX, h),
                strokeWidth = strokeLight,
            )

            // 3. 顶部与底部装饰双线
            val frameLeft = w * FrameLeftFraction
            val frameRight = w * FrameRightFraction
            drawLine(style.accent, Offset(frameLeft, h * TopRuleOuterFraction), Offset(frameRight, h * TopRuleOuterFraction), strokeHeavy)
            drawLine(style.accent.copy(alpha = 0.55f), Offset(frameLeft, h * TopRuleInnerFraction), Offset(frameRight, h * TopRuleInnerFraction), strokeLight)
            drawLine(style.accent.copy(alpha = 0.55f), Offset(frameLeft, h * BottomRuleInnerFraction), Offset(frameRight, h * BottomRuleInnerFraction), strokeLight)
            drawLine(style.accent, Offset(frameLeft, h * BottomRuleOuterFraction), Offset(frameRight, h * BottomRuleOuterFraction), strokeHeavy)

            // 4. 书名色带与边框
            val bandTop = h * BandTopFraction
            val bandHeight = h * (BandBottomFraction - BandTopFraction)
            val bandWidth = frameRight - frameLeft
            drawRect(
                color = style.band,
                topLeft = Offset(frameLeft, bandTop),
                size = Size(bandWidth, bandHeight),
            )
            drawRect(
                color = style.accent.copy(alpha = 0.85f),
                topLeft = Offset(frameLeft, bandTop),
                size = Size(bandWidth, bandHeight),
                style = Stroke(width = strokeLight),
            )

            // 5. 下方几何菱形纹样
            val cx = (frameLeft + frameRight) / 2f
            val cy = h * EmblemCenterYFraction
            val outerR = minSide * EmblemOuterRadiusFraction
            val innerR = minSide * EmblemInnerRadiusFraction
            drawPath(
                path = diamondPath(cx, cy, outerR),
                color = style.accent,
                style = Stroke(width = strokeHeavy),
            )
            drawPath(
                path = diamondPath(cx, cy, innerR),
                color = style.accent,
            )
        }

        // 6. 书名色带内的标题排布
        val bandLeft = coverWidth * FrameLeftFraction
        val bandTop = coverHeight * BandTopFraction
        val bandWidth = coverWidth * (FrameRightFraction - FrameLeftFraction)
        val bandHeight = coverHeight * (BandBottomFraction - BandTopFraction)
        val titleFontSizeDp = (coverWidth * titleFontFraction(style.title)).coerceIn(8.5.dp, 26.dp)
        val titleFontSize = with(density) { titleFontSizeDp.toSp() }
        val titleLineHeight = with(density) { (titleFontSizeDp * 1.22f).toSp() }

        Box(
            modifier = Modifier
                .offset(x = bandLeft, y = bandTop)
                .size(width = bandWidth, height = bandHeight)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = style.title,
                color = style.foreground,
                fontSize = titleFontSize,
                lineHeight = titleLineHeight,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun diamondPath(cx: Float, cy: Float, radius: Float): ComposePath = ComposePath().apply {
    moveTo(cx, cy - radius)
    lineTo(cx + radius, cy)
    lineTo(cx, cy + radius)
    lineTo(cx - radius, cy)
    close()
}

private fun titleFontFraction(title: String): Float {
    val count = title.codePointCount(0, title.length)
    return when {
        count <= 2 -> 0.185f
        count <= 4 -> 0.15f
        count <= 8 -> 0.125f
        else -> 0.11f
    }
}

internal fun coverDisplayTitle(title: String): String =
    title.trim().ifEmpty { DefaultCoverTitle }

internal fun generatedCoverStyle(title: String): GeneratedCoverStyle {
    val displayTitle = coverDisplayTitle(title)
    val hashBits = displayTitle.hashCode().toUInt()
    val hue = (hashBits % 360u).toFloat()
    val saturation = 0.36f + ((hashBits shr 9) % 19u).toFloat() / 100f
    var lightness = 0.20f + ((hashBits shr 17) % 15u).toFloat() / 100f

    val accentHue = 36f + ((hashBits shr 5) % 14u).toFloat()
    val accent = Color.hsl(accentHue, 0.50f, 0.78f)
    val lightCandidate = Color.hsl(accentHue, 0.28f, 0.93f)

    // 高亮度色相（如黄绿区间）适当压暗，确保深色布面质感与浅色烫金/米白文字高对比度
    var band = Color.hsl(hue, (saturation * 0.95f).coerceIn(0f, 1f), (lightness + 0.06f).coerceAtMost(0.40f))
    while (contrastRatio(band, lightCandidate) < MinimumTextContrast && lightness > 0.12f) {
        lightness = (lightness - 0.02f).coerceAtLeast(0.12f)
        band = Color.hsl(hue, (saturation * 0.95f).coerceIn(0f, 1f), (lightness + 0.06f).coerceAtMost(0.40f))
    }

    val background = Color.hsl(hue, saturation, lightness)
    val spine = Color.hsl(hue, saturation, (lightness - 0.08f).coerceAtLeast(0.05f))
    val foreground = lightCandidate
        .takeIf { contrastRatio(band, it) >= MinimumTextContrast && contrastRatio(background, it) >= MinimumTextContrast }
        ?: highestContrastColor(band, Color.White, Color.Black)

    return GeneratedCoverStyle(
        title = displayTitle,
        background = background,
        band = band,
        spine = spine,
        accent = accent,
        foreground = foreground,
    )
}

internal fun contrastRatio(first: Color, second: Color): Float {
    val lighter = max(first.luminance(), second.luminance())
    val darker = min(first.luminance(), second.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun highestContrastColor(background: Color, first: Color, second: Color): Color =
    if (contrastRatio(background, first) >= contrastRatio(background, second)) first else second

/**
 * 用 Canvas 绘制与 [GeneratedBookCover] 视觉一致的封面 Bitmap，
 * 供 Service / 通知 / MediaSession 等非 Compose 场景使用。
 */
internal fun generatedCoverBitmap(title: String, widthPx: Int, heightPx: Int): Bitmap {
    val coverStyle = generatedCoverStyle(title)
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val w = widthPx.toFloat()
    val h = heightPx.toFloat()
    val minSide = min(w, h)
    val strokeHeavy = max(1f, minSide * 0.012f)
    val strokeLight = max(0.75f, minSide * 0.007f)

    canvas.drawColor(coverStyle.background.toArgb())

    // 左侧书脊阴影与压槽线
    val spineW = w * SpineWidthFraction
    val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            spineW,
            0f,
            coverStyle.spine.toArgb(),
            coverStyle.background.toArgb(),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, spineW, h, spinePaint)

    val heavyLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.accent.toArgb()
        strokeWidth = strokeHeavy
        style = Paint.Style.STROKE
    }
    val lightLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.accent.copy(alpha = 0.55f).toArgb()
        strokeWidth = strokeLight
        style = Paint.Style.STROKE
    }
    val grooveX = w * SpineGrooveFraction
    canvas.drawLine(grooveX, 0f, grooveX, h, lightLinePaint)

    // 顶部与底部装饰双线
    val frameLeft = w * FrameLeftFraction
    val frameRight = w * FrameRightFraction
    canvas.drawLine(frameLeft, h * TopRuleOuterFraction, frameRight, h * TopRuleOuterFraction, heavyLinePaint)
    canvas.drawLine(frameLeft, h * TopRuleInnerFraction, frameRight, h * TopRuleInnerFraction, lightLinePaint)
    canvas.drawLine(frameLeft, h * BottomRuleInnerFraction, frameRight, h * BottomRuleInnerFraction, lightLinePaint)
    canvas.drawLine(frameLeft, h * BottomRuleOuterFraction, frameRight, h * BottomRuleOuterFraction, heavyLinePaint)

    // 书名色带
    val bandTop = h * BandTopFraction
    val bandBottom = h * BandBottomFraction
    val bandFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.band.toArgb()
        style = Paint.Style.FILL
    }
    val bandStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.accent.copy(alpha = 0.85f).toArgb()
        strokeWidth = strokeLight
        style = Paint.Style.STROKE
    }
    canvas.drawRect(frameLeft, bandTop, frameRight, bandBottom, bandFillPaint)
    canvas.drawRect(frameLeft, bandTop, frameRight, bandBottom, bandStrokePaint)

    // 菱形纹样
    val cx = (frameLeft + frameRight) / 2f
    val cy = h * EmblemCenterYFraction
    val outerR = minSide * EmblemOuterRadiusFraction
    val innerR = minSide * EmblemInnerRadiusFraction
    canvas.drawPath(androidDiamondPath(cx, cy, outerR), heavyLinePaint)
    val emblemFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.accent.toArgb()
        style = Paint.Style.FILL
    }
    canvas.drawPath(androidDiamondPath(cx, cy, innerR), emblemFillPaint)

    // 书名排版
    val padX = w * 0.04f
    val textWidth = max(1, (frameRight - frameLeft - padX * 2).roundToInt())
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coverStyle.foreground.toArgb()
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = w * titleFontFraction(coverStyle.title)
    }
    val layout = StaticLayout.Builder.obtain(coverStyle.title, 0, coverStyle.title.length, textPaint, textWidth)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setIncludePad(false)
        .setMaxLines(3)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    val textY = bandTop + ((bandBottom - bandTop) - layout.height) / 2f
    canvas.save()
    canvas.translate(frameLeft + padX, textY)
    layout.draw(canvas)
    canvas.restore()

    return bitmap
}

private fun androidDiamondPath(cx: Float, cy: Float, radius: Float): Path = Path().apply {
    moveTo(cx, cy - radius)
    lineTo(cx + radius, cy)
    lineTo(cx, cy + radius)
    lineTo(cx - radius, cy)
    close()
}

/**
 * 加载书籍封面 Bitmap：有真实封面时解码并缩放，无封面时生成默认封面。
 */
internal suspend fun loadBookCoverBitmap(
    coverPath: String?,
    title: String,
    sizePx: Int = 512,
): Bitmap = withContext(Dispatchers.IO) {
    coverPath?.let { path ->
        runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            options.inSampleSize = calculateInSampleSize(options, sizePx, sizePx)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(path, options)
        }.getOrNull()
    } ?: generatedCoverBitmap(title, sizePx, sizePx)
}

private fun calculateInSampleSize(
    options: BitmapFactory.Options,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    val (height, width) = options.outHeight to options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}
