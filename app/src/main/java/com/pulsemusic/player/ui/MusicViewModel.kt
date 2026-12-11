package com.pulsemusic.player.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.IntentSender
import android.database.ContentObserver
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.pulsemusic.player.data.AudioFileManager
import com.pulsemusic.player.data.AudioFolder
import com.pulsemusic.player.data.AudioTrack
import com.pulsemusic.player.data.FileOpResult
import com.pulsemusic.player.data.LastSession
import com.pulsemusic.player.data.LastSessionStore
import com.pulsemusic.player.data.LibraryDataStore
import com.pulsemusic.player.data.MusicScanner
import com.pulsemusic.player.data.SmartListType
import com.pulsemusic.player.data.UserPlaylist
import com.pulsemusic.player.dsp.AudioDspEngine
import com.pulsemusic.player.dsp.EqPreset
import com.pulsemusic.player.dsp.EqPreferences
import com.pulsemusic.player.dsp.EqSettings
import com.pulsemusic.player.player.MusicService
import com.pulsemusic.player.security.AppSecurityStatus
import com.pulsemusic.player.security.SecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ClipboardMode {
    COPY, CUT
}

data class FileClipboard(
    val track: AudioTrack,
    val mode: ClipboardMode
)

data class MusicUiState(
    val isScanning: Boolean = false,
    val includeShortClips: Boolean = false,
    val allTracks: List<AudioTrack> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val selectedFolder: AudioFolder? = null,
    val selectedSmartList: SmartListType? = null,
    val selectedPlaylistId: String? = null,
    val favoriteIds: Set<Long> = emptySet(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val recentPlayedIds: List<Long> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val clipboard: FileClipboard? = null,
    val pendingConsentSender: IntentSender? = null,
    val statusMessage: String? = null,
    val securityStatus: AppSecurityStatus = AppSecurityStatus(
        hasInternetPermission = false,
        isBackupDisabled = true,
        isDebuggerAttached = false,
        isRootSuspected = false
    ),
    val searchQuery: String = "",
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val eqSettings: EqSettings = EqSettings(),
    val systemVolumePercent: Int = 100,
    val isProDspActive: Boolean = false,
    // Last listening session (song + folder + position), shown on the player and resumable.
    val lastSession: LastSession? = null,
    val lastSessionTrack: AudioTrack? = null,
    val currentSourceLabel: String = ""
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = MusicScanner(application)
    private val fileManager = AudioFileManager(application)
    private val eqPrefs = EqPreferences(application)
    private val libraryStore = LibraryDataStore(application)
    private val sessionStore = LastSessionStore(application)
    private val playerPrefs = application.getSharedPreferences("pulse_player_prefs", Context.MODE_PRIVATE)
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _uiState = MutableStateFlow(
        MusicUiState(
            favoriteIds = libraryStore.loadFavorites(),
            playCounts = libraryStore.loadPlayCounts(),
            recentPlayedIds = libraryStore.loadRecentPlayed(),
            playlists = libraryStore.loadPlaylists(),
            securityStatus = SecurityGuard.inspect(application),
            eqSettings = eqPrefs.load(),
            systemVolumePercent = readSystemVolumePercent(),
            lastSession = LastSessionStore(application).load(),
            playbackSpeed = application.getSharedPreferences("pulse_player_prefs", Context.MODE_PRIVATE)
                .getFloat("speed", 1.0f)
        )
    )
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var debounceSyncJob: Job? = null
    private var mediaObserver: ContentObserver? = null
    private var trackLookup: Map<Long, AudioTrack> = emptyMap()
    private var lastRecordedPlayId: Long = -1L
    private var pendingRetryAction: (suspend () -> FileOpResult)? = null
    private var isUiInForeground: Boolean = true
    private var currentQueueIds: List<Long> = emptyList()
    private var currentSourceLabel: String = ""
    private var lastFullRescanAtMs: Long = 0L
    private var lastLibraryScanAtMs: Long = 0L

    init {
        connectController()
    }

    private fun connectController() {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, MusicService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val ctrl = future.get()
                controller = ctrl
                attachPlayerListeners(ctrl)
                if (ctrl.currentMediaItem == null) {
                    ctrl.setPlaybackSpeed(_uiState.value.playbackSpeed)
                }
                syncPlayerState(ctrl)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun attachPlayerListeners(ctrl: MediaController) {
        ctrl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update {
                    it.copy(
                        isPlaying = isPlaying,
                        isProDspActive = AudioDspEngine.isUsingProDynamicsEngine
                    )
                }
                if (isPlaying) startProgressPolling() else progressJob?.cancel()
                if (!isPlaying) saveSession()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncPlayerState(ctrl, recordHistory = true)
                saveSession()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncPlayerState(ctrl)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _uiState.update { it.copy(repeatMode = repeatMode) }
            }
        })
    }

    private fun syncPlayerState(ctrl: MediaController, recordHistory: Boolean = false) {
        val currentId = ctrl.currentMediaItem?.mediaMetadata?.extras?.getLong("track_id", -1L) ?: -1L
        val resolvedTrack = trackLookup[currentId] ?: _uiState.value.currentTrack
        if (recordHistory && resolvedTrack != null && resolvedTrack.id != lastRecordedPlayId) {
            lastRecordedPlayId = resolvedTrack.id
            val (counts, recent) = libraryStore.recordPlay(resolvedTrack.id)
            _uiState.update { it.copy(playCounts = counts, recentPlayedIds = recent) }
        }
        val dur = ctrl.duration.takeIf { it > 0 } ?: resolvedTrack?.durationMs ?: 0L
        _uiState.update {
            it.copy(
                currentTrack = resolvedTrack,
                isPlaying = ctrl.isPlaying,
                positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                durationMs = dur,
                shuffleEnabled = ctrl.shuffleModeEnabled,
                repeatMode = ctrl.repeatMode,
                playbackSpeed = if (ctrl.currentMediaItem != null) ctrl.playbackParameters.speed else it.playbackSpeed,
                isProDspActive = AudioDspEngine.isUsingProDynamicsEngine
            )
        }
        if (ctrl.isPlaying) startProgressPolling()
    }

    // ---------------------------------------------------------------- Last session

    private fun saveSession() {
        val ctrl = controller ?: return
        val track = _uiState.value.currentTrack ?: return
        if (ctrl.currentMediaItem == null) return
        val queue = if (currentQueueIds.isNotEmpty()) currentQueueIds else {
            (0 until ctrl.mediaItemCount).mapNotNull { ctrl.getMediaItemAt(it).mediaId.toLongOrNull() }
        }
        val session = LastSession(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            folderName = track.folderName,
            folderPath = track.folderPath,
            sourceLabel = currentSourceLabel.ifBlank { "📁 ${track.folderName}" },
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            durationMs = ctrl.duration.takeIf { it > 0 } ?: track.durationMs,
            queueIds = queue,
            savedAtMs = System.currentTimeMillis()
        )
        sessionStore.save(session)
        _uiState.update { it.copy(lastSession = session, lastSessionTrack = track) }
    }

    /** Continues the last song from the same folder/list and the same position. */
    fun resumeLastSession() {
        val ctrl = controller ?: return
        val session = _uiState.value.lastSession ?: return
        val lookup = trackLookup
        var queue = session.queueIds.mapNotNull { lookup[it] }
        if (queue.none { it.id == session.trackId }) {
            queue = _uiState.value.folders.firstOrNull { it.folderPath == session.folderPath }?.tracks.orEmpty()
        }
        val idx = queue.indexOfFirst { it.id == session.trackId }
        if (queue.isEmpty() || idx < 0) {
            setStatusMessage("Last song was moved or deleted")
            return
        }
        currentQueueIds = queue.map { it.id }
        currentSourceLabel = session.sourceLabel
        val start = session.positionMs.takeIf { it < (queue[idx].durationMs - 3000L) } ?: 0L
        lastRecordedPlayId = queue[idx].id
        ctrl.setMediaItems(toMediaItems(queue), idx, start)
        ctrl.setPlaybackSpeed(_uiState.value.playbackSpeed)
        ctrl.prepare()
        ctrl.play()
        _uiState.update {
            it.copy(
                currentTrack = queue[idx],
                durationMs = queue[idx].durationMs,
                positionMs = start,
                currentSourceLabel = session.sourceLabel
            )
        }
    }

    private fun toMediaItems(tracks: List<AudioTrack>): List<MediaItem> = tracks.map { track ->
        val extras = Bundle().apply { putLong("track_id", track.id) }
        val meta = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setExtras(extras)
            .build()
        MediaItem.Builder()
            .setUri(track.contentUri)
            .setMediaId(track.id.toString())
            .setMediaMetadata(meta)
            .build()
    }

    fun setUiForeground(foreground: Boolean) {
        if (!foreground) saveSession()
        isUiInForeground = foreground
        if (foreground && controller?.isPlaying == true) {
            startProgressPolling()
        } else {
            progressJob?.cancel()
            progressJob = null
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        if (!isUiInForeground) return
        progressJob = viewModelScope.launch {
            var ticks = 0
            while (isUiInForeground) {
                if (++ticks % 10 == 0) saveSession()
                val ctrl = controller ?: break
                if (!ctrl.isPlaying) break
                val dur = ctrl.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
                _uiState.update {
                    it.copy(
                        positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                        durationMs = dur,
                        systemVolumePercent = readSystemVolumePercent(),
                        isProDspActive = AudioDspEngine.isUsingProDynamicsEngine
                    )
                }
                delay(500L)
            }
        }
    }

    fun scanLibrary() {
        registerMediaObserverIfNeeded()
        _uiState.update { it.copy(isScanning = true) }
        viewModelScope.launch {
            val editedTitles = libraryStore.loadEditedTitles()
            val (tracks, folders) = scanner.scanAllAudio(_uiState.value.includeShortClips, editedTitles)
            trackLookup = tracks.associateBy { it.id }
            val currentFolderPath = _uiState.value.selectedFolder?.folderPath
            val refreshedSelected = currentFolderPath?.let { p -> folders.firstOrNull { it.folderPath == p } }
            // Also refresh currentTrack reference so renamed title/artist reflects everywhere
            // If music kept playing in the background while the screen was closed, find its track again.
            val playingId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
            val refreshedCurrent = _uiState.value.currentTrack?.let { cur -> trackLookup[cur.id] ?: cur }
                ?: playingId?.let { trackLookup[it] }
            val lastTrack = _uiState.value.lastSession?.let { trackLookup[it.trackId] }
            lastLibraryScanAtMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    allTracks = tracks,
                    folders = folders,
                    selectedFolder = refreshedSelected,
                    currentTrack = refreshedCurrent,
                    lastSessionTrack = lastTrack
                )
            }
        }
    }

    private fun registerMediaObserverIfNeeded() {
        if (mediaObserver != null) return
        val ctx = getApplication<Application>()
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                scheduleAutoSync()
            }
        }
        runCatching {
            ctx.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            mediaObserver = observer
        }
    }

    private fun scheduleAutoSync() {
        debounceSyncJob?.cancel()
        debounceSyncJob = viewModelScope.launch {
            delay(1000L)
            scanLibrary()
        }
    }

    /**
     * Called when the app comes to the front. The old code walked the whole storage and
     * re-scanned every audio file on each resume, which drained battery and slowed the app.
     * MediaStore changes are already picked up by the ContentObserver.
     */
    fun onAppResumed() {
        val now = System.currentTimeMillis()
        if (now - lastLibraryScanAtMs > 30_000L) scanLibrary()
        if (now - lastFullRescanAtMs > 6 * 60 * 60 * 1000L) {
            lastFullRescanAtMs = now
            rescanStorage(onlyRecent = true)
        }
    }

    fun rescanStorage(onlyRecent: Boolean = false) {
        _uiState.update { it.copy(isScanning = true) }
        scanner.clearArtCache()
        viewModelScope.launch(Dispatchers.IO) {
            scanner.triggerStorageRescan(onlyRecentHours = if (onlyRecent) 24 else null) {
                scanLibrary()
            }
        }
    }

    // File management operations (Edit, Rename, Copy, Cut/Move, Delete)
    fun editTrackInfo(track: AudioTrack, title: String, artist: String, album: String) {
        runFileOperation {
            val res = fileManager.editMetadata(track, title, artist, album)
            if (res is FileOpResult.Success) {
                val fileBase = java.io.File(track.filePath).nameWithoutExtension.trim()
                libraryStore.saveEditedTitle(track.id, title.trim(), fileBase)
            }
            res
        }
    }

    fun renameTrack(track: AudioTrack, newName: String) {
        runFileOperation {
            val res = fileManager.renameTrack(track, newName)
            if (res is FileOpResult.Success) {
                libraryStore.clearEditedTitle(track.id)
            }
            res
        }
    }

    fun deleteTrack(track: AudioTrack) {
        runFileOperation {
            fileManager.deleteTrack(track)
        }
    }

    fun copyTrackToFolder(track: AudioTrack, folder: AudioFolder) {
        runFileOperation {
            fileManager.copyTrackToFolder(track, folder)
        }
    }

    fun moveTrackToFolder(track: AudioTrack, folder: AudioFolder) {
        runFileOperation {
            fileManager.moveTrackToFolder(track, folder)
        }
    }

    fun setClipboard(track: AudioTrack, mode: ClipboardMode) {
        val label = if (mode == ClipboardMode.COPY) "Copied" else "Cut"
        _uiState.update {
            it.copy(
                clipboard = FileClipboard(track, mode),
                statusMessage = "$label '${track.title}'. Open any folder and tap Paste."
            )
        }
    }

    fun clearClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun pasteClipboardIntoFolder(destFolder: AudioFolder) {
        val item = _uiState.value.clipboard ?: return
        _uiState.update { it.copy(clipboard = null) }
        runFileOperation {
            when (item.mode) {
                ClipboardMode.COPY -> fileManager.copyTrackToFolder(item.track, destFolder)
                ClipboardMode.CUT -> fileManager.moveTrackToFolder(item.track, destFolder)
            }
        }
    }

    fun onUserConsentResult(approved: Boolean) {
        val retry = pendingRetryAction
        pendingRetryAction = null
        _uiState.update { it.copy(pendingConsentSender = null) }
        if (!approved || retry == null) {
            setStatusMessage("Action cancelled")
            return
        }
        runFileOperation(retry)
    }

    private fun runFileOperation(op: suspend () -> FileOpResult) {
        viewModelScope.launch {
            when (val res = op()) {
                is FileOpResult.Success -> {
                    setStatusMessage(res.message)
                    scanLibrary()
                }
                is FileOpResult.NeedsUserConsent -> {
                    pendingRetryAction = res.retryAction
                    _uiState.update { it.copy(pendingConsentSender = res.intentSender) }
                }
                is FileOpResult.Error -> {
                    setStatusMessage(res.message)
                }
            }
        }
    }

    fun setStatusMessage(msg: String?) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun selectFolder(folder: AudioFolder?) {
        _uiState.update { it.copy(selectedFolder = folder) }
    }

    fun selectSmartList(type: SmartListType?) {
        _uiState.update { it.copy(selectedSmartList = type, selectedPlaylistId = null) }
    }

    fun selectPlaylist(playlistId: String?) {
        _uiState.update { it.copy(selectedPlaylistId = playlistId, selectedSmartList = null) }
    }

    fun resolveSmartListTracks(type: SmartListType): List<AudioTrack> {
        val state = _uiState.value
        return when (type) {
            SmartListType.ALL_SONGS -> state.allTracks
            SmartListType.FAVORITES -> state.allTracks.filter { it.id in state.favoriteIds }
            SmartListType.RECENTLY_ADDED -> state.allTracks.sortedByDescending { it.dateAddedSec }
            SmartListType.RECENTLY_PLAYED -> {
                val map = state.allTracks.associateBy { it.id }
                state.recentPlayedIds.mapNotNull { map[it] }
            }
            SmartListType.MOST_PLAYED -> {
                state.allTracks
                    .filter { (state.playCounts[it.id] ?: 0) > 0 }
                    .sortedByDescending { state.playCounts[it.id] ?: 0 }
            }
            SmartListType.NOT_PLAYED -> {
                state.allTracks.filter { (state.playCounts[it.id] ?: 0) == 0 }
            }
        }
    }

    fun resolvePlaylistTracks(playlist: UserPlaylist): List<AudioTrack> {
        val map = _uiState.value.allTracks.associateBy { it.id }
        return playlist.trackIds.mapNotNull { map[it] }
    }

    fun toggleFavorite(trackId: Long) {
        val next = libraryStore.toggleFavorite(trackId)
        _uiState.update { it.copy(favoriteIds = next) }
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null) {
        var updated = libraryStore.createPlaylist(name)
        if (initialTrackId != null && updated.isNotEmpty()) {
            updated = libraryStore.addTrackToPlaylist(updated.first().id, initialTrackId)
        }
        _uiState.update { it.copy(playlists = updated) }
    }

    fun deletePlaylist(playlistId: String) {
        val updated = libraryStore.deletePlaylist(playlistId)
        _uiState.update {
            it.copy(
                playlists = updated,
                selectedPlaylistId = if (it.selectedPlaylistId == playlistId) null else it.selectedPlaylistId
            )
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        val updated = libraryStore.addTrackToPlaylist(playlistId, trackId)
        _uiState.update { it.copy(playlists = updated) }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        val updated = libraryStore.removeTrackFromPlaylist(playlistId, trackId)
        _uiState.update { it.copy(playlists = updated) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun playFromList(tracks: List<AudioTrack>, startIndex: Int = 0) {
        val ctrl = controller ?: return
        if (tracks.isEmpty()) return

        val mediaItems = toMediaItems(tracks)

        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val selected = tracks[safeIndex]
        currentQueueIds = tracks.map { it.id }
        val folderPaths = tracks.asSequence().map { it.folderPath }.distinct().take(2).toList()
        currentSourceLabel = if (folderPaths.size == 1) "📁 ${selected.folderName}" else "🎵 Library list"
        lastRecordedPlayId = selected.id
        val (counts, recent) = libraryStore.recordPlay(selected.id)

        ctrl.setMediaItems(mediaItems, safeIndex, 0L)
        ctrl.setPlaybackSpeed(_uiState.value.playbackSpeed)
        ctrl.prepare()
        ctrl.play()

        _uiState.update {
            it.copy(
                currentTrack = selected,
                durationMs = selected.durationMs,
                positionMs = 0L,
                playCounts = counts,
                recentPlayedIds = recent,
                currentSourceLabel = currentSourceLabel
            )
        }
        saveSession()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 4000L) {
            ctrl.seekTo(0L)
        } else {
            ctrl.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        _uiState.update { it.copy(positionMs = positionMs) }
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed)
        playerPrefs.edit().putFloat("speed", speed).apply()
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    private fun readSystemVolumePercent(): Int {
        return runCatching {
            val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            ((cur * 100f) / max).toInt().coerceIn(0, 100)
        }.getOrDefault(100)
    }

    fun refreshSystemVolume() {
        _uiState.update { it.copy(systemVolumePercent = readSystemVolumePercent()) }
    }

    fun setSystemVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        runCatching {
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetIndex = ((clamped / 100f) * max).toInt().coerceIn(0, max)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
        }
        _uiState.update { it.copy(systemVolumePercent = clamped) }
    }

    fun toggleDsp(enabled: Boolean) {
        updateEq { it.copy(enabled = enabled) }
    }

    fun selectPreset(preset: EqPreset) {
        val curBoost = _uiState.value.eqSettings.volumeBoostPercent
        val presetSettings = preset.defaultSettings().copy(
            enabled = true,
            volumeBoostPercent = curBoost
        )
        saveAndApplyEq(presetSettings)
    }

    fun setVolumeBoost(boostPercent: Int) {
        val clamped = boostPercent.coerceIn(0, 100)
        if (clamped > 0 && _uiState.value.systemVolumePercent < 100) {
            // Optional boost experience: keep user's current phone volume intact unless they use Max Phone Volume
        }
        updateEq { it.copy(volumeBoostPercent = clamped) }
    }

    fun setBandGain(index: Int, gainDb: Float) {
        updateEq { cur ->
            val updated = cur.bandsDb.toMutableList()
            if (index in updated.indices) {
                updated[index] = gainDb.coerceIn(-12f, 12f)
            }
            cur.copy(preset = EqPreset.CUSTOM, bandsDb = updated)
        }
    }

    fun setBassBoost(strength: Int) {
        updateEq { it.copy(preset = EqPreset.CUSTOM, bassBoostStrength = strength.coerceIn(0, 1000)) }
    }

    fun setVirtualizer(strength: Int) {
        updateEq { it.copy(preset = EqPreset.CUSTOM, virtualizerStrength = strength.coerceIn(0, 1000)) }
    }

    fun setLoudnessGain(gainMb: Int) {
        updateEq { it.copy(preset = EqPreset.CUSTOM, loudnessGainMb = gainMb.coerceIn(0, 1000)) }
    }

    fun setCompressorEnabled(enabled: Boolean) {
        updateEq { it.copy(preset = EqPreset.CUSTOM, compressorEnabled = enabled) }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        updateEq { it.copy(preset = EqPreset.CUSTOM, limiterEnabled = enabled) }
    }

    private fun updateEq(transform: (EqSettings) -> EqSettings) {
        val next = transform(_uiState.value.eqSettings)
        saveAndApplyEq(next)
    }

    private fun saveAndApplyEq(settings: EqSettings) {
        eqPrefs.save(settings)
        AudioDspEngine.applySettings(settings)
        _uiState.update {
            it.copy(
                eqSettings = settings,
                isProDspActive = AudioDspEngine.isUsingProDynamicsEngine
            )
        }
    }

    suspend fun loadAlbumArt(track: AudioTrack): Bitmap? = scanner.loadAlbumArt(track)

    override fun onCleared() {
        saveSession()
        progressJob?.cancel()
        debounceSyncJob?.cancel()
        mediaObserver?.let { obs ->
            runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(obs) }
        }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
