package org.openreader.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openreader.core.model.LibraryDocument

class LibraryPresentationTest {

    @Test
    fun documentTitleRemovesOnlyFinalPdfExtension() {
        assertEquals("Mi libro", documentTitle("Mi libro.pdf"))
        assertEquals("Mi libro", documentTitle("Mi libro.PDF"))
        assertEquals("pdf.pdf", documentTitle("pdf.pdf.pdf"))
        assertEquals("Sin extensión", documentTitle("Sin extensión"))
    }

    @Test
    fun progressLabelHandlesUnreadAndPartialBooks() {
        assertEquals("Sin empezar", progressLabel(document(total = 0)))
        assertEquals("50% leído", progressLabel(document(index = 9, total = 20)))
    }

    @Test
    fun progressLabelClampsInconsistentStoredValues() {
        assertEquals("1% leído", progressLabel(document(index = -5, total = 20)))
        assertEquals("100% leído", progressLabel(document(index = 50, total = 20)))
    }

    private fun document(index: Int = 0, total: Int) = LibraryDocument(
        fileHash = "hash",
        fileName = "Libro.pdf",
        contentUri = "uri",
        lastOpenedTimestamp = 0L,
        paragraphIndex = index,
        totalParagraphs = total
    )
}
