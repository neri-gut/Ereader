package org.openreader.feature.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.openreader.core.database.DocumentIdHasher
import org.openreader.core.database.ProgressRepository
import org.openreader.core.model.LibraryDocument
import org.openreader.core.model.ReadingProgress
import org.openreader.core.pdf.ParagraphTextCache
import org.openreader.core.pdf.PdfTextExtractor

class LibraryViewModel(
    private val progressRepository: ProgressRepository,
    private val hasher: DocumentIdHasher,
    private val paragraphCache: ParagraphTextCache
) : ViewModel() {

    val documents: StateFlow<List<LibraryDocument>> = progressRepository
        .observeLibrary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun importDocument(
        context: Context,
        uri: Uri,
        displayName: String,
        openWhenReady: ((LibraryDocument) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            persistReadPermission(context.contentResolver, uri)
            val size = queryFileSize(context.contentResolver, uri)
            val hash = context.contentResolver.openInputStream(uri)?.use { hasher.hash(it, size) }
                ?: return@launch
            PdfCoverLoader.invalidate(context, hash, uri.toString())
            val existing = progressRepository.getProgress(hash)
            val progress = existing?.copy(
                fileName = displayName,
                lastReadTimestamp = System.currentTimeMillis()
            ) ?: ReadingProgress(
                fileHash = hash,
                fileName = displayName,
                paragraphIndex = 0,
                charOffset = 0,
                totalParagraphs = 0
            )
            progressRepository.saveProgress(progress, uri.toString())
            val saved = progressRepository.getDocument(hash) ?: LibraryDocument(
                fileHash = hash,
                fileName = displayName,
                contentUri = uri.toString(),
                lastOpenedTimestamp = System.currentTimeMillis()
            )
            openWhenReady?.let { callback ->
                launch(Dispatchers.Main) { callback(saved) }
            }
        }
    }

    fun importDocuments(
        context: Context,
        uris: List<Uri>,
        openFirst: ((LibraryDocument) -> Unit)? = null
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            uris.forEachIndexed { index, uri ->
                val name = queryDisplayName(context.contentResolver, uri)
                persistReadPermission(context.contentResolver, uri)
                val size = queryFileSize(context.contentResolver, uri)
                val hash = context.contentResolver.openInputStream(uri)?.use { hasher.hash(it, size) }
                    ?: return@forEachIndexed
                PdfCoverLoader.invalidate(context, hash, uri.toString())
                val existing = progressRepository.getProgress(hash)
                val progress = existing?.copy(
                    fileName = name,
                    lastReadTimestamp = System.currentTimeMillis()
                ) ?: ReadingProgress(
                    fileHash = hash,
                    fileName = name,
                    paragraphIndex = 0,
                    charOffset = 0,
                    totalParagraphs = 0
                )
                progressRepository.saveProgress(progress, uri.toString())
                if (index == 0 && openFirst != null) {
                    val saved = progressRepository.getDocument(hash) ?: LibraryDocument(
                        fileHash = hash,
                        fileName = name,
                        contentUri = uri.toString(),
                        lastOpenedTimestamp = System.currentTimeMillis()
                    )
                    launch(Dispatchers.Main) { openFirst(saved) }
                }
            }
        }
    }

    fun importTree(context: Context, treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            persistReadPermission(context.contentResolver, treeUri)
            listPdfsInTree(context.contentResolver, treeUri).forEach { doc ->
                persistReadPermission(context.contentResolver, doc.uri)
                importDocument(context, doc.uri, doc.displayName)
            }
        }
    }

    fun toggleFavorite(document: LibraryDocument) {
        viewModelScope.launch(Dispatchers.IO) {
            progressRepository.setFavorite(document.fileHash, !document.isFavorite)
        }
    }

    fun remove(context: Context, fileHash: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val document = progressRepository.getDocument(fileHash)
            if (document != null) {
                val uri = Uri.parse(document.contentUri)
                PdfCoverLoader.invalidate(context, fileHash, document.contentUri)
                PdfTextExtractor.deleteMaterialized(context, uri)
                releaseReadPermission(context.contentResolver, uri)
            }
            paragraphCache.remove(fileHash)
            progressRepository.remove(fileHash)
        }
    }

    class Factory(
        private val progressRepository: ProgressRepository,
        private val hasher: DocumentIdHasher,
        private val paragraphCache: ParagraphTextCache
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(progressRepository, hasher, paragraphCache) as T
        }
    }
}
