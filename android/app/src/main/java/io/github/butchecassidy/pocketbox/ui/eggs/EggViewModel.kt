// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.butchecassidy.pocketbox.di.AppContainer
import io.github.butchecassidy.pocketbox.domain.eggs.Egg
import io.github.butchecassidy.pocketbox.domain.eggs.EggMatcher
import io.github.butchecassidy.pocketbox.domain.model.Track
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The easter egg a track triggers, or null. Audiobook chapters and missing tracks never trigger one. */
internal fun eggFor(track: Track?): Egg? =
    track?.let { EggMatcher.match(it.title, it.artist, it.album, it.isAudiobook) }

/** Whether the track is the Pink Floyd egg. */
internal fun isPinkFloyd(track: Track?): Boolean = eggFor(track) == Egg.PINK_FLOYD

/**
 * The egg for the song playing now, and whether the next song is Pink Floyd. The app-wide Pink Floyd
 * fade reads both: the next song decides whether the album plays on in black.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EggViewModel(container: AppContainer) : ViewModel() {
    private val started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS)

    private val currentTrack: StateFlow<Track?> = container.player.state
        .map { it.currentTrackId }
        .distinctUntilChanged()
        .flatMapLatest { id -> trackOrNull(id, container) }
        .stateIn(viewModelScope, started, null)

    /** The egg for the current song, or null. */
    val activeEgg: StateFlow<Egg?> = currentTrack
        .map(::eggFor)
        .distinctUntilChanged()
        .stateIn(viewModelScope, started, null)

    /** True when the next song in the queue is Pink Floyd (false when there is no next song). */
    val nextIsPinkFloyd: StateFlow<Boolean> = container.player.state
        .map { it.nextTrackId }
        .distinctUntilChanged()
        .flatMapLatest { id -> trackOrNull(id, container) }
        .map(::isPinkFloyd)
        .distinctUntilChanged()
        .stateIn(viewModelScope, started, false)

    private fun trackOrNull(id: Long?, container: AppContainer): Flow<Track?> =
        if (id == null) flowOf(null) else container.library.track(id)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
