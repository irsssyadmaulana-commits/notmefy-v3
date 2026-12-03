package com.notmefy.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.notmefy.music.data.LibraryStorage
import com.notmefy.music.data.LyricsEngine
import com.notmefy.music.data.MusicCatalogService
import com.notmefy.music.model.AudioStreamCandidate
import com.notmefy.music.model.EqualizerState
import com.notmefy.music.model.LyricLine
import com.notmefy.music.model.MusicShelf
import com.notmefy.music.model.Track
import com.notmefy.music.player.ActiveAudioFxController
import com.notmefy.music.player.ActiveStreamHeaders
import com.notmefy.music.player.NotmefyPlaybackService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

class NotmefyViewModel(application: Application) : AndroidViewModel(application) {

    private val catalogService = MusicCatalogService()
    private val lyricsEngine = LyricsEngine()
    private val libraryStorage = LibraryStorage(application)

    private val controllerReady = CompletableDeferred<MediaController>()
    private var mediaController: MediaController? = null

    private var activeCandidates: List<AudioStreamCandidate> = emptyList()
    private var currentCandidateIndex: Int = 0

    private val _shelves = MutableStateFlow<List<MusicShelf>>(emptyList())
    val shelves: StateFlow<List<MusicShelf>> = _shelves.asStateFlow()

