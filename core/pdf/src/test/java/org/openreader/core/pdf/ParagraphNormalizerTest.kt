package org.openreader.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParagraphNormalizerTest {

    @Test
    fun dehyphenatesLineBreaks() {
        val joined = ParagraphNormalizer.dehyphenate("infor-", "mación")
        assertEquals("información", joined)
    }

    @Test
    fun stripsRepeatedHeadersAndPageNumbers() {
        val pages = listOf(
            PageText(1, "OpenReader\nIntroducción al texto continuo.\n\nSegundo párrafo de la página uno.\n1"),
            PageText(2, "OpenReader\nContinuación del relato con más contenido útil.\n2"),
            PageText(3, "OpenReader\nCierre del documento sin marcas de agua.\n3")
        )
        val paragraphs = ParagraphNormalizer.normalize(pages)
        assertTrue(paragraphs.none { it.text.contains("OpenReader") })
        assertTrue(paragraphs.none { it.text == "1" || it.text == "2" || it.text == "3" })
        assertEquals(paragraphs.indices.toList(), paragraphs.map { it.id })
        assertTrue(paragraphs.any { it.text.contains("Introducción") })
    }

    @Test
    fun joinsWrappedLinesInsideParagraph() {
        val joined = ParagraphNormalizer.joinLines(
            listOf(
                "Este es un párrafo que continúa",
                "en la línea siguiente sin punto."
            )
        )
        assertEquals(
            "Este es un párrafo que continúa en la línea siguiente sin punto.",
            joined
        )
    }

    @Test
    fun singleLineBreaksStayInTheSameParagraph() {
        val chunk = ParagraphNormalizer.processPage(
            "Primera oración termina aquí.\nSegunda oración empieza con mayúscula.\nY sigue el mismo párrafo.",
            emptySet(),
            ""
        )
        assertEquals(
            listOf("Primera oración termina aquí. Segunda oración empieza con mayúscula. Y sigue el mismo párrafo."),
            chunk.paragraphs
        )
    }

    @Test
    fun keepsParagraphsSeparatedByBlankLines() {
        val chunk = ParagraphNormalizer.processPage(
            "Uno dos tres.\n\nCuatro cinco seis.",
            emptySet(),
            ""
        )
        assertEquals(listOf("Uno dos tres.", "Cuatro cinco seis."), chunk.paragraphs)
        assertEquals("", chunk.carry)
    }

    @Test
    fun wrappedLinesStayInsideTheSameParagraph() {
        val chunk = ParagraphNormalizer.processPage(
            "Este es un párrafo que continúa\nen la línea siguiente sin punto final.",
            emptySet(),
            ""
        )
        assertEquals(
            listOf("Este es un párrafo que continúa en la línea siguiente sin punto final."),
            chunk.paragraphs
        )
        assertEquals("", chunk.carry)
    }

    @Test
    fun unfinishedParagraphIsCarriedToTheNextPage() {
        val chunk = ParagraphNormalizer.processPage(
            "La frase sigue\nsin terminar",
            emptySet(),
            ""
        )
        assertTrue(chunk.paragraphs.isEmpty())
        assertEquals("La frase sigue sin terminar", chunk.carry)
    }

    @Test
    fun keepsSentenceBoundariesAsSeparateLines() {
        val joined = ParagraphNormalizer.joinLines(
            listOf(
                "Primera oración termina aquí.",
                "Segunda oración empieza con mayúscula."
            )
        )
        assertEquals(
            "Primera oración termina aquí.\nSegunda oración empieza con mayúscula.",
            joined
        )
    }

    @Test
    fun unfinishedBlockIsJoinedInsteadOfEmittedAsSmallParagraph() {
        val chunk = ParagraphNormalizer.processPage(
            "Este párrafo necesita\ncontinuar\n\nEn el siguiente bloque.",
            emptySet(),
            ""
        )
        assertEquals(
            listOf("Este párrafo necesita continuar En el siguiente bloque."),
            chunk.paragraphs
        )
        assertEquals("", chunk.carry)
    }

    @Test
    fun standaloneHeadingIsNotMergedWithBody() {
        val chunk = ParagraphNormalizer.processPage(
            "Introducción\n\nEl contenido desarrolla el tema completo.",
            emptySet(),
            ""
        )
        assertEquals(
            listOf("Introducción", "El contenido desarrolla el tema completo."),
            chunk.paragraphs
        )
    }

    @Test
    fun carryJoinsUppercaseContinuationOnNextPage() {
        val first = ParagraphNormalizer.processPage(
            "El párrafo comienza aquí\nContinúa en la página siguiente",
            emptySet(),
            ""
        )
        val second = ParagraphNormalizer.processPage(
            "Y termina correctamente.",
            emptySet(),
            first.carry
        )
        assertEquals(
            listOf("El párrafo comienza aquí Continúa en la página siguiente Y termina correctamente."),
            second.paragraphs
        )
    }

    @Test
    fun emptyPageKeepsIncompleteCarry() {
        val chunk = ParagraphNormalizer.processPage("", emptySet(), "Una frase incompleta")
        assertTrue(chunk.paragraphs.isEmpty())
        assertEquals("Una frase incompleta", chunk.carry)
    }

    @Test
    fun uppercaseWrappedLineIsNotStandaloneHeading() {
        val chunk = ParagraphNormalizer.processPage(
            "Contento, me enderecé en la silla de montar y le di a\n\n" +
                "Chickadee una palmadita suave en el cuello antes de\n\n" +
                "girarme para echar un vistazo a mi pequeño grupo.",
            emptySet(),
            ""
        )
        assertEquals(
            listOf(
                "Contento, me enderecé en la silla de montar y le di a " +
                    "Chickadee una palmadita suave en el cuello antes de " +
                    "girarme para echar un vistazo a mi pequeño grupo."
            ),
            chunk.paragraphs
        )
    }

    @Test
    fun lowercaseFragmentIsNotTreatedAsHeading() {
        val chunk = ParagraphNormalizer.processPage("fragmento incompleto", emptySet(), "")
        assertTrue(chunk.paragraphs.isEmpty())
        assertEquals("fragmento incompleto", chunk.carry)
    }
}
