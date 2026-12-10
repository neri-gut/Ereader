package org.openreader.core.tts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openreader.core.model.AudioState
import org.openreader.core.model.ParagraphData

class TtsQueueManagerTest {

    @Test
    fun prefetchChannelCapacityIsTwo() {
        assertEquals(2, TtsQueueManager.CHANNEL_CAPACITY)
    }

    @Test
    fun producerFillsChannelAheadOfConsumer() {
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val channel = Channel<Int>(capacity = TtsQueueManager.CHANNEL_CAPACITY)
            val producer = async(Dispatchers.Default) {
                for (i in 0 until 4) {
                    if (i == 2) started.complete(Unit)
                    channel.send(i)
                }
                channel.close()
            }
            withTimeout(1_000) { started.await() }
            assertTrue(channel.tryReceive().isSuccess)
            producer.cancel()
            channel.close()
        }
    }

    @Test
    fun paragraphsKeepSequentialIds() {
        val paragraphs = listOf(
            ParagraphData(0, "uno", 1),
            ParagraphData(1, "dos", 1)
        )
        assertEquals(listOf(0, 1), paragraphs.map { it.id })
    }

    @Test
    fun resumeKeepsParagraphAndHighlightRange() {
        runBlocking {
            withTimeout(3_000) {
                val sink = BlockingSink()
                val manager = TtsQueueManager(ImmediateSynthesizer(), sink)
                manager.updateParagraphs(testParagraphs())
                manager.play(0)
                sink.started.await()

                manager.pause()
                assertEquals(AudioState.Paused(0, 2, 4), manager.state.value)

                manager.resume()
                assertEquals(AudioState.Playing(0, 2, 4), manager.state.value)
                assertEquals(1, sink.resumeCalls)

                sink.finish()
                manager.state.first { it is AudioState.Idle }
            }
        }
    }

    @Test
    fun stoppedPausedBufferRequiresNewPlayback() {
        runBlocking {
            withTimeout(3_000) {
                val sink = BlockingSink()
                val manager = TtsQueueManager(ImmediateSynthesizer(), sink)
                manager.updateParagraphs(testParagraphs())
                manager.play(0)
                sink.started.await()
                manager.pause()
                manager.stop(emitState = false)

                assertFalse(manager.resume())
                assertEquals(AudioState.Paused(0, 2, 4), manager.state.value)
            }
        }
    }

    @Test
    fun stopCancelsBlockedPlayback() {
        runBlocking {
            withTimeout(3_000) {
                val sink = BlockingSink()
                val manager = TtsQueueManager(ImmediateSynthesizer(), sink)
                manager.updateParagraphs(testParagraphs())
                manager.play(0)
                sink.started.await()

                val previousStopCalls = sink.stopCalls
                manager.stop()
                sink.cancelled.await()
                assertEquals(AudioState.Idle, manager.state.value)
                assertEquals(previousStopCalls + 1, sink.stopCalls)
            }
        }
    }

    private fun testParagraphs() = listOf(
        ParagraphData(0, "Primero", 1),
        ParagraphData(1, "Segundo", 1)
    )

    private class ImmediateSynthesizer : SpeechSynthesizer {
        override suspend fun synthesize(paragraphIndex: Int, text: String, speed: Float): PcmBuffer =
            PcmBuffer(paragraphIndex, text, ShortArray(16), 16_000)
    }

    private class BlockingSink : AudioSink {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        private val finishSignal = CompletableDeferred<Unit>()
        var resumeCalls = 0
        var stopCalls = 0

        override suspend fun play(buffer: PcmBuffer, onProgress: (Int, Int) -> Unit) {
            onProgress(2, 4)
            started.complete(Unit)
            try {
                finishSignal.await()
            } catch (error: CancellationException) {
                cancelled.complete(Unit)
                throw error
            }
        }

        override fun pause() = Unit

        override fun resumePlayback() {
            resumeCalls += 1
        }

        override fun stop() {
            stopCalls += 1
        }

        override fun release() = Unit

        fun finish() {
            finishSignal.complete(Unit)
        }
    }
}
