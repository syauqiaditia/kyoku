package id.uqi.kyoku.playback

import android.content.Context
import android.content.Intent
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import id.uqi.kyoku.data.AuthState
import id.uqi.kyoku.data.FeedCache
import id.uqi.kyoku.data.SessionStore
import id.uqi.kyoku.data.TrackItem
import id.uqi.kyoku.data.DataProfile
import id.uqi.kyoku.data.EqBandInfo
import id.uqi.kyoku.data.EqCapabilities
import id.uqi.kyoku.data.scaleEqBands
import id.uqi.kyoku.data.InnertubeClient
import id.uqi.kyoku.data.LyricsCache
import id.uqi.kyoku.data.RepeatMode
import id.uqi.kyoku.driving.DriveModeStore
import id.uqi.kyoku.widget.KyokuPlayerWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Persistent-cache Media3 playback service.
 *
 * - Disk cache (`SimpleCache`, LRU 250 MB) keyed by `videoId`: replays use 0 bytes network
 * - Pre-buffers next track when <= 25s remain (or >= 75% played) for smooth transitions
 * - Routes Next/Prev from both in-app intents AND lock-screen/BT commands reliably
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resolveJob: Job? = null
    private var prefetchJob: Job? = null
    private var radioJob: Job? = null
    private var monitorJob: Job? = null
    private var sleepJob: Job? = null
    private var loudnessJob: Job? = null
    private var eqJob: Job? = null
    private var profileJob: Job? = null
    private var widgetJob: Job? = null
    private var currentItag = -1
    @Volatile
    private var lastAutoSearchResults: List<TrackItem> = emptyList()
    private var prefetchedForIndex = -1
    private var radioRequestedForTrackId = ""
    private var currentLoudnessDb: Double? = null
    private var currentHlsUrl: String? = null
    private var currentMediaItem: MediaItem? = null
    private var triedHlsFallback = false
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var loudnessSessionId = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var eqSessionId = C.AUDIO_SESSION_ID_UNSET
    private var mediaSession: MediaLibrarySession? = null
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var httpFactory: DefaultHttpDataSource.Factory
    private lateinit var cacheFactory: DataSource.Factory

    override fun onCreate() {
        super.onCreate()
        SessionStore.load(this)
        DriveModeStore.ensureLoaded(this)
        OfflineDownloadManager.ensureLoaded(this)
        httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6000)
            .setReadTimeoutMs(9000)

        cacheFactory = OfflineDownloadManager.buildDataSourceFactory(this, httpFactory)

        // Larger audio buffer in memory so short network drops never stutter playback.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 120_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500,
            )
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachLoudnessEnhancer(audioSessionId)
                applyLoudnessGain()
                attachEqualizer(audioSessionId)
                applyEqualizerState()
            }

            override fun onPlaybackStateChanged(state: Int) {
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        isBuffering = state == Player.STATE_BUFFERING,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    )
                }
                if (state == Player.STATE_READY && triedHlsFallback) {
                    DriveModeStore.updateNowPlaying {
                        if (it.streamInfo.startsWith("Beralih ke stream HLS")) {
                            it.copy(streamInfo = "HLS Audio")
                        } else {
                            it
                        }
                    }
                }
                if (state == Player.STATE_ENDED) {
                    handleTrackEnded()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        isPlaying = isPlaying,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    )
                }
                if (isPlaying) startPrebufferMonitor() else monitorJob?.cancel()
            }

            override fun onPlayerError(error: PlaybackException) {
                val hlsUrl = currentHlsUrl
                val baseItem = currentMediaItem
                val causeMsg = error.cause?.message ?: error.cause?.javaClass?.simpleName ?: "unknown"
                Log.w(TAG, "playerError itag=$currentItag triedHls=$triedHlsFallback code=${error.errorCodeName} cause=$causeMsg")
                if (!triedHlsFallback && !hlsUrl.isNullOrBlank() && baseItem != null) {
                    triedHlsFallback = true
                    Log.w(TAG, "progressive failed, falling back to HLS: ${error.errorCodeName}")
                    DriveModeStore.updateNowPlaying {
                        it.copy(isBuffering = true, streamInfo = "Beralih ke stream HLS...")
                    }
                    val hlsItem = baseItem.buildUpon().setUri(hlsUrl).build()
                    exoPlayer.setMediaSource(buildMediaSource(hlsItem, hlsUrl))
                    exoPlayer.prepare()
                    exoPlayer.play()
                    return
                }
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        streamInfo = error.message ?: "Gagal memutar stream",
                    )
                }
            }
        })

        attachLoudnessEnhancer(exoPlayer.audioSessionId)
        attachEqualizer(exoPlayer.audioSessionId)
        loudnessJob = serviceScope.launch {
            DriveModeStore.loudnessNormEnabled.collect {
                launch(Dispatchers.Main) { applyLoudnessGain() }
            }
        }
        widgetJob = serviceScope.launch {
            DriveModeStore.nowPlaying
                .distinctUntilChangedBy { Triple(it.trackId to it.title, it.artist to it.isPlaying, it.artworkUrl) }
                .collect { state ->
                    KyokuPlayerWidget.updateAll(this@PlaybackService, state)
                }
        }
        eqJob = serviceScope.launch {
            combine(DriveModeStore.eqEnabled, DriveModeStore.eqBandsMb) { enabled, bands ->
                enabled to bands
            }.collect {
                launch(Dispatchers.Main) { applyEqualizerState() }
            }
        }
        var lastProfile = DriveModeStore.dataProfile.value
        profileJob = serviceScope.launch {
            DriveModeStore.dataProfile.collect { nextProfile ->
                if (nextProfile == lastProfile) return@collect
                lastProfile = nextProfile
                val curIdx = DriveModeStore.currentIndex.value
                val track = DriveModeStore.queue.value.getOrNull(curIdx) ?: return@collect
                if (OfflineDownloadManager.isPinned(track.videoId)) return@collect
                val resolved = InnertubeClient.resolveAudio(
                    context = this@PlaybackService,
                    input = track.videoId,
                    profile = nextProfile,
                    fallbackArtwork = track.thumbnailUrl,
                ).getOrNull() ?: return@collect
                val codec = if (resolved.opus) "Opus" else "AAC"
                if (resolved.itag == currentItag) {
                    DriveModeStore.updateNowPlaying {
                        if (it.trackId == resolved.videoId) it.copy(streamInfo = "$codec ${resolved.kbps} kbps") else it
                    }
                    return@collect
                }
                launch(Dispatchers.Main) {
                    if (DriveModeStore.currentIndex.value != curIdx) return@launch
                    val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val wasPlaying = exoPlayer.isPlaying
                    currentItag = resolved.itag
                    currentLoudnessDb = resolved.loudnessDb
                    currentHlsUrl = resolved.hlsUrl
                    triedHlsFallback = false
                    applyLoudnessGain()
                    if (resolved.userAgent.isNotBlank()) {
                        httpFactory.setUserAgent(resolved.userAgent)
                    }
                    val meta = MediaMetadata.Builder()
                        .setTitle(resolved.title)
                        .setArtist(track.artist.ifBlank { resolved.artist })
                        .apply {
                            if (!resolved.artworkUrl.isNullOrBlank()) {
                                setArtworkUri(Uri.parse(resolved.artworkUrl))
                            }
                        }
                        .build()
                    val item = MediaItem.Builder()
                        .setMediaId(resolved.videoId)
                        .setCustomCacheKey("${resolved.videoId}_${resolved.itag}")
                        .setUri(resolved.url)
                        .setMediaMetadata(meta)
                        .build()
                    currentMediaItem = item
                    DriveModeStore.updateNowPlaying {
                        it.copy(
                            streamInfo = "$codec ${resolved.kbps} kbps",
                            loudnessDb = resolved.loudnessDb,
                            hlsUrl = resolved.hlsUrl,
                        )
                    }
                    exoPlayer.setMediaSource(buildMediaSource(item, resolved.url))
                    exoPlayer.prepare()
                    exoPlayer.seekTo(resumePos)
                    exoPlayer.playWhenReady = wasPlaying
                }
            }
        }
        sleepJob = serviceScope.launch {
            DriveModeStore.sleepTimerEndMs.collectLatest { endMs ->
                if (endMs <= 0L) return@collectLatest
                while (isActive) {
                    val remaining = endMs - System.currentTimeMillis()
                    if (remaining <= 0L) {
                        DriveModeStore.clearSleepTimer(this@PlaybackService)
                        launch(Dispatchers.Main) {
                            exoPlayer.pause()
                        }
                        break
                    }
                    delay(remaining.coerceAtMost(1_000L))
                }
            }
        }

        // Wrap ExoPlayer so lock screen, notification bar, and Bluetooth always see Next/Prev.
        val sessionPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }

            override fun hasNextMediaItem(): Boolean =
                DriveModeStore.currentIndex.value + 1 < DriveModeStore.queue.value.size

            override fun hasPreviousMediaItem(): Boolean =
                DriveModeStore.currentIndex.value > 0

            override fun seekToNext() = skipQueue(1)
            override fun seekToNextMediaItem() = skipQueue(1)
            override fun seekToPrevious() = skipQueue(-1)
            override fun seekToPreviousMediaItem() = skipQueue(-1)
        }

        mediaSession = MediaLibrarySession.Builder(this, sessionPlayer, buildLibraryCallback()).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_INDEX -> {
                val idx = intent.getIntExtra(EXTRA_INDEX, DriveModeStore.currentIndex.value)
                playQueueIndex(idx)
            }
            ACTION_PLAY -> exoPlayer.play()
            ACTION_PAUSE -> exoPlayer.pause()
            ACTION_NEXT -> skipQueue(1)
            ACTION_PREV -> skipQueue(-1)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun attachLoudnessEnhancer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (audioSessionId == loudnessSessionId && loudnessEnhancer != null) return
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = runCatching {
            LoudnessEnhancer(audioSessionId).also {
                loudnessSessionId = audioSessionId
            }
        }.getOrNull()
    }

    private fun attachEqualizer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (audioSessionId == eqSessionId && equalizer != null) return
        runCatching { equalizer?.release() }
        equalizer = runCatching {
            Equalizer(0, audioSessionId).also { eq ->
                eqSessionId = audioSessionId
                val range = eq.bandLevelRange
                val minMb = range.getOrNull(0)?.toInt() ?: -1500
                val maxMb = range.getOrNull(1)?.toInt() ?: 1500
                val count = eq.numberOfBands.toInt()
                val bands = buildList(count) {
                    for (i in 0 until count) {
                        val b = i.toShort()
                        add(
                            EqBandInfo(
                                index = i,
                                centerFreqHz = (eq.getCenterFreq(b) / 1000).coerceAtLeast(20),
                                minMb = minMb,
                                maxMb = maxMb,
                            ),
                        )
                    }
                }
                DriveModeStore.setEqCapabilities(
                    EqCapabilities(supported = bands.isNotEmpty(), checked = true, bands = bands),
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "Equalizer unavailable: ${err.message}")
            DriveModeStore.setEqCapabilities(
                EqCapabilities(supported = false, checked = true),
            )
        }.getOrNull()
    }

    private fun applyEqualizerState() {
        val eq = equalizer ?: return
        val enabled = DriveModeStore.eqEnabled.value
        val caps = DriveModeStore.eqCapabilities.value.bands
        if (caps.isEmpty()) return
        val levels = scaleEqBands(DriveModeStore.eqBandsMb.value, caps)
        runCatching {
            eq.enabled = enabled
            if (enabled) {
                levels.forEachIndexed { idx, mb ->
                    eq.setBandLevel(idx.toShort(), mb.toShort())
                }
            }
        }
    }

    private fun applyLoudnessGain() {
        val enhancer = loudnessEnhancer ?: return
        val enabled = DriveModeStore.loudnessNormEnabled.value
        val loudnessDb = currentLoudnessDb
        runCatching {
            if (!enabled || loudnessDb == null) {
                enhancer.setTargetGain(0)
                enhancer.enabled = false
                return@runCatching
            }
            // ytm-core returns loudness_db relative to -14.0 LUFS (+ louder, - quieter); LoudnessEnhancer only boosts cleanly.
            val gainMb = (-loudnessDb * 100.0).roundToInt().coerceIn(0, 1200)
            enhancer.setTargetGain(gainMb)
            enhancer.enabled = gainMb > 0
        }
    }

    private fun buildMediaSource(item: MediaItem, url: String): MediaSource =
        if (url.contains(".m3u8", ignoreCase = true)) {
            HlsMediaSource.Factory(httpFactory).createMediaSource(item)
        } else {
            DefaultMediaSourceFactory(cacheFactory).createMediaSource(item)
        }

    private fun handleTrackEnded() {
        if (DriveModeStore.sleepAfterCurrentTrack.value) {
            DriveModeStore.clearSleepTimer(this)
            exoPlayer.pause()
            exoPlayer.seekTo(0L)
            return
        }
        val queue = DriveModeStore.queue.value
        val cur = DriveModeStore.currentIndex.value
        if (queue.isEmpty()) return
        when (DriveModeStore.repeatMode.value) {
            RepeatMode.ONE -> {
                exoPlayer.seekTo(0L)
                exoPlayer.play()
            }
            RepeatMode.ALL -> {
                skipQueue(1)
            }
            RepeatMode.OFF -> {
                if (DriveModeStore.shuffleEnabled.value && queue.size > 1) {
                    skipQueue(1)
                } else if (cur + 1 in queue.indices) {
                    playQueueIndex(cur + 1)
                } else if (DriveModeStore.autoRadioEnabled.value) {
                    val seed = queue.getOrNull(cur) ?: queue.last()
                    fetchRadioAndContinue(seed.videoId, cur)
                } else {
                    exoPlayer.pause()
                    exoPlayer.seekTo(0L)
                }
            }
        }
    }

    private fun skipQueue(delta: Int) {
        val queue = DriveModeStore.queue.value
        val cur = DriveModeStore.currentIndex.value
        Log.d(TAG, "skipQueue delta=$delta cur=$cur size=${queue.size}")
        if (queue.isEmpty()) return
        if (delta > 0 && DriveModeStore.shuffleEnabled.value && queue.size > 1) {
            val pick = Random.nextInt(queue.size - 1)
            val next = if (pick >= cur) pick + 1 else pick
            playQueueIndex(next)
            return
        }
        if (cur + delta in queue.indices) {
            playQueueIndex(cur + delta)
            return
        }
        if (delta > 0 && DriveModeStore.autoRadioEnabled.value && DriveModeStore.repeatMode.value != RepeatMode.ALL) {
            val seed = queue.getOrNull(cur) ?: queue.last()
            fetchRadioAndContinue(seed.videoId, cur)
            return
        }
        val next = if (delta > 0) 0 else queue.lastIndex
        playQueueIndex(next)
    }

    private fun fetchRadioAndContinue(seedVideoId: String, currentIdx: Int) {
        radioJob?.cancel()
        DriveModeStore.updateNowPlaying { it.copy(isBuffering = true, streamInfo = "Mencari lagu mirip...") }
        radioJob = serviceScope.launch {
            val tracks = InnertubeClient.fetchRadio(seedVideoId, "id", "ID").getOrDefault(emptyList())
            val added = DriveModeStore.appendTracks(tracks)
            Log.d(TAG, "radio seed=$seedVideoId fetched=${tracks.size} added=$added")
            launch(Dispatchers.Main) {
                val updated = DriveModeStore.queue.value
                val nextIdx = if (added > 0 && currentIdx + 1 in updated.indices) currentIdx + 1 else 0
                if (updated.isNotEmpty()) {
                    playQueueIndex(nextIdx)
                }
            }
        }
    }

    private fun maybePrefetchRadio(curIdx: Int, queueSize: Int) {
        if (!DriveModeStore.autoRadioEnabled.value) return
        if (curIdx < queueSize - 1) return
        val seed = DriveModeStore.queue.value.getOrNull(curIdx)?.videoId ?: return
        if (seed == radioRequestedForTrackId) return
        radioRequestedForTrackId = seed
        radioJob?.cancel()
        radioJob = serviceScope.launch {
            val tracks = InnertubeClient.fetchRadio(seed, "id", "ID").getOrDefault(emptyList())
            val added = DriveModeStore.appendTracks(tracks)
            Log.d(TAG, "radio prefetch seed=$seed added=$added")
            if (added > 0) {
                launch(Dispatchers.Main) { triggerNextPrebuffer(curIdx + 1) }
            }
        }
    }

    private fun startPrebufferMonitor() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch(Dispatchers.Main) {
            while (isActive && exoPlayer.isPlaying) {
                val curIdx = DriveModeStore.currentIndex.value
                val qSize = DriveModeStore.queue.value.size
                val dur = exoPlayer.duration
                val pos = exoPlayer.currentPosition
                if (dur > 0L && curIdx != prefetchedForIndex) {
                    val remaining = dur - pos
                    val fraction = pos.toDouble() / dur.toDouble()
                    if (remaining <= 25_000L || fraction >= 0.75) {
                        prefetchedForIndex = curIdx
                        if (curIdx + 1 < qSize) {
                            triggerNextPrebuffer(curIdx + 1)
                        } else {
                            maybePrefetchRadio(curIdx, qSize)
                        }
                    }
                }
                delay(2000L)
            }
        }
    }

    private fun triggerNextPrebuffer(nextIdx: Int) {
        val queue = DriveModeStore.queue.value
        if (nextIdx !in queue.indices) return
        val profile = DriveModeStore.dataProfile.value
        val onWifi = InnertubeClient.isOnWifi(this)
        // Saver skips pre-buffer on cellular to protect user's data quota.
        if (profile == DataProfile.SAVER && !onWifi) return

        val nextTrack = queue[nextIdx]
        val maxBytes = if (onWifi || profile == DataProfile.HIGH) -1L else 1_500_000L
        Log.d(TAG, "prebuffer nextIdx=$nextIdx id=${nextTrack.videoId} maxBytes=$maxBytes")

        prefetchJob?.cancel()
        prefetchJob = serviceScope.launch {
            val audio = InnertubeClient.resolveAudio(
                context = this@PlaybackService,
                input = nextTrack.videoId,
                profile = profile,
                fallbackArtwork = nextTrack.thumbnailUrl,
            ).getOrNull() ?: return@launch
            AudioCacheManager.prebuffer(
                context = this@PlaybackService,
                videoId = audio.videoId,
                url = audio.url,
                userAgent = audio.userAgent,
                maxBytes = maxBytes,
            )
        }
    }

    private fun playQueueIndex(index: Int) {
        val queue = DriveModeStore.queue.value
        if (index !in queue.indices) return
        val track = queue[index]

        resolveJob?.cancel()
        prefetchJob?.cancel()
        prefetchedForIndex = -1
        currentItag = -1
        currentLoudnessDb = null
        currentHlsUrl = null
        currentMediaItem = null
        triedHlsFallback = false

        val isPinned = OfflineDownloadManager.isPinned(track.videoId)
        val alreadyCached = isPinned || AudioCacheManager.cachedBytes(this, track.videoId) > 256_000L
        DriveModeStore.setCurrentIndex(index)
        DriveModeStore.setLyrics(null)
        DriveModeStore.resetLyricOffset()
        DriveModeStore.updateNowPlaying {
            it.copy(
                trackId = track.videoId,
                title = track.title,
                artist = track.artist,
                artworkUrl = track.thumbnailUrl,
                isBuffering = !alreadyCached,
                isFromCache = alreadyCached,
                isPlaying = true,
                positionMs = 0L,
                durationMs = 0L,
                streamInfo = when {
                    isPinned -> "Memutar offline..."
                    alreadyCached -> "Memutar dari cache..."
                    else -> "Menyiapkan audio..."
                },
            )
        }

        resolveJob = serviceScope.launch {
            val profile = DriveModeStore.dataProfile.value
            val audioResult = InnertubeClient.resolveAudio(
                context = this@PlaybackService,
                input = track.videoId,
                profile = profile,
                fallbackArtwork = track.thumbnailUrl,
            )
            audioResult.onSuccess { audio ->
                val codec = if (audio.opus) "Opus" else "AAC"
                val isPinnedNow = OfflineDownloadManager.isPinned(audio.videoId)
                val cachedNow = isPinnedNow || AudioCacheManager.cachedBytes(this@PlaybackService, audio.videoId) > 256_000L
                val info = when {
                    isPinnedNow -> "$codec ${audio.kbps} kbps • Offline"
                    cachedNow -> "$codec ${audio.kbps} kbps • Cache"
                    else -> "$codec ${audio.kbps} kbps"
                }
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        trackId = audio.videoId,
                        title = audio.title,
                        artist = track.artist.ifBlank { audio.artist },
                        artworkUrl = audio.artworkUrl,
                        isFromCache = cachedNow,
                        streamInfo = info,
                        loudnessDb = audio.loudnessDb,
                        hlsUrl = audio.hlsUrl,
                    )
                }
                launch(Dispatchers.Main) {
                    if (DriveModeStore.currentIndex.value != index) return@launch
                    currentItag = audio.itag
                    currentLoudnessDb = audio.loudnessDb
                    currentHlsUrl = audio.hlsUrl
                    triedHlsFallback = false
                    applyLoudnessGain()
                    if (audio.userAgent.isNotBlank()) {
                        httpFactory.setUserAgent(audio.userAgent)
                    }
                    val meta = MediaMetadata.Builder()
                        .setTitle(audio.title)
                        .setArtist(track.artist.ifBlank { audio.artist })
                        .apply {
                            if (!audio.artworkUrl.isNullOrBlank()) {
                                setArtworkUri(Uri.parse(audio.artworkUrl))
                            }
                        }
                        .build()
                    val item = MediaItem.Builder()
                        .setMediaId(audio.videoId)
                        .setCustomCacheKey(if (isPinnedNow) audio.videoId else "${audio.videoId}_${audio.itag}")
                        .setUri(audio.url)
                        .setMediaMetadata(meta)
                        .build()
                    currentMediaItem = item
                    exoPlayer.setMediaSource(buildMediaSource(item, audio.url))
                    exoPlayer.prepare()
                    exoPlayer.play()
                    startPrebufferMonitor()
                }

                val lyrics = InnertubeClient.fetchLyrics(
                    context = this@PlaybackService,
                    videoId = audio.videoId,
                    title = audio.title,
                    artist = audio.artist,
                ).getOrNull()
                if (DriveModeStore.nowPlaying.value.trackId == audio.videoId) {
                    DriveModeStore.setLyrics(lyrics)
                }
            }.onFailure { err ->
                val hasOffline = OfflineDownloadManager.isPinned(track.videoId) &&
                    runCatching {
                        OfflineDownloadManager.getOfflineCache(this@PlaybackService)
                            .getCachedSpans(track.videoId)
                            .isNotEmpty()
                    }.getOrDefault(false)
                if (hasOffline) {
                    val offlineLyrics = LyricsCache.get(this@PlaybackService, track.videoId)
                    DriveModeStore.updateNowPlaying {
                        it.copy(
                            trackId = track.videoId,
                            title = track.title,
                            artist = track.artist,
                            artworkUrl = track.thumbnailUrl,
                            isFromCache = true,
                            streamInfo = "Offline",
                        )
                    }
                    DriveModeStore.setLyrics(offlineLyrics)
                    launch(Dispatchers.Main) {
                        if (DriveModeStore.currentIndex.value != index) return@launch
                        currentLoudnessDb = null
                        currentHlsUrl = null
                        triedHlsFallback = true
                        applyLoudnessGain()
                        val meta = MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .apply {
                                if (!track.thumbnailUrl.isNullOrBlank()) {
                                    setArtworkUri(Uri.parse(track.thumbnailUrl))
                                }
                            }
                            .build()
                        val item = MediaItem.Builder()
                            .setMediaId(track.videoId)
                            .setCustomCacheKey(track.videoId)
                            .setUri("https://offline.invalid/${track.videoId}")
                            .setMediaMetadata(meta)
                            .build()
                        currentMediaItem = item
                        exoPlayer.setMediaSource(DefaultMediaSourceFactory(cacheFactory).createMediaSource(item))
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                    return@onFailure
                }
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        streamInfo = err.message ?: "Gagal memuat stream",
                    )
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    private fun buildLibraryCallback(): MediaLibrarySession.Callback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableItem(AUTO_ROOT, "Kyoku", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val items = runCatching { loadBrowseChildren(parentId) }.getOrDefault(emptyList())
                val paged = paginate(items, page, pageSize)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val found = findTrackByMediaId(mediaId)
            return if (found != null) {
                Futures.immediateFuture(LibraryResult.ofItem(playableItem(mediaId, found), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch {
                val count = runCatching { searchTracksForAuto(query).size }.getOrDefault(0)
                session.notifySearchResultChanged(browser, query, count, params)
                future.set(LibraryResult.ofVoid())
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val tracks = runCatching { searchTracksForAuto(query) }.getOrDefault(emptyList())
                val items = tracks.map { playableItem("search:${it.videoId}", it) }
                val paged = paginate(items, page, pageSize)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
            return future
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val target = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: mediaItems.firstOrNull()
            if (target != null && handleAutoPlayRequest(target.mediaId)) {
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(
                        mediaItems,
                        startIndex.coerceAtLeast(0),
                        startPositionMs.coerceAtLeast(0L),
                    ),
                )
            }
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val target = mediaItems.firstOrNull()
            if (target != null) {
                handleAutoPlayRequest(target.mediaId)
            }
            return Futures.immediateFuture(mediaItems)
        }
    }

    private fun browsableItem(id: String, title: String, mediaType: Int): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .build(),
            )
            .build()

    private fun playableItem(mediaId: String, track: TrackItem): MediaItem =
        MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .apply {
                        if (!track.thumbnailUrl.isNullOrBlank()) {
                            setArtworkUri(Uri.parse(track.thumbnailUrl))
                        }
                    }
                    .build(),
            )
            .build()

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (pageSize <= 0 || page < 0) return items
        val from = (page * pageSize).coerceAtMost(items.size)
        val to = (from + pageSize).coerceAtMost(items.size)
        return items.subList(from, to)
    }

    private fun loadBrowseChildren(parentId: String): List<MediaItem> = when {
        parentId == AUTO_ROOT -> listOf(
            browsableItem(AUTO_QUEUE, "Antrian Putar", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
            browsableItem(AUTO_FAVORITES, "Favorit", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
            browsableItem(AUTO_OFFLINE, "Offline", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
            browsableItem(AUTO_PLAYLISTS, "Playlist", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
        )
        parentId == AUTO_QUEUE ->
            DriveModeStore.queue.value.map { playableItem("item:queue:${it.videoId}", it) }
        parentId == AUTO_FAVORITES ->
            DriveModeStore.favorites.value.map { playableItem("item:favorites:${it.videoId}", it) }
        parentId == AUTO_OFFLINE -> {
            OfflineDownloadManager.ensureLoaded(this)
            OfflineDownloadManager.pinnedTracks.value.map { playableItem("item:offline:${it.videoId}", it) }
        }
        parentId == AUTO_PLAYLISTS -> buildList {
            DriveModeStore.localPlaylists.value.forEach { pl ->
                add(browsableItem("local_pl:${pl.id}", pl.name, MediaMetadata.MEDIA_TYPE_PLAYLIST))
            }
            if (SessionStore.authState.value == AuthState.SIGNED_IN) {
                add(browsableItem("ytm_pl:VLLM", "Lagu Disukai (YTM)", MediaMetadata.MEDIA_TYPE_PLAYLIST))
                val saved = FeedCache.getSavedPlaylists(this@PlaybackService)
                    ?: InnertubeClient.fetchSavedPlaylists().getOrNull().orEmpty().also {
                        if (it.isNotEmpty()) FeedCache.putSavedPlaylists(this@PlaybackService, it)
                    }
                saved.forEach { card ->
                    add(browsableItem("ytm_pl:${card.browseId}", card.title, MediaMetadata.MEDIA_TYPE_PLAYLIST))
                }
            }
        }
        parentId.startsWith("local_pl:") -> {
            val id = parentId.removePrefix("local_pl:")
            val pl = DriveModeStore.localPlaylists.value.firstOrNull { it.id == id }
            pl?.tracks?.map { playableItem("item:$parentId:${it.videoId}", it) }.orEmpty()
        }
        parentId.startsWith("ytm_pl:") -> {
            val browseId = parentId.removePrefix("ytm_pl:")
            val tracks = loadYtmPlaylistTracks(browseId)
            tracks.map { playableItem("item:$parentId:${it.videoId}", it) }
        }
        else -> emptyList()
    }

    private fun loadYtmPlaylistTracks(browseId: String): List<TrackItem> =
        FeedCache.getPlaylist(this, browseId)
            ?: InnertubeClient.browsePlaylist(if (browseId == "VLLM") "LM" else browseId).getOrNull().orEmpty().also {
                if (it.isNotEmpty()) FeedCache.putPlaylist(this, browseId, it)
            }

    private fun searchTracksForAuto(query: String): List<TrackItem> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        val remote = InnertubeClient.searchSongs(clean).getOrNull().orEmpty()
        if (remote.isNotEmpty()) {
            lastAutoSearchResults = remote
            return remote
        }
        val q = clean.lowercase()
        val localPool = (OfflineDownloadManager.pinnedTracks.value +
            DriveModeStore.favorites.value +
            DriveModeStore.queue.value).distinctBy { it.videoId }
        return localPool.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }.also { lastAutoSearchResults = it }
    }

    private fun findTrackByMediaId(mediaId: String): TrackItem? {
        val vid = mediaId.substringAfterLast(":")
        return (DriveModeStore.queue.value +
            DriveModeStore.favorites.value +
            OfflineDownloadManager.pinnedTracks.value +
            lastAutoSearchResults).firstOrNull { it.videoId == vid }
    }

    private fun handleAutoPlayRequest(mediaId: String): Boolean {
        if (mediaId.startsWith("item:")) {
            val rest = mediaId.removePrefix("item:")
            val sep = rest.lastIndexOf(':')
            if (sep <= 0) return false
            val listKey = rest.substring(0, sep)
            val videoId = rest.substring(sep + 1)
            serviceScope.launch(Dispatchers.IO) {
                val tracks = when {
                    listKey == AUTO_QUEUE -> DriveModeStore.queue.value
                    listKey == AUTO_FAVORITES -> DriveModeStore.favorites.value
                    listKey == AUTO_OFFLINE -> {
                        OfflineDownloadManager.ensureLoaded(this@PlaybackService)
                        OfflineDownloadManager.pinnedTracks.value
                    }
                    listKey.startsWith("local_pl:") -> {
                        val id = listKey.removePrefix("local_pl:")
                        DriveModeStore.localPlaylists.value.firstOrNull { it.id == id }?.tracks.orEmpty()
                    }
                    listKey.startsWith("ytm_pl:") -> loadYtmPlaylistTracks(listKey.removePrefix("ytm_pl:"))
                    else -> emptyList()
                }
                val idx = tracks.indexOfFirst { it.videoId == videoId }
                if (tracks.isNotEmpty() && idx >= 0) {
                    launch(Dispatchers.Main) {
                        DriveModeStore.setQueue(tracks, idx)
                        playQueueIndex(idx)
                    }
                }
            }
            return true
        }
        if (mediaId.startsWith("search:")) {
            val videoId = mediaId.removePrefix("search:")
            val pool = lastAutoSearchResults
            val idx = pool.indexOfFirst { it.videoId == videoId }
            if (idx >= 0) {
                DriveModeStore.setQueue(pool, idx)
                playQueueIndex(idx)
                return true
            }
        }
        val fallback = findTrackByMediaId(mediaId) ?: return false
        DriveModeStore.setQueue(listOf(fallback), 0)
        playQueueIndex(0)
        return true
    }

    override fun onDestroy() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        radioJob?.cancel()
        monitorJob?.cancel()
        sleepJob?.cancel()
        loudnessJob?.cancel()
        eqJob?.cancel()
        profileJob?.cancel()
        widgetJob?.cancel()
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        loudnessSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching { equalizer?.release() }
        equalizer = null
        eqSessionId = C.AUDIO_SESSION_ID_UNSET
        serviceScope.cancel()
        mediaSession?.run {
            exoPlayer.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "YtmPlayback"
        private const val AUTO_ROOT = "root"
        private const val AUTO_QUEUE = "queue"
        private const val AUTO_FAVORITES = "favorites"
        private const val AUTO_OFFLINE = "offline"
        private const val AUTO_PLAYLISTS = "playlists"
        const val ACTION_PLAY = "id.uqi.kyoku.action.PLAY"
        const val ACTION_PAUSE = "id.uqi.kyoku.action.PAUSE"
        const val ACTION_NEXT = "id.uqi.kyoku.action.NEXT"
        const val ACTION_PREV = "id.uqi.kyoku.action.PREV"
        const val ACTION_PLAY_INDEX = "id.uqi.kyoku.action.PLAY_INDEX"
        private const val EXTRA_INDEX = "extra_index"

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, PlaybackService::class.java).setAction(action)
            ContextCompat.startForegroundService(context, intent)
        }

        fun playIndex(context: Context, index: Int) {
            val intent = Intent(context, PlaybackService::class.java)
                .setAction(ACTION_PLAY_INDEX)
                .putExtra(EXTRA_INDEX, index)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
