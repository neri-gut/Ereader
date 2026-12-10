package org.openreader.feature.downloader

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ArchiveExtractorTest {

    @Test
    fun rejectsSiblingDirectoryWithSamePrefix() {
        val root = Files.createTempDirectory("openreader-archive").toFile()
        val destination = File(root, "voice")
        val archive = File(root, "voice.tar.bz2")
        writeArchive(archive, "voice/../voice-leak/payload.onnx", "no")

        val error = runCatching {
            ArchiveExtractor.extractTarBz2(archive, destination)
        }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertFalse(File(root, "voice-leak/payload.onnx").exists())
    }

    @Test
    fun extractsNestedFileInsideDestination() {
        val root = Files.createTempDirectory("openreader-archive").toFile()
        val destination = File(root, "voice")
        val archive = File(root, "voice.tar.bz2")
        writeArchive(archive, "voice/models/model.onnx", "modelo")

        ArchiveExtractor.extractTarBz2(archive, destination)

        assertEquals("modelo", File(destination, "models/model.onnx").readText())
    }

    private fun writeArchive(archive: File, entryName: String, content: String) {
        val bytes = content.toByteArray()
        archive.outputStream().use { output ->
            BZip2CompressorOutputStream(output).use { bzip ->
                TarArchiveOutputStream(bzip).use { tar ->
                    val entry = TarArchiveEntry(entryName)
                    entry.size = bytes.size.toLong()
                    tar.putArchiveEntry(entry)
                    tar.write(bytes)
                    tar.closeArchiveEntry()
                    tar.finish()
                }
            }
        }
    }
}
