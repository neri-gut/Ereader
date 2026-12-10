package org.openreader.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.openreader.core.model.LibraryDocument

private enum class LibraryFilter { ALL, RECENT, FAVORITES }

@Composable
fun LibraryScreen(
    documents: List<LibraryDocument>,
    onOpenDocument: (LibraryDocument) -> Unit,
    onImportUri: (Uri, String) -> Unit,
    onImportQuiet: (Uri, String) -> Unit = onImportUri,
    onImportTree: (Uri) -> Unit,
    onToggleFavorite: (LibraryDocument) -> Unit,
    onRemove: (String) -> Unit,
    showPageTitle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }
    var addMenu by rememberSaveable { mutableStateOf(false) }
    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context.contentResolver, uri)
            onImportUri(uri, name)
        }
    }
    val openMultiple = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEachIndexed { index, uri ->
            val name = queryDisplayName(context.contentResolver, uri)
            if (index == 0) onImportUri(uri, name) else onImportQuiet(uri, name)
        }
    }
    val openTree = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onImportTree(uri)
    }

    val filtered = remember(documents, query, filter) {
        val now = System.currentTimeMillis()
        val week = 7L * 24 * 60 * 60 * 1000
        documents.filter { doc ->
            val matchesQuery = query.isBlank() ||
                doc.fileName.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.FAVORITES -> doc.isFavorite
                LibraryFilter.RECENT -> now - doc.lastOpenedTimestamp <= week
            }
            matchesQuery && matchesFilter
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (showPageTitle) {
                Text(
                    text = "Biblioteca",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp)
                )
            }
            if (documents.isNotEmpty()) {
                Text(
                    text = "${documents.size} documentos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp)
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(max = 56.dp),
                placeholder = { Text("Buscar por título") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == LibraryFilter.ALL,
                    onClick = { filter = LibraryFilter.ALL },
                    label = { Text("Todos") }
                )
                FilterChip(
                    selected = filter == LibraryFilter.RECENT,
                    onClick = { filter = LibraryFilter.RECENT },
                    label = { Text("Recientes") }
                )
                FilterChip(
                    selected = filter == LibraryFilter.FAVORITES,
                    onClick = { filter = LibraryFilter.FAVORITES },
                    label = { Text("Favoritos") }
                )
            }
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (documents.isEmpty()) {
                            "Tu biblioteca está vacía.\nPulsa + para añadir un PDF."
                        } else {
                            "Nada coincide con este filtro."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(32.dp)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filtered,
                        key = { "${it.fileHash}:${it.contentUri}" },
                        contentType = { "book" }
                    ) { doc ->
                        BookCard(
                            document = doc,
                            onOpen = { onOpenDocument(doc) },
                            onFavorite = { onToggleFavorite(doc) },
                            onRemove = { onRemove(doc.fileHash) }
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Añadir un PDF") },
                    onClick = {
                        addMenu = false
                        openDocument.launch(arrayOf("application/pdf"))
                    }
                )
                DropdownMenuItem(
                    text = { Text("Añadir varios PDFs") },
                    onClick = {
                        addMenu = false
                        openMultiple.launch(arrayOf("application/pdf"))
                    }
                )
                DropdownMenuItem(
                    text = { Text("Carpeta (si el sistema lo permite)") },
                    onClick = {
                        addMenu = false
                        openTree.launch(null)
                    }
                )
            }
            FloatingActionButton(onClick = { addMenu = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Añadir PDF")
            }
        }
    }
}

@Composable
private fun BookCard(
    document: LibraryDocument,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onRemove: () -> Unit
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.clickable(onClick = onOpen)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            CoverImage(document)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(onClick = onFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (document.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (document.isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable { menu = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Opciones del documento",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Quitar de la biblioteca") },
                        onClick = {
                            menu = false
                            onRemove()
                        }
                    )
                }
            }
            if (document.totalParagraphs > 0) {
                LinearProgressIndicator(
                    progress = {
                        ((document.paragraphIndex + 1).toFloat() / document.totalParagraphs)
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.35f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = documentTitle(document.fileName),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2
        )
        Text(
            text = progressLabel(document),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CoverImage(document: LibraryDocument) {
    val context = LocalContext.current
    var bitmap by remember(document.fileHash, document.contentUri) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(document.fileHash, document.contentUri) {
        bitmap = null
        if (document.fileHash.isNotBlank() && document.contentUri.isNotBlank()) {
            bitmap = PdfCoverLoader.load(context, document.contentUri, document.fileHash)
        }
    }
    val cover = bitmap
    if (cover != null) {
        Image(
            bitmap = cover.asImageBitmap(),
            contentDescription = documentTitle(document.fileName),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = document.fileName.take(2).uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.headlineMedium
            )
        }
    }
}

internal fun documentTitle(fileName: String): String =
    fileName.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")

internal fun progressLabel(document: LibraryDocument): String {
    if (document.totalParagraphs <= 0) return "Sin empezar"
    val percent = ((document.paragraphIndex + 1) * 100 / document.totalParagraphs).coerceIn(1, 100)
    return "$percent% leído"
}
