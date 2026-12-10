package org.openreader.core.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.openreader.core.model.AudioState

class PlaybackNavigatorTest {

    @Test
    fun selectionInIdleOnlySetsOrigin() {
        val navigator = PlaybackNavigator()
        val selection = navigator.select(3, AudioState.Idle, paragraphCount = 5)
        assertEquals(PlaybackSelection(3, SelectionAction.SET_ORIGIN), selection)
        assertEquals(3, navigator.currentIndex(AudioState.Idle))
    }

    @Test
    fun selectionWhilePlayingRestartsAtSelectedParagraph() {
        val navigator = PlaybackNavigator()
        val state = AudioState.Playing(1, 10, 14)
        val selection = navigator.select(4, state, paragraphCount = 5)
        assertEquals(PlaybackSelection(4, SelectionAction.PLAY), selection)
    }

    @Test
    fun selectionWhileSynthesizingRestartsAtSelectedParagraph() {
        val navigator = PlaybackNavigator()
        val selection = navigator.select(2, AudioState.Synthesizing(1), paragraphCount = 5)
        assertEquals(PlaybackSelection(2, SelectionAction.PLAY), selection)
    }

    @Test
    fun selectionWhilePausedOnlyMovesPausedOrigin() {
        val navigator = PlaybackNavigator()
        val selection = navigator.select(2, AudioState.Paused(1, 4, 8), paragraphCount = 5)
        assertEquals(PlaybackSelection(2, SelectionAction.PAUSE), selection)
        assertEquals(2, navigator.currentIndex(AudioState.Idle))
    }

    @Test
    fun invalidSelectionDoesNotChangeOrigin() {
        val navigator = PlaybackNavigator()
        navigator.select(2, AudioState.Idle, paragraphCount = 5)
        assertNull(navigator.select(-1, AudioState.Idle, paragraphCount = 5))
        assertNull(navigator.select(5, AudioState.Idle, paragraphCount = 5))
        assertEquals(2, navigator.currentIndex(AudioState.Idle))
    }

    @Test
    fun emptyDocumentRejectsAllNavigation() {
        val navigator = PlaybackNavigator()
        assertNull(navigator.select(0, AudioState.Idle, paragraphCount = 0))
        assertNull(navigator.next(AudioState.Idle, paragraphCount = 0))
        assertNull(navigator.previous(AudioState.Idle, paragraphCount = 0))
    }

    @Test
    fun nextAndPreviousUseSelectedOrigin() {
        val navigator = PlaybackNavigator()
        navigator.select(2, AudioState.Idle, paragraphCount = 5)
        assertEquals(3, navigator.next(AudioState.Idle, paragraphCount = 5))
        assertEquals(2, navigator.previous(AudioState.Idle, paragraphCount = 5))
    }

    @Test
    fun nextAtLastParagraphReturnsNullWithoutChangingOrigin() {
        val navigator = PlaybackNavigator()
        navigator.select(4, AudioState.Idle, paragraphCount = 5)
        assertNull(navigator.next(AudioState.Idle, paragraphCount = 5))
        assertEquals(4, navigator.currentIndex(AudioState.Idle))
    }

    @Test
    fun previousAtFirstParagraphStaysAtFirst() {
        val navigator = PlaybackNavigator()
        assertEquals(0, navigator.previous(AudioState.Playing(0, 0, 2), paragraphCount = 3))
    }

    @Test
    fun playbackSyncKeepsLastPositionWhenReturningToIdle() {
        val navigator = PlaybackNavigator()
        navigator.sync(AudioState.Playing(3, 0, 2))
        assertEquals(3, navigator.currentIndex(AudioState.Idle))
    }
}