    private val _isSyncing = MutableStateFlow(true)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatus = MutableStateFlow("Syncing live catalog...")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _streamQualityLabel = MutableStateFlow("Hi-Fi Audio")
    val streamQualityLabel: StateFlow<String> = _streamQualityLabel.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(1L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _smartShuffle = MutableStateFlow(true)
    val smartShuffle: StateFlow<Boolean> = _smartShuffle.asStateFlow()

    private val _repeatOne = MutableStateFlow(false)
    val repeatOne: StateFlow<Boolean> = _repeatOne.asStateFlow()

    private val _likedTracks = MutableStateFlow<List<Track>>(libraryStorage.getLikedTracks())
    val likedTracks: StateFlow<List<Track>> = _likedTracks.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    private val _eqState = MutableStateFlow(EqualizerState())
    val eqState: StateFlow<EqualizerState> = _eqState.asStateFlow()

    init {
        connectMediaSession()
        autoRefreshCatalog()
        startProgressLoop()
        startAutoRadarPolling()
    }

    private fun connectMediaSession() {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val token = SessionToken(
                    context,
                    ComponentName(context, NotmefyPlaybackService::class.java)
                )
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller
                controllerReady.complete(controller)

                controller.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                        if (isPlaying) {
                            _isBuffering.value = false
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _isBuffering.value = false
                        } else if (playbackState == Player.STATE_ENDED) {
                            if (_repeatOne.value) {
                                controller.seekTo(0L)
                                controller.play()
                            } else {
                                playNext()
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        // Automatically failover to the next backup audio stream candidate!
                        tryNextStreamCandidate()
                    }
                })
            } catch (_: Exception) {
            }
        }
    }

    private fun tryNextStreamCandidate() {
        val nextIdx = currentCandidateIndex + 1
        val track = _currentTrack.value ?: return
        if (nextIdx < activeCandidates.size) {
            currentCandidateIndex = nextIdx
            startCandidatePlayback(track, activeCandidates[nextIdx])
        } else {
            _isBuffering.value = false
            _streamQualityLabel.value = "Tap play to retry"
        }
    }

    private fun startCandidatePlayback(track: Track, candidate: AudioStreamCandidate) {
        val ctrl = mediaController ?: return
        ActiveStreamHeaders.userAgent = candidate.userAgent
        _streamQualityLabel.value = "${candidate.sourceLabel} • ${candidate.bitrateKbps}kbps"

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(candidate.url))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(Uri.parse(track.thumbnailUrl))
                    .build()
            )
            .build()

        ctrl.setMediaItem(mediaItem)
        ctrl.prepare()
        ctrl.play()
    }

    fun autoRefreshCatalog() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncStatus.value = "Updating charts & recommendations..."

            val fetched = catalogService.fetchAutoHomeAndCharts()
            if (fetched.isNotEmpty()) {
                _shelves.value = fetched
                _syncStatus.value = "Live • ${fetched.sumOf { it.tracks.size }} tracks synced"
            } else {
                _syncStatus.value = "Reconnecting live feed..."
            }
            _isSyncing.value = false
        }
    }

    private fun startAutoRadarPolling() {
        viewModelScope.launch {
            while (true) {
                delay(90_000L)
                if (!_isSyncing.value) {
                    val refreshed = catalogService.fetchAutoHomeAndCharts()
                    if (refreshed.isNotEmpty()) {
                        _shelves.value = refreshed
                    }
                }
            }
        }
    }

    private fun startProgressLoop() {
        viewModelScope.launch {
            while (true) {
                mediaController?.let { ctrl ->
                    _positionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
                    _durationMs.value = ctrl.duration.coerceAtLeast(1L)
                }
                delay(350L)
            }
        }
    }

    fun search(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _searchResults.value = emptyList()
                return@launch
            }
            _isSearching.value = true
            _searchResults.value = catalogService.searchSongs(query)
            _isSearching.value = false
        }
    }

    fun playTrack(track: Track, contextQueue: List<Track> = emptyList()) {
        viewModelScope.launch {
            _currentTrack.value = track
            _isBuffering.value = true
            _streamQualityLabel.value = "Loading HD stream..."
            libraryStorage.addRecentTrack(track)

            // Zero-Repeat Fisher-Yates Smart Queue
            val baseList = if (contextQueue.isNotEmpty()) contextQueue else _queue.value
            val others = baseList.filter { it.id != track.id }.toMutableList()
            if (_smartShuffle.value) {
                others.shuffle()
            }
            _queue.value = listOf(track) + others

            // Load Synced Bilingual Lyrics asynchronously
            launch {
                val rawLyrics = lyricsEngine.fetchSyncedLyrics(track.title, track.artist)
                _lyrics.value = if (rawLyrics.isNotEmpty()) {
                    lyricsEngine.translateLyricsToIndonesian(rawLyrics)
                } else {
                    emptyList()
                }
            }

            // Auto-populate Infinite Radio Queue if queue is short
            if (_queue.value.size < 4) {
                launch {
                    val radio = catalogService.fetchUpNextRadio(track.id)
                    if (radio.isNotEmpty()) {
                        _queue.value = (_queue.value + radio).distinctBy { it.id }
                    }
                }
            }

            // Ensure MediaController is connected before starting playback
            if (mediaController == null) {
                controllerReady.await()
            }

            val candidates = catalogService.resolveStreamCandidates(track.id)
            activeCandidates = candidates
            currentCandidateIndex = 0

            if (candidates.isNotEmpty()) {
                startCandidatePlayback(track, candidates.first())
            } else {
                _isBuffering.value = false
                _streamQualityLabel.value = "Stream unavailable"
            }
        }
    }

    fun togglePlayPause() {
        val ctrl = mediaController
        val current = _currentTrack.value
        if (ctrl == null) return

        if (ctrl.isPlaying) {
            ctrl.pause()
        } else if (ctrl.playbackState == Player.STATE_IDLE && current != null) {
            playTrack(current, _queue.value)
        } else {
            ctrl.play()
        }
    }

    fun playNext() {
        val list = _queue.value
        val current = _currentTrack.value ?: return
        val idx = list.indexOfFirst { it.id == current.id }
        if (idx >= 0 && idx + 1 < list.size) {
            playTrack(list[idx + 1], list)
        } else if (list.isNotEmpty()) {
            playTrack(list.first(), list)
        }
    }

    fun playPrevious() {
        val ctrl = mediaController
        if (ctrl != null && ctrl.currentPosition > 4000L) {
            ctrl.seekTo(0L)
            return
        }
        val list = _queue.value
        val current = _currentTrack.value ?: return
        val idx = list.indexOfFirst { it.id == current.id }
        if (idx > 0) {
            playTrack(list[idx - 1], list)
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
    }

    fun toggleSmartShuffle() {
        _smartShuffle.value = !_smartShuffle.value
    }

    fun toggleRepeatOne() {
        _repeatOne.value = !_repeatOne.value
    }

    fun toggleLike(track: Track) {
        val current = _likedTracks.value.toMutableList()
        if (current.any { it.id == track.id }) {
            current.removeAll { it.id == track.id }
        } else {
            current.add(0, track)
        }
        _likedTracks.value = current
        libraryStorage.saveLikedTracks(current)
    }

    fun updateEqBand(bandIndex: Int, levelMb: Short) {
        val bands = _eqState.value.bandLevelsMb.toMutableList()
        if (bandIndex in bands.indices) {
            bands[bandIndex] = levelMb
            _eqState.value = _eqState.value.copy(bandLevelsMb = bands, presetName = "Custom")
            ActiveAudioFxController.onBandChanged?.invoke(bandIndex, levelMb)
        }
    }

    fun applyEqPreset(name: String, levels: List<Short>) {
        _eqState.value = _eqState.value.copy(presetName = name, bandLevelsMb = levels)
        levels.forEachIndexed { idx, mb ->
            ActiveAudioFxController.onBandChanged?.invoke(idx, mb)
        }
    }

    fun updateBassBoost(strength: Short) {
        _eqState.value = _eqState.value.copy(bassBoostStrength = strength)
        ActiveAudioFxController.onBassChanged?.invoke(strength)
    }
}
