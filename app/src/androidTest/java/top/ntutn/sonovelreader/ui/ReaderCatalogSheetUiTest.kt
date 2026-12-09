package top.ntutn.sonovelreader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReaderCatalogSheetUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun scrollingListAndTabBarDoesNotResizeSheetWhileHandleControlsThreeDetents() {
        var visible by mutableStateOf(true)
        var tab by mutableIntStateOf(0)
        val tocListState = androidx.compose.foundation.lazy.LazyListState()
        val bookmarkListState = androidx.compose.foundation.lazy.LazyListState()

        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().testTag("sheet-host")) {
                    if (visible) {
                        ReaderCatalogSheet(onDismissRequest = { visible = false }) {
                            TabRow(selectedTabIndex = tab, modifier = Modifier.testTag("sheet-tabs")) {
                                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("目录") })
                                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("书签") })
                            }
                            if (tab == 0) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("sheet-toc-list"),
                                    state = tocListState,
                                ) {
                                    items(60) { index ->
                                        Text("第 ${index + 1} 章", Modifier.fillMaxWidth().padding(16.dp))
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("sheet-bookmark-list"),
                                    state = bookmarkListState,
                                ) {
                                    items(40) { index ->
                                        Text("书签 ${index + 1}", Modifier.fillMaxWidth().padding(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        rule.waitForIdle()
        val hostBounds = rule.onNodeWithTag("sheet-host").getUnclippedBoundsInRoot()
        val initialSheet = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        val hostHeight = hostBounds.bottom - hostBounds.top
        val initialHeight = initialSheet.bottom - initialSheet.top
        val ratio = initialHeight.value / hostHeight.value
        assertTrue("Expected taller half-expanded sheet, got ratio=$ratio", ratio in 0.60f..0.82f)

        // Swiping the catalog list up scrolls the list without expanding the sheet.
        rule.onNodeWithTag("sheet-toc-list").performTouchInput { swipeUp() }
        rule.waitForIdle()
        val afterTocScroll = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        assertEquals(initialHeight.value, (afterTocScroll.bottom - afterTocScroll.top).value, 2f)
        assertTrue("Expected catalog list to scroll", tocListState.firstVisibleItemIndex > 0)

        // Swiping down on the catalog list back past top does not collapse or dismiss the sheet.
        rule.onNodeWithTag("sheet-toc-list").performTouchInput { swipeDown() }
        rule.onNodeWithTag("sheet-toc-list").performTouchInput { swipeDown() }
        rule.waitForIdle()
        assertTrue(visible)
        val afterTocPullDown = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        assertEquals(initialHeight.value, (afterTocPullDown.bottom - afterTocPullDown.top).value, 2f)

        // Swiping on the tab row does not resize or dismiss the sheet.
        rule.onNodeWithTag("sheet-tabs").performTouchInput { swipeUp() }
        rule.waitForIdle()
        val afterTabSwipe = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        assertEquals(initialHeight.value, (afterTabSwipe.bottom - afterTabSwipe.top).value, 2f)

        // Bookmark tab follows the exact same scroll isolation rule.
        rule.runOnIdle { tab = 1 }
        rule.waitForIdle()
        rule.onNodeWithTag("sheet-bookmark-list").performTouchInput { swipeUp() }
        rule.waitForIdle()
        val afterBookmarkScroll = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        assertEquals(initialHeight.value, (afterBookmarkScroll.bottom - afterBookmarkScroll.top).value, 2f)
        assertTrue("Expected bookmark list to scroll", bookmarkListState.firstVisibleItemIndex > 0)

        // Dragging handle up expands the sheet to full detent.
        rule.onNodeWithTag(CATALOG_SHEET_HANDLE_TAG).performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 500f, durationMillis = 150)
        }
        rule.waitForIdle()
        val expandedSheet = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        val expandedHeight = expandedSheet.bottom - expandedSheet.top
        assertTrue("Expected expanded sheet ($expandedHeight) > half ($initialHeight)", expandedHeight > initialHeight + 40.dp)

        // Dragging handle down from expanded returns to half-expanded detent.
        rule.onNodeWithTag(CATALOG_SHEET_HANDLE_TAG).performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 350f, durationMillis = 150)
        }
        rule.waitForIdle()
        assertTrue(visible)
        val backToHalf = rule.onNodeWithTag(CATALOG_SHEET_SURFACE_TAG).getUnclippedBoundsInRoot()
        assertEquals(initialHeight.value, (backToHalf.bottom - backToHalf.top).value, 4f)

        // Dragging handle down from half-expanded dismisses the sheet.
        rule.onNodeWithTag(CATALOG_SHEET_HANDLE_TAG).performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 500f, durationMillis = 150)
        }
        rule.waitForIdle()
        assertFalse(visible)
    }

    @Test
    fun scrimTapDismissesSheetWithoutTriggeringOnSheetBodyTap() {
        var visible by mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    if (visible) {
                        ReaderCatalogSheet(onDismissRequest = { visible = false }) {
                            Box(Modifier.fillMaxWidth().height(200.dp).testTag("empty-body"))
                        }
                    }
                }
            }
        }

        rule.waitForIdle()
        rule.onNodeWithTag("empty-body").performTouchInput { click(center) }
        rule.waitForIdle()
        assertTrue(visible)

        rule.onNodeWithTag(CATALOG_SHEET_SCRIM_TAG).performTouchInput {
            click(Offset(centerX, 24f))
        }
        rule.waitForIdle()
        assertFalse(visible)
    }
}
