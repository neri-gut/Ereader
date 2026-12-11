package org.openreader.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.openreader.app.ui.SettingsScreen
import org.openreader.app.ui.theme.OpenReaderTheme
import org.openreader.core.model.TTSEngineType
import org.openreader.core.model.ThemeType
import org.openreader.feature.downloader.DownloaderScreen
import org.openreader.feature.downloader.DownloaderViewModel
import org.openreader.feature.library.LibraryScreen
import org.openreader.feature.library.LibraryViewModel
import org.openreader.feature.reader.ReaderScreen
import org.openreader.feature.reader.ReaderViewModel
import org.openreader.feature.updater.UpdateViewModel

private enum class AppTab {
    LIBRARY,
    READER,
    VOICES,
    SETTINGS
}

private val appStackSaver = listSaver<List<AppTab>, String>(
    save = { tabs -> tabs.map { it.name } },
    restore = { saved -> saved.map { AppTab.valueOf(it) } }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenReaderApp(
    container: AppContainer,
    widthSizeClass: WindowWidthSizeClass
) {
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    fun ensurePlaybackNotification() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    var stack by rememberSaveable(stateSaver = appStackSaver) {
        mutableStateOf(listOf(AppTab.LIBRARY))
    }
    val tab = stack.last()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val libraryViewModel: LibraryViewModel = viewModel(factory = container.libraryFactory)
    val readerViewModel: ReaderViewModel = viewModel(factory = container.readerFactory)
    val downloaderViewModel: DownloaderViewModel = viewModel(factory = container.downloaderFactory)
    val updateViewModel: UpdateViewModel = viewModel(factory = container.updateFactory)
    val documents by libraryViewModel.documents.collectAsStateWithLifecycle()
    val theme by readerViewModel.theme.collectAsStateWithLifecycle()
    val ttsConfig by readerViewModel.ttsConfig.collectAsStateWithLifecycle()
    val readerState by readerViewModel.uiState.collectAsStateWithLifecycle()
    val screenBrightness by readerViewModel.screenBrightness.collectAsStateWithLifecycle()
    val bookOpen = readerState.fileName.isNotBlank()
    LaunchedEffect(bookOpen) {
        if (!bookOpen && stack.any { it == AppTab.READER }) {
            stack = stack.filter { it != AppTab.READER }.ifEmpty { listOf(AppTab.LIBRARY) }
        }
    }
    val view = LocalView.current
    val immersive = tab == AppTab.READER && !readerState.chromeVisible
    DisposableEffect(immersive, theme.type) {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        val lightBars = theme.type != ThemeType.NIGHT
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }

    fun openBook() {
        stack = listOf(AppTab.LIBRARY, AppTab.READER)
    }

    fun goTo(destination: AppTab) {
        stack = when (destination) {
            AppTab.LIBRARY -> listOf(AppTab.LIBRARY)
            AppTab.READER -> if (bookOpen) {
                listOf(AppTab.LIBRARY, AppTab.READER)
            } else {
                listOf(AppTab.LIBRARY)
            }
            AppTab.VOICES, AppTab.SETTINGS -> {
                val root = if (bookOpen) {
                    listOf(AppTab.LIBRARY, AppTab.READER)
                } else {
                    listOf(AppTab.LIBRARY)
                }
                root + destination
            }
        }
        closeDrawer()
    }

    fun push(destination: AppTab) {
        if (stack.last() != destination) stack = stack + destination
        closeDrawer()
    }

    val readerChrome = tab == AppTab.READER && readerState.chromeVisible
    BackHandler(enabled = readerChrome || (stack.size > 1 && !drawerState.isOpen)) {
        when {
            readerChrome -> readerViewModel.hideChrome()
            stack.size > 1 -> stack = stack.dropLast(1)
        }
    }
    BackHandler(enabled = drawerState.isOpen) { closeDrawer() }

    OpenReaderTheme(themeType = theme.type) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = tab != AppTab.READER || readerState.chromeVisible || drawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.widthIn(max = 320.dp)
                ) {
                    Text(
                        text = "OpenReader",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp)
                    )
                    DrawerDestination(
                        label = "Biblioteca",
                        icon = Icons.Filled.Home,
                        selected = tab == AppTab.LIBRARY,
                        onClick = { goTo(AppTab.LIBRARY) }
                    )
                    DrawerDestination(
                        label = "Seguir leyendo",
                        icon = Icons.Filled.PlayArrow,
                        selected = tab == AppTab.READER,
                        enabled = bookOpen,
                        onClick = { goTo(AppTab.READER) }
                    )
                    DrawerDestination(
                        label = "Voces",
                        icon = Icons.AutoMirrored.Filled.List,
                        selected = tab == AppTab.VOICES,
                        onClick = { goTo(AppTab.VOICES) }
                    )
                    DrawerDestination(
                        label = "Ajustes",
                        icon = Icons.Filled.Settings,
                        selected = tab == AppTab.SETTINGS,
                        onClick = { goTo(AppTab.SETTINGS) }
                    )
                }
            }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (tab == AppTab.READER) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    ScaffoldDefaults.contentWindowInsets
                },
                topBar = {
                    if (tab != AppTab.READER) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                                actionIconContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            title = {
                                Text(
                                    when (tab) {
                                        AppTab.LIBRARY -> "Biblioteca"
                                        AppTab.VOICES -> "Voces"
                                        AppTab.SETTINGS -> "Ajustes"
                                        AppTab.READER -> "Lector"
                                    }
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Menú")
                                }
                            },
                            actions = {
                                if (tab == AppTab.VOICES) {
                                    IconButton(onClick = downloaderViewModel::openAddSheet) {
                                        Icon(Icons.Filled.Add, contentDescription = "Añadir voz")
                                    }
                                }
                            }
                        )
                    }
                }
            ) { padding ->
                val contentModifier = if (tab == AppTab.READER) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxSize().padding(padding)
                }
                when (tab) {
                    AppTab.LIBRARY -> LibraryScreen(
                        documents = documents,
                        onOpenDocument = { doc ->
                            readerViewModel.open(context, Uri.parse(doc.contentUri), doc.fileName)
                            openBook()
                        },
                        onImportUri = { uri, name ->
                            libraryViewModel.importDocument(context, uri, name) { doc ->
                                readerViewModel.open(context, Uri.parse(doc.contentUri), doc.fileName)
                                openBook()
                            }
                        },
                        onImportQuiet = { uri, name ->
                            libraryViewModel.importDocument(context, uri, name)
                        },
                        onImportTree = { uri -> libraryViewModel.importTree(context, uri) },
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onRemove = { fileHash ->
                            if (readerState.fileHash == fileHash) readerViewModel.stop()
                            libraryViewModel.remove(context, fileHash)
                        },
                        showPageTitle = false,
                        modifier = contentModifier
                    )
                    AppTab.READER -> {
                        val audio by readerViewModel.audioState.collectAsStateWithLifecycle()
                        ReaderScreen(
                            state = readerState,
                            theme = theme,
                            ttsConfig = ttsConfig,
                            audioState = audio,
                            widthSizeClass = widthSizeClass,
                            voiceLabel = readerViewModel.voiceLabel(),
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onToggleNative = readerViewModel::toggleNativePdf,
                            onPdfPageMode = readerViewModel::setPdfPageMode,
                            onTtsChange = readerViewModel::updateTts,
                            onThemeChange = readerViewModel::updateTheme,
                            onPlay = {
                                ensurePlaybackNotification()
                                readerViewModel.play()
                            },
                            onPause = readerViewModel::pause,
                            onResume = readerViewModel::resume,
                            onPrevious = readerViewModel::skipPrevious,
                            onNext = readerViewModel::skipNext,
                            onOpenVoices = { push(AppTab.VOICES) },
                            onToggleTtsBar = readerViewModel::toggleTtsBar,
                            screenBrightness = screenBrightness,
                            onBrightnessChange = readerViewModel::updateBrightness,
                            onToggleChrome = readerViewModel::toggleChrome,
                            onShowChrome = readerViewModel::showChrome,
                            onHideChrome = readerViewModel::hideChrome,
                            onSelectParagraph = readerViewModel::selectParagraph,
                            modifier = contentModifier
                        )
                    }
                    AppTab.VOICES -> {
                        val downloaderState by downloaderViewModel.uiState.collectAsStateWithLifecycle()
                        DownloaderScreen(
                            state = downloaderState,
                            selectedVoiceId = ttsConfig.selectedVoiceId,
                            selectedSpeakerId = ttsConfig.speakerId,
                            onDownload = { id -> downloaderViewModel.startDownload(context, id) },
                            onSelectVoice = { voice, speaker ->
                                readerViewModel.updateTts(
                                    ttsConfig.copy(
                                        selectedVoiceId = voice.id,
                                        engineType = voice.engineType,
                                        speakerId = speaker
                                    )
                                )
                                if (bookOpen) {
                                    stack = listOf(AppTab.LIBRARY, AppTab.READER)
                                }
                            },
                            onDelete = { id ->
                                downloaderViewModel.delete(id)
                                if (ttsConfig.selectedVoiceId == id) {
                                    readerViewModel.updateTts(
                                        ttsConfig.copy(
                                            selectedVoiceId = org.openreader.core.model.TTSConfig.SYSTEM_VOICE_ID,
                                            engineType = TTSEngineType.SYSTEM,
                                            speakerId = 0
                                        )
                                    )
                                }
                            },
                            onPreview = { id, speaker -> downloaderViewModel.preview(id, speaker) },
                            onAddPiper = downloaderViewModel::addPiperVoice,
                            onImportLocal = { uri -> downloaderViewModel.importLocal(context, uri, "") },
                            onOpenAdd = downloaderViewModel::openAddSheet,
                            onCloseAdd = downloaderViewModel::closeAddSheet,
                            modifier = contentModifier
                        )
                    }
                    AppTab.SETTINGS -> {
                        val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(
                            theme = theme,
                            ttsConfig = ttsConfig,
                            neuralReady = readerViewModel.availableNeuralVoices().isNotEmpty(),
                            updateState = updateState,
                            expanded = widthSizeClass == WindowWidthSizeClass.Expanded,
                            onThemeChange = readerViewModel::updateTheme,
                            onTtsChange = readerViewModel::updateTts,
                            onOpenVoices = { push(AppTab.VOICES) },
                            onCheckUpdate = updateViewModel::check,
                            onDownloadUpdate = updateViewModel::download,
                            onInstallUpdate = updateViewModel::install,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerDestination(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val disabledContent = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        icon = { Icon(icon, contentDescription = null) },
        onClick = { if (enabled) onClick() },
        colors = if (enabled) {
            NavigationDrawerItemDefaults.colors()
        } else {
            NavigationDrawerItemDefaults.colors(
                unselectedTextColor = disabledContent,
                unselectedIconColor = disabledContent
            )
        },
        modifier = Modifier.semantics { if (!enabled) disabled() }
    )
}
