package id.uqi.ytmmobile.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import id.uqi.ytmmobile.data.DataProfile
import id.uqi.ytmmobile.data.InnertubeClient
import id.uqi.ytmmobile.driving.DriveModeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Persistent-cache Media3 playback service.
 *
 * - Disk cache (`SimpleCache`, LRU 250 MB) keyed by `videoId`: replays use 0 bytes network
 * - Pre-buffers next track when <= 25s remain (or >= 75% played) for smooth transitions
 * - Routes Next/Prev from both in-app intents AND lock-screen/BT commands reliably
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resolveJob: Job? = null
    private var prefetchJob: Job? = null
    private var radioJob: Job? = null
    private var monitorJob: Job? = null
    private var prefetchedForIndex = -1
    private var radioRequestedForTrackId = ""
    private var mediaSession: MediaSession? = null
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var httpFactory: DefaultHttpDataSource.Factory

    override fun onCreate() {
        super.onCreate()
        httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6000)
            .setReadTimeoutMs(9000)

        val cacheFactory = AudioCacheManager.dataSourceFactory(this, httpFactory)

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

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        isBuffering = state == Player.STATE_BUFFERING,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    )
                }
                if (state == Player.STATE_ENDED) {
                    skipQueue(1)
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
        })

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

        mediaSession = MediaSession.Builder(this, sessionPlayer).build()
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

    private fun skipQueue(delta: Int) {
        val queue = DriveModeStore.queue.value
        val cur = DriveModeStore.currentIndex.value
        Log.d(TAG, "skipQueue delta=$delta cur=$cur size=${queue.size}")
        if (queue.isEmpty()) return
        if (cur + delta in queue.indices) {
            playQueueIndex(cur + delta)
            return
        }
        if (delta > 0 && DriveModeStore.autoRadioEnabled.value) {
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

        val alreadyCached = AudioCacheManager.cachedBytes(this, track.videoId) > 256_000L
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
                streamInfo = if (alreadyCached) "Memutar dari cache..." else "Menyiapkan audio...",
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
                val cachedNow = AudioCacheManager.cachedBytes(this@PlaybackService, audio.videoId) > 256_000L
                val info = if (cachedNow) "$codec ${audio.kbps} kbps • Cache" else "$codec ${audio.kbps} kbps"
                DriveModeStore.updateNowPlaying {
                    it.copy(
                        trackId = audio.videoId,
                        title = audio.title,
                        artist = track.artist.ifBlank { audio.artist },
                        artworkUrl = audio.artworkUrl,
                        isFromCache = cachedNow,
                        streamInfo = info,
                    )
                }
                launch(Dispatchers.Main) {
                    if (DriveModeStore.currentIndex.value != index) return@launch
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
                        .setCustomCacheKey(audio.videoId)
                        .setUri(audio.url)
                        .setMediaMetadata(meta)
                        .build()
                    exoPlayer.setMediaItem(item)
                    exoPlayer.prepare()
                    exoPlayer.play()
                    startPrebufferMonitor()
                }

                val lyrics = InnertubeClient.fetchLyrics(audio.title, audio.artist).getOrNull()
                if (DriveModeStore.nowPlaying.value.trackId == audio.videoId) {
                    DriveModeStore.setLyrics(lyrics)
                }
            }.onFailure { err ->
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        radioJob?.cancel()
        monitorJob?.cancel()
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
        const val ACTION_PLAY = "id.uqi.ytmmobile.action.PLAY"
        const val ACTION_PAUSE = "id.uqi.ytmmobile.action.PAUSE"
        const val ACTION_NEXT = "id.uqi.ytmmobile.action.NEXT"
        const val ACTION_PREV = "id.uqi.ytmmobile.action.PREV"
        const val ACTION_PLAY_INDEX = "id.uqi.ytmmobile.action.PLAY_INDEX"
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
