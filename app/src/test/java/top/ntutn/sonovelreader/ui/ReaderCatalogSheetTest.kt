package top.ntutn.sonovelreader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderCatalogSheetTest {
    private val expandedHeight = 1000f
    private val halfHeight = expandedHeight * CATALOG_SHEET_HALF_HEIGHT_FRACTION
    private val flingThreshold = 800f

    @Test
    fun halfExpandedHeightIsTallerThanDefaultHalfScreen() {
        assertTrue(CATALOG_SHEET_HALF_HEIGHT_FRACTION > 0.6f)
        assertTrue(CATALOG_SHEET_HALF_HEIGHT_FRACTION < 0.85f)
        assertEquals(0f, catalogSheetDetentHeight(CatalogSheetDetent.HIDDEN, halfHeight, expandedHeight), 0.01f)
        assertEquals(halfHeight, catalogSheetDetentHeight(CatalogSheetDetent.HALF_EXPANDED, halfHeight, expandedHeight), 0.01f)
        assertEquals(expandedHeight, catalogSheetDetentHeight(CatalogSheetDetent.EXPANDED, halfHeight, expandedHeight), 0.01f)
    }

    @Test
    fun upwardFlingStepsUpOneDetent() {
        assertEquals(
            CatalogSheetDetent.EXPANDED,
            resolveCatalogSheetDetent(halfHeight + 20f, -1200f, halfHeight, expandedHeight, flingThreshold),
        )
        assertEquals(
            CatalogSheetDetent.HALF_EXPANDED,
            resolveCatalogSheetDetent(halfHeight - 100f, -1200f, halfHeight, expandedHeight, flingThreshold),
        )
    }

    @Test
    fun downwardFlingStepsDownOneDetent() {
        assertEquals(
            CatalogSheetDetent.HALF_EXPANDED,
            resolveCatalogSheetDetent(expandedHeight - 40f, 1200f, halfHeight, expandedHeight, flingThreshold),
        )
        assertEquals(
            CatalogSheetDetent.HIDDEN,
            resolveCatalogSheetDetent(halfHeight - 20f, 1200f, halfHeight, expandedHeight, flingThreshold),
        )
    }

    @Test
    fun slowReleaseSnapsByPositionThresholds() {
        assertEquals(
            CatalogSheetDetent.EXPANDED,
            resolveCatalogSheetDetent(900f, 0f, halfHeight, expandedHeight, flingThreshold),
        )
        assertEquals(
            CatalogSheetDetent.HALF_EXPANDED,
            resolveCatalogSheetDetent(760f, 0f, halfHeight, expandedHeight, flingThreshold),
        )
        assertEquals(
            CatalogSheetDetent.HALF_EXPANDED,
            resolveCatalogSheetDetent(halfHeight * 0.8f, 0f, halfHeight, expandedHeight, flingThreshold),
        )
        assertEquals(
            CatalogSheetDetent.HIDDEN,
            resolveCatalogSheetDetent(halfHeight * 0.5f, 0f, halfHeight, expandedHeight, flingThreshold),
        )
    }
}
