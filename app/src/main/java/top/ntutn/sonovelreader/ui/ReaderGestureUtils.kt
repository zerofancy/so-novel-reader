package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

internal suspend fun PointerInputScope.detectHorizontalReaderGestures(
    currentPage: () -> Int,
    lastPage: Int,
    onTap: (Offset) -> Unit,
    onSwipePastStart: () -> Unit,
    onSwipePastEnd: () -> Unit,
    onUserSwipe: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startPosition = down.position
        val startPage = currentPage()
        var endPosition = startPosition
        var pressed = true
        var selectingText = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            endPosition = change.position
            pressed = change.pressed
            // 静止按住到系统长按时长会进入文字选择，松手不应再触发翻页或切换控制栏。
            if (!selectingText &&
                (endPosition - startPosition).getDistance() <= viewConfiguration.touchSlop &&
                change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
            ) {
                selectingText = true
            }
        } while (pressed)
        if (selectingText) return@awaitEachGesture
        val delta = endPosition - startPosition
        val threshold = viewConfiguration.touchSlop * 3
        if (abs(delta.x) > viewConfiguration.touchSlop || abs(delta.y) > viewConfiguration.touchSlop) onUserSwipe()
        when {
            abs(delta.x) < viewConfiguration.touchSlop && abs(delta.y) < viewConfiguration.touchSlop -> onTap(endPosition)
            abs(delta.x) > threshold && abs(delta.x) > abs(delta.y) && delta.x > 0 && startPage == 0 -> onSwipePastStart()
            abs(delta.x) > threshold && abs(delta.x) > abs(delta.y) && delta.x < 0 && startPage == lastPage -> onSwipePastEnd()
        }
    }
}

/**
 * 只在手指静止达到系统长按时长后回调 [onLongPress]，触发后消费后续事件，
 * 避免翻页器把松手当成点击。未触发长按时不消费任何事件，不影响原有点击与拖动翻页。
 */
internal suspend fun PointerInputScope.detectReaderTextLongPress(onLongPress: (Offset) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var latest = down
        val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var interrupted = false
            while (!interrupted) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size != 1) {
                    interrupted = true
                    break
                }
                val change = event.changes.single()
                if (change.id != down.id || !change.pressed ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                ) {
                    interrupted = true
                    break
                }
                latest = change
            }
            interrupted
        }
        if (interrupted != null) return@awaitEachGesture
        onLongPress(latest.position)
        var pressed = true
        while (pressed) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            pressed = event.changes.any { it.pressed }
            event.changes.forEach { it.consume() }
        }
    }
}
