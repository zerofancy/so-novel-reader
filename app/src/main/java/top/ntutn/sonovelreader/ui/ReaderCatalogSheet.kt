package top.ntutn.sonovelreader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal const val CATALOG_SHEET_SCRIM_TAG = "catalog-sheet-scrim"
internal const val CATALOG_SHEET_SURFACE_TAG = "catalog-sheet-surface"
internal const val CATALOG_SHEET_HANDLE_TAG = "catalog-sheet-handle"
internal const val CATALOG_SHEET_HALF_HEIGHT_FRACTION = 0.70f
private const val CATALOG_SHEET_DISMISS_HEIGHT_RATIO = 0.68f

internal enum class CatalogSheetDetent {
    HIDDEN,
    HALF_EXPANDED,
    EXPANDED,
}

internal fun catalogSheetDetentHeight(
    detent: CatalogSheetDetent,
    halfHeightPx: Float,
    expandedHeightPx: Float,
): Float = when (detent) {
    CatalogSheetDetent.HIDDEN -> 0f
    CatalogSheetDetent.HALF_EXPANDED -> halfHeightPx
    CatalogSheetDetent.EXPANDED -> expandedHeightPx
}

internal fun resolveCatalogSheetDetent(
    currentHeightPx: Float,
    velocityYPxPerSec: Float,
    halfHeightPx: Float,
    expandedHeightPx: Float,
    flingVelocityThresholdPxPerSec: Float,
): CatalogSheetDetent {
    val clamped = currentHeightPx.coerceIn(0f, expandedHeightPx)
    if (velocityYPxPerSec > flingVelocityThresholdPxPerSec) {
        return if (clamped <= halfHeightPx) CatalogSheetDetent.HIDDEN else CatalogSheetDetent.HALF_EXPANDED
    }
    if (velocityYPxPerSec < -flingVelocityThresholdPxPerSec) {
        return if (clamped < halfHeightPx) CatalogSheetDetent.HALF_EXPANDED else CatalogSheetDetent.EXPANDED
    }
    if (clamped >= halfHeightPx) {
        val expandMidpoint = (halfHeightPx + expandedHeightPx) * 0.5f
        return if (clamped >= expandMidpoint) CatalogSheetDetent.EXPANDED else CatalogSheetDetent.HALF_EXPANDED
    }
    val dismissThreshold = halfHeightPx * CATALOG_SHEET_DISMISS_HEIGHT_RATIO
    return if (clamped < dismissThreshold) CatalogSheetDetent.HIDDEN else CatalogSheetDetent.HALF_EXPANDED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderCatalogSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val flingVelocityThresholdPx = with(density) { 400.dp.toPx() }
    val scrimColor = BottomSheetDefaults.ScrimColor

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val topInsetPx = WindowInsets.statusBars.getTop(density).toFloat()
        val expandedHeightPx = (containerHeightPx - topInsetPx).coerceAtLeast(1f)
        val halfHeightPx = (expandedHeightPx * CATALOG_SHEET_HALF_HEIGHT_FRACTION).coerceIn(1f, expandedHeightPx)
        val latestExpandedHeightPx by rememberUpdatedState(expandedHeightPx)
        val latestHalfHeightPx by rememberUpdatedState(halfHeightPx)

        var currentHeightPx by remember { mutableFloatStateOf(0f) }
        var settledDetent by remember { mutableStateOf(CatalogSheetDetent.HALF_EXPANDED) }
        var dragging by remember { mutableStateOf(false) }
        var dismissing by remember { mutableStateOf(false) }
        var initialized by remember { mutableStateOf(false) }
        var animationJob by remember { mutableStateOf<Job?>(null) }

        fun animateToDetent(target: CatalogSheetDetent, initialVelocityHeightPerSec: Float = 0f) {
            animationJob?.cancel()
            dismissing = target == CatalogSheetDetent.HIDDEN
            if (target != CatalogSheetDetent.HIDDEN) {
                settledDetent = target
            }
            val targetHeightPx = catalogSheetDetentHeight(target, latestHalfHeightPx, latestExpandedHeightPx)
            animationJob = scope.launch {
                try {
                    animate(
                        initialValue = currentHeightPx,
                        targetValue = targetHeightPx,
                        initialVelocity = initialVelocityHeightPerSec,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) { value, _ ->
                        currentHeightPx = value.coerceIn(0f, latestExpandedHeightPx)
                    }
                    if (target == CatalogSheetDetent.HIDDEN) {
                        currentOnDismiss()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                }
            }
        }

        val dismissSheet = {
            if (!dismissing) {
                animateToDetent(CatalogSheetDetent.HIDDEN)
            }
        }

        LaunchedEffect(expandedHeightPx, halfHeightPx) {
            if (!initialized) {
                initialized = true
                animateToDetent(CatalogSheetDetent.HALF_EXPANDED)
            } else if (!dragging && !dismissing) {
                animationJob?.cancel()
                currentHeightPx = catalogSheetDetentHeight(settledDetent, halfHeightPx, expandedHeightPx)
            }
        }

        BackHandler(onBack = dismissSheet)

        val scrimProgress = (currentHeightPx / halfHeightPx).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(CATALOG_SHEET_SCRIM_TAG)
                .background(scrimColor.copy(alpha = scrimColor.alpha * scrimProgress))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { dismissSheet() })
                },
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = BottomSheetDefaults.SheetMaxWidth)
                .fillMaxWidth()
                .offset {
                    val visibleHeightPx = currentHeightPx.coerceIn(0f, latestExpandedHeightPx)
                    val translationYPx = (latestHalfHeightPx - visibleHeightPx).coerceAtLeast(0f)
                    IntOffset(0, translationYPx.roundToInt())
                }
                .layout { measurable, sheetConstraints ->
                    val visibleHeightPx = currentHeightPx.coerceIn(0f, latestExpandedHeightPx)
                    val layoutHeightPx = visibleHeightPx.coerceAtLeast(latestHalfHeightPx).roundToInt()
                        .coerceIn(1, sheetConstraints.maxHeight.coerceAtLeast(1))
                    val placeable = measurable.measure(
                        sheetConstraints.copy(minHeight = layoutHeightPx, maxHeight = layoutHeightPx),
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .testTag(CATALOG_SHEET_SURFACE_TAG)
                .pointerInput(Unit) {
                    // Absorb hit-testing on the sheet surface so unhandled touches never reach the scrim.
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = BottomSheetDefaults.ContainerColor,
            tonalElevation = 1.dp,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(CATALOG_SHEET_HANDLE_TAG)
                        .semantics { contentDescription = "拖动调整目录面板高度" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val velocityTracker = VelocityTracker()
                                var totalDragY = 0f
                                velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
                                val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                    change.consume()
                                    animationJob?.cancel()
                                    dragging = true
                                    dismissing = false
                                    totalDragY += change.position.y - down.position.y
                                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, totalDragY))
                                    currentHeightPx = (currentHeightPx - overSlop).coerceIn(0f, latestExpandedHeightPx)
                                }
                                if (drag != null) {
                                    val completed = verticalDrag(drag.id) { change ->
                                        val deltaY = change.positionChange().y
                                        change.consume()
                                        totalDragY += deltaY
                                        velocityTracker.addPosition(change.uptimeMillis, Offset(0f, totalDragY))
                                        currentHeightPx = (currentHeightPx - deltaY).coerceIn(0f, latestExpandedHeightPx)
                                    }
                                    dragging = false
                                    val velocityY = if (completed) velocityTracker.calculateVelocity().y else 0f
                                    val target = resolveCatalogSheetDetent(
                                        currentHeightPx = currentHeightPx,
                                        velocityYPxPerSec = velocityY,
                                        halfHeightPx = latestHalfHeightPx,
                                        expandedHeightPx = latestExpandedHeightPx,
                                        flingVelocityThresholdPxPerSec = flingVelocityThresholdPx,
                                    )
                                    animateToDetent(target, initialVelocityHeightPerSec = -velocityY)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                shape = CircleShape,
                            ),
                    )
                }
                content()
            }
        }
    }
}
