package org.openreader.core.tts

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.openreader.core.model.AudioState
import org.openreader.core.model.ParagraphData
import org.openreader.core.model.TTSConfig
import org.openreader.core.model.TTSEngineType
import java.io.File

class TtsController(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val neural = NeuralTtsEngine(defaultDispatcher)
    private val sink = AudioTrackSink()
    private val neuralQueue = TtsQueueManager(
        synthesizer = neural,
        sink = sink,
        defaultDispatcher = defaultDispatcher,
        ioDispatcher = ioDispatcher
    )
    private val systemEngine = SystemTtsEngine(context, ioDispatcher)
    private val media = ReadingMediaSession(context, object : ReadingMediaSession.Transport {
        override fun onMediaPlay() {
            when (_state.value) {
                is AudioState.Paused -> resume()
                is AudioState.Playing, is AudioState.Synthesizing -> Unit
                else -> play(currentIndex())
            }
        }

        override fun onMediaPause() {
            when (_state.value) {
                is AudioState.Playing, is AudioState.Synthesizing -> pause()
                else -> Unit
            }
        }

        override fun onMediaNext() = skipNext()
        override fun onMediaPrevious() = skipPrevious()
        override fun onMediaStop() = stop()
    })
    private var trackTitle: String = "OpenReader"
    private val navigator = PlaybackNavigator()

    private val _state = MutableStateFlow<AudioState>(AudioState.Idle)
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private var paragraphs: List<ParagraphData> = emptyList()
    private var config: TTSConfig = TTSConfig()
    private var previewJob: Job? = null
    private var modelsDir: File = File(context.filesDir, "models")
    @Volatile
    private var activeEngine: TTSEngineType = TTSEngineType.SYSTEM

    init {
        systemEngine.setCallbacks(
            onState = { audio ->
                if (activeEngine == TTSEngineType.SYSTEM) {
                    _state.value = audio
                }
            },
            onParagraphFinished = { finished ->
                if (activeEngine != TTSEngineType.SYSTEM) return@setCallbacks
                val prefetchIndex = finished + 2
                if (prefetchIndex < paragraphs.size) {
                    systemEngine.enqueue(paragraphs[prefetchIndex], prefetchIndex)
                } else if (finished + 1 >= paragraphs.size) {
                    _state.value = AudioState.Idle
                }
            }
        )
        scope.launch {
            neuralQueue.state.collect { neuralState ->
                if (activeEngine == TTSEngineType.SHERPA_ONNX_PIPER) {
                    _state.value = neuralState
                }
            }
        }
        scope.launch {
            _state.collect { state ->
                navigator.sync(state)
                media.onAudioState(state)
            }
        }
    }

    fun previewInstalled(modelDir: File, speakerId: Int, onFinished: () -> Unit = {}) {
        previewJob?.cancel()
        neuralQueue.pause()
        sink.stop()
        previewJob = scope.launch {
            try {
                neural.speakerId = speakerId
                neural.prepare(modelDir)
                if (!isActive) return@launch
                val buffer = neural.synthesize(0, "Esta es una muestra.", 1f)
                if (!isActive) return@launch
                sink.play(buffer) { _, _ -> }
            } finally {
                neural.speakerId = config.speakerId
                onFinished()
            }
        }
    }

    fun cancelPreview() {
        previewJob?.cancel()
        previewJob = null
        sink.stop()
        neural.speakerId = config.speakerId
    }

    fun setTrackTitle(title: String) {
        trackTitle = title.ifBlank { "OpenReader" }
        media.setTitle(trackTitle)
    }

    fun setModelsDir(dir: File) {
        modelsDir = dir
    }

    fun updateParagraphs(value: List<ParagraphData>) {
        paragraphs = value
        neuralQueue.updateParagraphs(value)
    }

    fun updateConfig(value: TTSConfig) {
        val engineChanged = value.engineType != config.engineType ||
            value.selectedVoiceId != config.selectedVoiceId ||
            value.speakerId != config.speakerId
        if (engineChanged) stop()
        config = value
        neuralQueue.setSpeechRate(value.speechRate)
        neural.speakerId = value.speakerId
        systemEngine.applyConfig(value)
    }

    fun play(startIndex: Int) {
        val start = navigator.moveTo(startIndex, paragraphs.size) ?: return
        stop()
        if (!media.tryAcquireFocus()) {
            _state.value = AudioState.Error("Otro audio está usando la salida")
            return
        }
        media.setTitle(trackTitle)
        when (config.engineType) {
            TTSEngineType.SHERPA_ONNX_PIPER -> {
                if (!isNeuralModelReady(config.selectedVoiceId)) {
                    _state.value = AudioState.Error("Descarga una voz neuronal en Voces antes de usarla")
                    return
                }
                activeEngine = TTSEngineType.SHERPA_ONNX_PIPER
                scope.launch {
                    try {
                        val dir = File(modelsDir, config.selectedVoiceId)
                        neural.prepare(dir)
                        neuralQueue.setSpeechRate(config.speechRate)
                        neuralQueue.play(start)
                    } catch (error: Throwable) {
                        _state.value = AudioState.Error(error.message ?: "Fallo del motor neuronal")
                    }
                }
            }
            TTSEngineType.SYSTEM -> playSystem(start)
        }
    }

    private fun playSystem(startIndex: Int) {
        activeEngine = TTSEngineType.SYSTEM
        scope.launch {
            try {
                systemEngine.awaitReadyOrThrow()
                systemEngine.applyConfig(config)
                systemEngine.speakQueue(paragraphs, startIndex, prefetchNext = true)
            } catch (error: Throwable) {
                _state.value = AudioState.Error(error.message ?: "TTS del sistema no disponible")
            }
        }
    }

    fun selectParagraph(index: Int) {
        val selection = navigator.select(index, _state.value, paragraphs.size) ?: return
        when (selection.action) {
            SelectionAction.PLAY -> play(selection.index)
            SelectionAction.PAUSE -> {
                systemEngine.stop(emitState = false)
                neuralQueue.stop(emitState = false)
                _state.value = AudioState.Paused(selection.index)
            }
            SelectionAction.SET_ORIGIN -> Unit
        }
    }

    fun pause() {
        when (activeEngine) {
            TTSEngineType.SYSTEM -> systemEngine.pause()
            TTSEngineType.SHERPA_ONNX_PIPER -> neuralQueue.pause()
        }
    }

    fun resume() {
        val current = _state.value as? AudioState.Paused ?: return
        when (activeEngine) {
            TTSEngineType.SYSTEM -> play(current.paragraphIndex)
            TTSEngineType.SHERPA_ONNX_PIPER -> {
                if (media.tryAcquireFocus()) {
                    if (!neuralQueue.resume()) play(current.paragraphIndex)
                } else {
                    _state.value = AudioState.Error("Otro audio está usando la salida")
                }
            }
        }
    }

    fun skipNext() {
        navigator.next(_state.value, paragraphs.size)?.let(::play)
    }

    fun skipPrevious() {
        navigator.previous(_state.value, paragraphs.size)?.let(::play)
    }

    fun stop() {
        systemEngine.stop()
        neuralQueue.stop()
        _state.value = AudioState.Idle
    }

    fun release() {
        stop()
        systemEngine.release()
        neuralQueue.release()
        media.release()
    }

    fun currentIndex(): Int = navigator.currentIndex(_state.value)

    fun isNeuralModelReady(voiceId: String): Boolean {
        val dir = File(modelsDir, voiceId)
        return File(dir, "tokens.txt").exists() &&
            dir.listFiles()?.any { it.extension == "onnx" } == true &&
            File(dir, "espeak-ng-data/phontab").exists()
    }

    suspend fun awaitSystemReady() {
        systemEngine.ensureReady()
    }

    fun systemVoices(): List<org.openreader.core.model.VoiceModel> {
        return systemEngine.installedVoices()
            .sortedWith(compareBy({ it.locale.toLanguageTag() }, { it.name }))
            .map { voice ->
                org.openreader.core.model.VoiceModel(
                    id = "system:${voice.name}",
                    name = voice.name.substringAfterLast(":").ifBlank { voice.name },
                    languageCode = voice.locale.toLanguageTag(),
                    engineType = TTSEngineType.SYSTEM,
                    isDownloaded = true
                )
            }
    }

    fun currentEngine(): TTSEngineType = activeEngine
}
