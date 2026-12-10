package org.openreader.core.tts

import org.openreader.core.model.AudioState

internal enum class SelectionAction {
    SET_ORIGIN,
    PLAY,
    PAUSE
}

internal data class PlaybackSelection(
    val index: Int,
    val action: SelectionAction
)

internal class PlaybackNavigator {
    private var selectedIndex = 0

    fun select(index: Int, state: AudioState, paragraphCount: Int): PlaybackSelection? {
        val selected = moveTo(index, paragraphCount) ?: return null
        val action = when (state) {
            is AudioState.Playing, is AudioState.Synthesizing -> SelectionAction.PLAY
            is AudioState.Paused -> SelectionAction.PAUSE
            else -> SelectionAction.SET_ORIGIN
        }
        return PlaybackSelection(selected, action)
    }

    fun moveTo(index: Int, paragraphCount: Int): Int? {
        if (index !in 0 until paragraphCount) return null
        selectedIndex = index
        return index
    }

    fun next(state: AudioState, paragraphCount: Int): Int? =
        moveTo(currentIndex(state) + 1, paragraphCount)

    fun previous(state: AudioState, paragraphCount: Int): Int? {
        if (paragraphCount <= 0) return null
        return moveTo((currentIndex(state) - 1).coerceAtLeast(0), paragraphCount)
    }

    fun currentIndex(state: AudioState): Int = when (state) {
        is AudioState.Playing -> state.paragraphIndex
        is AudioState.Paused -> state.paragraphIndex
        is AudioState.Synthesizing -> state.paragraphIndex
        else -> selectedIndex
    }

    fun sync(state: AudioState) {
        selectedIndex = currentIndex(state)
    }
}
