package org.openreader.core.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfParagraphFixtureTest {

    @Test
    fun realPdfKeepsWrappedSentencesInTheSameParagraph() {
        val resource = requireNotNull(javaClass.getResourceAsStream("/fixtures/paragraph-regression.pdf"))
        resource.use { input ->
            PDDocument.load(input).use { document ->
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    paragraphEnd = "\n\n"
                }
                var matched = false
                for (page in 1..minOf(10, document.numberOfPages)) {
                    stripper.startPage = page
                    stripper.endPage = page
                    val raw = stripper.getText(document)
                    if (!raw.contains("Levanté el torso")) continue
                    val chunk = ParagraphNormalizer.processPage(raw, emptySet(), "")
                    matched = (chunk.paragraphs + chunk.carry).any { paragraph ->
                        paragraph.startsWith("Levanté el torso") &&
                            paragraph.contains("Me dolía todo el cuerpo.")
                    }
                    break
                }
                assertTrue(matched)
            }
        }
    }
}
