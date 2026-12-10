package org.openreader.feature.reader

import org.openreader.core.model.TTSConfig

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

internal fun brightnessAfterDrag(current: Float, upwardDelta: Float, availableHeight: Float): Float {
    if (availableHeight <= 0f) return current
    return (current + upwardDelta / availableHeight).coerceIn(0.05f, 1f)
}

internal fun speechRateAfterDrag(current: Float, dragDelta: Float, availableWidth: Float): Float {
    if (availableWidth <= 0f) return current
    val range = TTSConfig.MAX_SPEECH_RATE - TTSConfig.MIN_SPEECH_RATE
    return (current + dragDelta / availableWidth * range).coerceIn(
        TTSConfig.MIN_SPEECH_RATE,
        TTSConfig.MAX_SPEECH_RATE
    )
}
