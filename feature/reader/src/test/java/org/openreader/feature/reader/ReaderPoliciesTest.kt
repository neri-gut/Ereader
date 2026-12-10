package org.openreader.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPoliciesTest {

    @Test
    fun highlightRangeIsClampedToText() {
        assertEquals(HighlightRange(4, 9), highlightRange(10, 4, 9))
        assertEquals(HighlightRange(0, 10), highlightRange(10, -3, 20))
    }

    @Test
    fun invertedHighlightBecomesEmptyAtSafeStart() {
        assertEquals(HighlightRange(6, 6), highlightRange(10, 6, 2))
        assertEquals(HighlightRange(10, 10), highlightRange(10, 20, 30))
    }

    @Test
    fun emptyTextOnlyAcceptsEmptyRange() {
        assertEquals(HighlightRange(0, 0), highlightRange(0, 3, 5))
    }

    @Test
    fun autoScrollOnlyRunsForNewOffscreenParagraph() {
        assertTrue(shouldAutoScroll(5, 4, setOf(0, 1), 10))
        assertFalse(shouldAutoScroll(5, 4, setOf(4, 5), 10))
        assertFalse(shouldAutoScroll(5, 5, emptySet(), 10))
    }

    @Test
    fun autoScrollRejectsInvalidParagraphs() {
        assertFalse(shouldAutoScroll(-1, 0, emptySet(), 10))
        assertFalse(shouldAutoScroll(10, 4, emptySet(), 10))
        assertFalse(shouldAutoScroll(0, -1, emptySet(), 0))
    }
}
