package org.openreader.core.database

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openreader.core.model.ReadingProgress

class ReadingProgressEntityTest {

    @Test
    fun progressRoundTripKeepsParagraphAndPausedOffset() {
        val progress = ReadingProgress(
            fileHash = "book-hash",
            fileName = "Libro.pdf",
            paragraphIndex = 7,
            charOffset = 42,
            totalParagraphs = 20,
            lastReadTimestamp = 1234L
        )
        val entity = ReadingProgressEntity.from(progress, "content://book", isFavorite = true)

        assertEquals(progress, entity.toProgress())
        assertEquals("content://book", entity.contentUri)
        assertEquals(true, entity.isFavorite)
    }

    @Test
    fun libraryMappingDoesNotExposeOffsetAsParagraph() {
        val progress = ReadingProgress("hash", "Libro", 5, 99, 12, 5678L)
        val document = ReadingProgressEntity.from(progress, "uri").toLibraryDocument()

        assertEquals(5, document.paragraphIndex)
        assertEquals(12, document.totalParagraphs)
        assertEquals(5678L, document.lastOpenedTimestamp)
    }
}
