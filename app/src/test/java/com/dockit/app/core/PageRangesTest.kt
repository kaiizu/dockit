package com.dockit.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PageRangesTest {

    @Test
    fun parsesSingleRangeAndIndividualPages() {
        assertEquals(listOf(1, 2, 3, 5), PageRanges.parse("1-3, 5", 10))
    }

    @Test
    fun sortsAndDeduplicatesPages() {
        assertEquals(listOf(2, 3, 4, 7), PageRanges.parse("4, 2-3, 7, 2", 10))
    }

    @Test
    fun rejectsOutOfBoundsPages() {
        assertThrows(ToolException::class.java) {
            PageRanges.parse("11", 10)
        }
    }

    @Test
    fun rejectsReversedRanges() {
        assertThrows(ToolException::class.java) {
            PageRanges.parse("5-2", 10)
        }
    }

    @Test
    fun formatsPreviewWithConsecutiveRanges() {
        assertEquals("1-3, 5, 8-10", PageRanges.formatPreview(listOf(1, 2, 3, 5, 8, 9, 10)))
    }

    @Test
    fun distributesPagesEvenly() {
        assertEquals(listOf("1-6", "7-12"), PageRanges.distribute(12, 2))
        assertEquals(listOf("1-4", "5-8", "9-12"), PageRanges.distribute(12, 3))
        assertEquals(listOf("1-3", "4-5"), PageRanges.distribute(5, 2))
        assertEquals(listOf("1", "2", "3"), PageRanges.distribute(3, 5))
    }
}
