package org.openreader.feature.reader

internal data class HighlightRange(val start: Int, val end: Int)

internal fun highlightRange(textLength: Int, start: Int, end: Int): HighlightRange {
    val safeStart = start.coerceIn(0, textLength)
    return HighlightRange(safeStart, end.coerceIn(safeStart, textLength))
}

internal fun shouldAutoScroll(
    currentParagraph: Int,
    previousParagraph: Int,
    visibleParagraphs: Set<Int>,
    paragraphCount: Int
): Boolean = currentParagraph != previousParagraph &&
    currentParagraph in 0 until paragraphCount &&
    currentParagraph !in visibleParagraphs
