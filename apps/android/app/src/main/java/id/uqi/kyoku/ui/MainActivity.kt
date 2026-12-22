package id.uqi.kyoku.ui

import android.Manifest
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import java.util.Locale
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import id.uqi.kyoku.data.AppUpdateInfo
import id.uqi.kyoku.data.AppUpdater
import id.uqi.kyoku.data.AuthState
import id.uqi.kyoku.data.BluetoothDeviceRule
import id.uqi.kyoku.data.DataProfile
import id.uqi.kyoku.data.EqCapabilities
import id.uqi.kyoku.data.EqProfile
import id.uqi.kyoku.data.builtInEqProfiles
import id.uqi.kyoku.data.scaleEqBands
import id.uqi.kyoku.data.SessionStore
import id.uqi.kyoku.data.FeedCache
import id.uqi.kyoku.data.HomePage
import id.uqi.kyoku.data.HomeShelf
import id.uqi.kyoku.data.InnertubeClient
import id.uqi.kyoku.data.LocalPlaylist
import id.uqi.kyoku.data.LyricsData
import id.uqi.kyoku.data.NowPlayingState
import id.uqi.kyoku.data.PlaylistCard
import id.uqi.kyoku.data.RepeatMode
import id.uqi.kyoku.data.SearchSuggestion
import id.uqi.kyoku.data.TrackItem
import id.uqi.kyoku.data.YtmCoreNative
import id.uqi.kyoku.driving.DriveModeStore
import id.uqi.kyoku.playback.AudioCacheManager
import id.uqi.kyoku.playback.OfflineDownloadManager
import id.uqi.kyoku.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Aeri desktop palette (src/theme.rs), contrast-verified WCAG AA.
private val Bg = Color(0xFF0C0A0E)
private val SurfaceBase = Color(0xFF1C1820)
private val SurfaceHigh = Color(0xFF26222A)
private val Ink = Color(0xFFF2F0F5)
private val InkMuted = Color(0xFFB2ACBA)
private val Accent = Color(0xFFFF3048)
private val AccentInk = Color(0xFFFF5C70)
private val DividerColor = Color(0xFF2A2530)

private val AeriScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Bg,
    secondary = AccentInk,
    background = Bg,
    surface = SurfaceBase,
    surfaceVariant = SurfaceHigh,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = InkMuted,
    outline = DividerColor,
)

private val HOME_GENRES = listOf(
    "Semua",
    "Pop Indo",
    "Pop",
    "Indie",
    "Rock",
    "Hip-Hop",
    "K-Pop",
    "Jazz",
    "Akustik",
)

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Rounded.Home),
    SEARCH("Cari", Icons.Rounded.Search),
    QUEUE("Antrian", Icons.AutoMirrored.Rounded.QueueMusic),
    LYRICS("Lirik", Icons.Rounded.Lyrics),
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}

class MainActivity : ComponentActivity() {
    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        SessionStore.load(this)
        DriveModeStore.loadSavedData(this)
        OfflineDownloadManager.ensureLoaded(this)
        setContent {
            MaterialTheme(colorScheme = AeriScheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    AppEntry(this)
                }
            }
        }
    }
}


@Composable
private fun AppEntry(activity: ComponentActivity) {
    val authState by SessionStore.authState.collectAsState()
    var splashDone by rememberSaveable { mutableStateOf(false) }
    var showWebLogin by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    if (!splashDone) {
        SplashScreen(onFinished = { splashDone = true })
        return
    }

    if (showWebLogin) {
        GoogleWebViewLoginScreen(
            onCookieCaptured = { cookie ->
                val ok = SessionStore.saveSignedInCookie(activity, cookie)
                showWebLogin = false
                if (ok) {
                    FeedCache.clearAll(activity)
                    loginError = null
                    Toast.makeText(activity, "Berhasil masuk YouTube Music", Toast.LENGTH_SHORT).show()
                } else {
                    loginError = "Cookie sesi tidak lengkap. Coba masuk ulang."
                }
            },
            onCancel = { showWebLogin = false },
        )
        return
    }

    if (authState == AuthState.UNDECIDED) {
        OnboardingScreen(
            errorMessage = loginError,
            onLoginWithGoogle = {
                loginError = null
                showWebLogin = true
            },
            onContinueAsGuest = {
                SessionStore.continueAsGuest(activity)
            },
        )
        return
    }

    PlayerRoot(
        activity = activity,
        authState = authState,
        onRequestSignIn = {
            loginError = null
            showWebLogin = true
        },
        onSignOut = {
            SessionStore.signOut(activity)
            FeedCache.clearAll(activity)
            Toast.makeText(activity, "Keluar dari akun", Toast.LENGTH_SHORT).show()
        },
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerRoot(
    activity: ComponentActivity,
    authState: AuthState,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isDriving by DriveModeStore.isDriving.collectAsState()
    val device by DriveModeStore.connectedDevice.collectAsState()
    val profile by DriveModeStore.dataProfile.collectAsState()
    val nowPlaying by DriveModeStore.nowPlaying.collectAsState()
    val queue by DriveModeStore.queue.collectAsState()
    val currentIndex by DriveModeStore.currentIndex.collectAsState()
    val lyrics by DriveModeStore.lyrics.collectAsState()
    val lyricOffsetMs by DriveModeStore.lyricOffsetMs.collectAsState()
    val favorites by DriveModeStore.favorites.collectAsState()
    val localPlaylists by DriveModeStore.localPlaylists.collectAsState()
    val autoDriveEnabled by DriveModeStore.autoDriveEnabled.collectAsState()
    val autoRadioEnabled by DriveModeStore.autoRadioEnabled.collectAsState()
    val shuffleEnabled by DriveModeStore.shuffleEnabled.collectAsState()
    val repeatMode by DriveModeStore.repeatMode.collectAsState()
    val loudnessNormEnabled by DriveModeStore.loudnessNormEnabled.collectAsState()
    val eqEnabled by DriveModeStore.eqEnabled.collectAsState()
    val eqPresetName by DriveModeStore.eqPresetName.collectAsState()
    val eqBandsMb by DriveModeStore.eqBandsMb.collectAsState()
    val eqCustomProfiles by DriveModeStore.eqCustomProfiles.collectAsState()
    val eqCapabilities by DriveModeStore.eqCapabilities.collectAsState()
    val sleepTimerEndMs by DriveModeStore.sleepTimerEndMs.collectAsState()
    val sleepAfterCurrentTrack by DriveModeStore.sleepAfterCurrentTrack.collectAsState()
    val btRules by DriveModeStore.btRules.collectAsState()
    val pinnedTracks by OfflineDownloadManager.pinnedTracks.collectAsState()
    val pinnedIds = remember(pinnedTracks) { pinnedTracks.map { it.videoId }.toHashSet() }
    var targetArtworkTint by remember { mutableStateOf(Color(0xFF33141C)) }
    val artworkTint by animateColorAsState(
        targetValue = targetArtworkTint,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "artworkTint",
    )
    var batchDownloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var batchDownloading by remember { mutableStateOf(false) }
    var batchDone by remember { mutableIntStateOf(0) }
    var batchTotal by remember { mutableIntStateOf(0) }
    var batchCurrentTitle by remember { mutableStateOf("") }
    val accountName by SessionStore.accountName.collectAsState()
    val accountPhotoUrl by SessionStore.accountPhotoUrl.collectAsState()

    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var offlineBytes by remember { mutableLongStateOf(0L) }

    // Per-genre in-memory + persistent disk cache (0ms switch, no reload!).
    var selectedGenre by remember { mutableStateOf("Semua") }
    var genrePages by remember { mutableStateOf<Map<String, HomePage>>(emptyMap()) }
    var homeLoading by remember { mutableStateOf(false) }
    var homeRefreshing by remember { mutableStateOf(false) }
    var homeLoadingMore by remember { mutableStateOf(false) }
    var homeError by remember { mutableStateOf<String?>(null) }

    // Playlist drill-down overlay state (online or local).
    var openedPlaylistTitle by remember { mutableStateOf<String?>(null) }
    var openedPlaylistTracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var openedPlaylistLoading by remember { mutableStateOf(false) }
    var openedPlaylistError by remember { mutableStateOf<String?>(null) }

    // Add-to-playlist modal target track, account dialog, & Bluetooth whitelist dialog.
    var playlistPickerTrack by remember { mutableStateOf<TrackItem?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showBluetoothDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val appVersion = remember { AppUpdater.currentVersionName(activity) }

    LaunchedEffect(nowPlaying.artworkUrl) {
        targetArtworkTint = extractDominantBgColor(nowPlaying.artworkUrl)
    }

    LaunchedEffect(Unit) {
        val update = withContext(Dispatchers.IO) {
            AppUpdater.checkForUpdate(activity, force = false).getOrNull()
        }
        if (update != null) {
            availableUpdate = update
        }
    }
    var sleepRemainingMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(sleepTimerEndMs) {
        if (sleepTimerEndMs <= 0L) {
            sleepRemainingMs = 0L
            return@LaunchedEffect
        }
        while (true) {
            val left = (sleepTimerEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
            sleepRemainingMs = left
            if (left == 0L) break
            delay(1_000L)
        }
    }

    // YouTube Music Library playlists (synced when signed in, cached locally).
    var ytmPlaylists by remember { mutableStateOf<List<PlaylistCard>>(emptyList()) }
    var ytmPlaylistsLoading by remember { mutableStateOf(false) }
    var ytmPlaylistsError by remember { mutableStateOf<String?>(null) }

    fun toast(msg: String) {
        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
    }

    fun refreshCacheSize() {
        cacheBytes = AudioCacheManager.totalCacheBytes(activity)
        offlineBytes = OfflineDownloadManager.totalOfflineBytes(activity)
    }

    fun toggleOfflineTrack(track: TrackItem) {
        if (OfflineDownloadManager.isPinned(track.videoId)) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    OfflineDownloadManager.unpinTrack(activity, track.videoId)
                }
                refreshCacheSize()
                toast("Dihapus dari offline")
            }
            return
        }
        toast("Menyimpan offline...")
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                val audio = InnertubeClient.resolveAudio(
                    context = activity,
                    input = track.videoId,
                    profile = profile,
                    fallbackArtwork = track.thumbnailUrl,
                ).getOrElse { return@withContext Result.failure(it) }
                OfflineDownloadManager.pinTrack(activity, track, audio.url, audio.userAgent)
            }
            refreshCacheSize()
            res.onSuccess {
                toast("Tersimpan offline")
            }.onFailure { err ->
                toast(err.message ?: "Gagal menyimpan offline")
            }
        }
    }

    fun downloadPlaylistOffline(tracks: List<TrackItem>) {
        val pending = tracks.filterNot { OfflineDownloadManager.isPinned(it.videoId) }
        if (pending.isEmpty()) {
            toast("Semua lagu di playlist ini sudah tersimpan offline")
            return
        }
        batchDownloadJob?.cancel()
        batchDownloading = true
        batchDone = 0
        batchTotal = pending.size
        batchCurrentTitle = pending.first().title
        batchDownloadJob = scope.launch {
            var okCount = 0
            for ((idx, track) in pending.withIndex()) {
                batchCurrentTitle = track.title
                batchDone = idx
                val res = withContext(Dispatchers.IO) {
                    val audio = InnertubeClient.resolveAudio(
                        context = activity,
                        input = track.videoId,
                        profile = profile,
                        fallbackArtwork = track.thumbnailUrl,
                    ).getOrElse { return@withContext Result.failure(it) }
                    OfflineDownloadManager.pinTrack(activity, track, audio.url, audio.userAgent)
                }
                if (res.isSuccess) okCount++
                batchDone = idx + 1
            }
            batchDownloading = false
            batchCurrentTitle = ""
            refreshCacheSize()
            toast("$okCount/${pending.size} lagu disimpan offline")
        }
    }

    fun loadHomeForGenre(genre: String, forceRefresh: Boolean = false) {
        selectedGenre = genre
        homeError = null

        if (!forceRefresh) {
            // 1. Instant hit from in-memory map.
            if (genrePages.containsKey(genre)) {
                homeLoading = false
                return
            }
            // 2. Instant hit from persistent disk cache.
            val disk = FeedCache.getFeed(activity, "home_$genre")
            if (disk != null && disk.shelves.isNotEmpty()) {
                genrePages = genrePages + (genre to disk)
                homeLoading = false
                return
            }
        }

        if (forceRefresh) homeRefreshing = true else homeLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (genre == "Semua") {
                    val homeRes = InnertubeClient.fetchHomePage("id", "ID").getOrNull()
                    val explore = InnertubeClient.fetchExploreShelves("id", "ID").getOrDefault(emptyList())
                    val merged = ((homeRes?.shelves ?: emptyList()) + explore.filter { sh ->
                        sh.title.contains("Album", ignoreCase = true) ||
                            sh.title.contains("Trending", ignoreCase = true)
                    }).distinctBy { it.title }
                    if (merged.isEmpty()) Result.failure(Exception("Gagal memuat rekomendasi."))
                    else Result.success(HomePage(merged, homeRes?.continuation))
                } else {
                    val songsPage = InnertubeClient.searchSongsPage("$genre hits").getOrNull()
                    val pls = InnertubeClient.searchPlaylists("$genre playlist").getOrDefault(emptyList())
                    val shelves = buildList {
                        if (pls.isNotEmpty()) add(HomeShelf("Playlist $genre", emptyList(), pls.take(10)))
                        if (!songsPage?.songs.isNullOrEmpty()) add(HomeShelf("Lagu $genre", songsPage!!.songs, emptyList()))
                    }
                    if (shelves.isEmpty()) Result.failure(Exception("Tidak ada rekomendasi $genre."))
                    else Result.success(HomePage(shelves, songsPage?.continuation))
                }
            }
            homeLoading = false
            homeRefreshing = false
            result.onSuccess { page ->
                genrePages = genrePages + (genre to page)
                FeedCache.putFeed(activity, "home_$genre", page)
            }.onFailure { homeError = it.message ?: "Gagal memuat rekomendasi." }
        }
    }

    fun loadMoreForGenre(genre: String) {
        if (homeLoading || homeRefreshing || homeLoadingMore) return
        val current = genrePages[genre] ?: return
        val token = current.continuation ?: return
        homeLoadingMore = true
        scope.launch {
            val next = withContext(Dispatchers.IO) {
                if (genre == "Semua") {
                    InnertubeClient.fetchHomeMore(token, "id", "ID").getOrNull()?.let { more ->
                        val merged = (current.shelves + more.shelves).distinctBy { it.title }
                        HomePage(merged, more.continuation)
                    }
                } else {
                    InnertubeClient.searchSongsMore(token).getOrNull()?.let { more ->
                        val updatedShelves = current.shelves.map { sh ->
                            if (sh.songs.isEmpty()) sh
                            else {
                                val existing = sh.songs.map { it.videoId }.toHashSet()
                                val fresh = more.songs.filter { existing.add(it.videoId) }
                                sh.copy(songs = sh.songs + fresh)
                            }
                        }
                        HomePage(updatedShelves, more.continuation)
                    }
                }
            }
            homeLoadingMore = false
            if (next != null) {
                genrePages = genrePages + (genre to next)
                FeedCache.putFeed(activity, "home_$genre", next)
            }
        }
    }

    fun openOnlinePlaylist(card: PlaylistCard, forceRefresh: Boolean = false) {
        openedPlaylistTitle = card.title
        openedPlaylistError = null
        if (!forceRefresh) {
            val cached = FeedCache.getPlaylist(activity, card.browseId)
            if (cached != null && cached.isNotEmpty()) {
                openedPlaylistTracks = cached
                openedPlaylistLoading = false
                return
            }
        }
        openedPlaylistTracks = emptyList()
        openedPlaylistLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) { InnertubeClient.browsePlaylist(card.browseId) }
            openedPlaylistLoading = false
            res.onSuccess {
                openedPlaylistTracks = it
                FeedCache.putPlaylist(activity, card.browseId, it)
            }.onFailure { openedPlaylistError = it.message ?: "Gagal membuka playlist." }
        }
    }

    fun loadYtmLibraryPlaylists(forceRefresh: Boolean = false) {
        if (authState != AuthState.SIGNED_IN) {
            ytmPlaylists = emptyList()
            ytmPlaylistsError = null
            ytmPlaylistsLoading = false
            return
        }
        ytmPlaylistsError = null
        if (!forceRefresh) {
            val cached = FeedCache.getSavedPlaylists(activity)
            if (cached != null && cached.isNotEmpty()) {
                ytmPlaylists = cached
                ytmPlaylistsLoading = false
                return
            }
        }
        ytmPlaylistsLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) { InnertubeClient.fetchSavedPlaylists("id", "ID") }
            ytmPlaylistsLoading = false
            res.onSuccess { list ->
                ytmPlaylists = list.filterNot { it.browseId == "VLLM" || it.browseId == "LM" }
                FeedCache.putSavedPlaylists(activity, ytmPlaylists)
            }.onFailure {
                ytmPlaylistsError = it.message ?: "Gagal memuat playlist YouTube Music."
            }
        }
    }

    fun openLocalPlaylist(pl: LocalPlaylist) {
        openedPlaylistTitle = pl.name
        openedPlaylistTracks = pl.tracks
        openedPlaylistError = null
        openedPlaylistLoading = false
    }

    fun togglePlayPause() {
        val c = controller
        if (c != null && nowPlaying.trackId.isNotBlank()) {
            val next = !c.isPlaying
            DriveModeStore.updateNowPlaying { it.copy(isPlaying = next) }
            if (next) c.play() else c.pause()
        } else if (nowPlaying.trackId.isNotBlank()) {
            PlaybackService.sendAction(
                activity,
                if (nowPlaying.isPlaying) PlaybackService.ACTION_PAUSE else PlaybackService.ACTION_PLAY,
            )
        }
    }

    // Route Next/Prev directly to PlaybackService so it never gets dropped silently by MediaController.
    fun skipNext() {
        if (queue.isEmpty()) {
            toast("Antrian kosong")
            return
        }
        PlaybackService.sendAction(activity, PlaybackService.ACTION_NEXT)
    }

    fun skipPrev() {
        if (queue.isEmpty()) {
            toast("Antrian kosong")
            return
        }
        PlaybackService.sendAction(activity, PlaybackService.ACTION_PREV)
    }

    fun playTracks(tracks: List<TrackItem>, idx: Int) {
        if (idx !in tracks.indices) return
        val t = tracks[idx]
        DriveModeStore.setQueue(tracks, idx)
        DriveModeStore.updateNowPlaying {
            it.copy(
                trackId = t.videoId,
                title = t.title,
                artist = t.artist,
                artworkUrl = t.thumbnailUrl,
                isPlaying = true,
                isBuffering = true,
            )
        }
        PlaybackService.playIndex(activity, idx)
    }

    fun playNextTrack(track: TrackItem) {
        val shouldStart = DriveModeStore.insertPlayNext(track)
        if (shouldStart) {
            playTracks(listOf(track), 0)
        } else {
            toast("Diputar berikutnya: ${track.title}")
        }
    }

    fun addTrackToQueue(track: TrackItem) {
        val shouldStart = DriveModeStore.appendToQueue(track)
        if (shouldStart) {
            playTracks(listOf(track), 0)
        } else {
            toast("Ditambah ke antrian: ${track.title}")
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {}

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isNotEmpty()) permLauncher.launch(perms.toTypedArray())
        loadHomeForGenre("Semua")
        refreshCacheSize()
    }

    var lastAuthState by remember { mutableStateOf(authState) }
    LaunchedEffect(authState) {
        if (authState == AuthState.SIGNED_IN) {
            val res = withContext(Dispatchers.IO) { InnertubeClient.fetchAccountProfile() }
            res.onSuccess { (name, photo) ->
                if (name != null || photo != null) {
                    SessionStore.saveAccountProfile(activity, name, photo)
                }
            }
            loadYtmLibraryPlaylists(forceRefresh = false)
        } else {
            ytmPlaylists = emptyList()
        }
        if (authState != lastAuthState) {
            lastAuthState = authState
            genrePages = emptyMap()
            FeedCache.clearAll(activity)
            loadHomeForGenre(selectedGenre, forceRefresh = true)
            if (authState == AuthState.SIGNED_IN) {
                loadYtmLibraryPlaylists(forceRefresh = true)
            }
        }
    }

    DisposableEffect(activity) {
        val token = SessionToken(activity, ComponentName(activity, PlaybackService::class.java))
        val future = MediaController.Builder(activity, token).buildAsync()
        future.addListener({ controller = future.get() }, ContextCompat.getMainExecutor(activity))
        onDispose {
            MediaController.releaseFuture(future)
            controller = null
        }
    }

    LaunchedEffect(nowPlaying.isPlaying, controller, activeTab) {
        val interval = if (activeTab == AppTab.LYRICS) 120L else 350L
        while (nowPlaying.isPlaying && controller != null) {
            positionMs = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            durationMs = controller?.duration?.coerceAtLeast(0L) ?: nowPlaying.durationMs
            delay(interval)
        }
    }

    val adjustedPositionMs = (positionMs + lyricOffsetMs).coerceAtLeast(0L)
    val activeLyricIndex = remember(lyrics, adjustedPositionMs) {
        val lines = lyrics?.lines ?: return@remember -1
        if (lyrics?.synced != true) return@remember -1
        lines.indexOfLast { (it.timeMs ?: Long.MAX_VALUE) <= adjustedPositionMs }
    }
    val activeLine = if (activeLyricIndex >= 0) lyrics?.lines?.getOrNull(activeLyricIndex)?.text.orEmpty() else ""

    BackHandler(enabled = showNowPlaying || openedPlaylistTitle != null || isDriving) {
        when {
            isDriving -> DriveModeStore.setDriving(false)
            showNowPlaying -> showNowPlaying = false
            openedPlaylistTitle != null -> openedPlaylistTitle = null
        }
    }

    if (isDriving) {
        DrivingScreen(
            deviceName = device ?: "Bluetooth",
            state = nowPlaying,
            activeLyric = activeLine,
            onPrev = ::skipPrev,
            onTogglePlay = ::togglePlayPause,
            onNext = ::skipNext,
            onOpenBluetoothSettings = { showBluetoothDialog = true },
            onExitDriving = { DriveModeStore.setDriving(false) },
        )
        if (showSleepTimerDialog) {
            SleepTimerDialog(
                sleepTimerEndMs = sleepTimerEndMs,
                sleepRemainingMs = sleepRemainingMs,
                sleepAfterCurrentTrack = sleepAfterCurrentTrack,
                onSelectMinutes = { mins ->
                    DriveModeStore.setSleepTimerMinutes(activity, mins)
                    showSleepTimerDialog = false
                },
                onSelectAfterTrack = {
                    DriveModeStore.setSleepAfterTrack(activity, true)
                    showSleepTimerDialog = false
                },
                onClear = {
                    DriveModeStore.clearSleepTimer(activity)
                    showSleepTimerDialog = false
                },
                onDismiss = { showSleepTimerDialog = false },
            )
        }

        if (showBluetoothDialog) {
            BluetoothSettingsDialog(
                activity = activity,
                autoDriveEnabled = autoDriveEnabled,
                rules = btRules,
                onToggleAutoDrive = { DriveModeStore.setAutoDriveEnabled(activity, it) },
                onUpsertDevice = { addr, name, play, pause ->
                    DriveModeStore.upsertDeviceRule(activity, addr, name, play, pause)
                },
                onRemoveDeviceByAddress = { DriveModeStore.removeDeviceRuleByAddress(activity, it) },
                onRemoveRuleAt = { DriveModeStore.removeRuleAt(activity, it) },
                onDismiss = { showBluetoothDialog = false },
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(Bg)) {
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            containerColor = Bg,
            bottomBar = {
                Column(modifier = Modifier.background(Bg)) {
                    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    if (!imeOpen && nowPlaying.trackId.isNotBlank()) {
                        MiniPlayerBar(
                            state = nowPlaying,
                            progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onOpenNowPlaying = { showNowPlaying = true },
                            onTogglePlay = ::togglePlayPause,
                            onNext = ::skipNext,
                        )
                    }
                    if (!imeOpen) NavigationBar(containerColor = SurfaceBase, tonalElevation = 0.dp) {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab && openedPlaylistTitle == null,
                                onClick = {
                                    openedPlaylistTitle = null
                                    activeTab = tab
                                    if (tab == AppTab.QUEUE) refreshCacheSize()
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AccentInk,
                                    selectedTextColor = Ink,
                                    indicatorColor = SurfaceHigh,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (openedPlaylistTitle != null) {
                    PlaylistDetailScreen(
                        title = openedPlaylistTitle.orEmpty(),
                        tracks = openedPlaylistTracks,
                        loading = openedPlaylistLoading,
                        error = openedPlaylistError,
                        favorites = favorites,
                        pinnedIds = pinnedIds,
                        currentTrackId = nowPlaying.trackId,
                        onBack = { openedPlaylistTitle = null },
                        onPlay = ::playTracks,
                        onPlayNext = ::playNextTrack,
                        onAddToQueue = ::addTrackToQueue,
                        onAddToPlaylist = { playlistPickerTrack = it },
                        onToggleOffline = ::toggleOfflineTrack,
                        batchDownloading = batchDownloading,
                        batchDone = batchDone,
                        batchTotal = batchTotal,
                        batchCurrentTitle = batchCurrentTitle,
                        onDownloadAllOffline = { downloadPlaylistOffline(openedPlaylistTracks) },
                        onCancelBatchDownload = {
                            batchDownloadJob?.cancel()
                            batchDownloading = false
                            batchCurrentTitle = ""
                            refreshCacheSize()
                            toast("Unduhan playlist dibatalkan")
                        },
                        onToggleFav = { DriveModeStore.toggleFavorite(activity, it) },
                    )
                } else {
                    when (activeTab) {
                        AppTab.HOME -> HomeScreen(
                            selectedGenre = selectedGenre,
                            shelves = genrePages[selectedGenre]?.shelves.orEmpty(),
                            hasMore = genrePages[selectedGenre]?.continuation != null,
                            loading = homeLoading && genrePages[selectedGenre] == null,
                            refreshing = homeRefreshing,
                            loadingMore = homeLoadingMore,
                            error = if (genrePages[selectedGenre] == null) homeError else null,
                            favorites = favorites,
                            pinnedIds = pinnedIds,
                            currentTrackId = nowPlaying.trackId,
                            profile = profile,
                            onSelectGenre = { g -> loadHomeForGenre(g, forceRefresh = false) },
                            onRefresh = { loadHomeForGenre(selectedGenre, forceRefresh = true) },
                            onLoadMore = { loadMoreForGenre(selectedGenre) },
                            authState = authState,
                            accountName = accountName,
                            accountPhotoUrl = accountPhotoUrl,
                            onOpenAccount = { showAccountDialog = true },
                            onOpenDriving = { DriveModeStore.setDriving(true, "Manual") },
                            onOpenPlaylist = ::openOnlinePlaylist,
                            onPlay = ::playTracks,
                            onPlayNext = ::playNextTrack,
                            onAddToQueue = ::addTrackToQueue,
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onToggleOffline = ::toggleOfflineTrack,
                            onToggleFav = { DriveModeStore.toggleFavorite(activity, it) },
                        )
                        AppTab.SEARCH -> SearchScreen(
                            favorites = favorites,
                            pinnedIds = pinnedIds,
                            currentTrackId = nowPlaying.trackId,
                            onOpenPlaylist = ::openOnlinePlaylist,
                            onPlay = ::playTracks,
                            onPlayNext = ::playNextTrack,
                            onAddToQueue = ::addTrackToQueue,
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onToggleOffline = ::toggleOfflineTrack,
                            onToggleFav = { DriveModeStore.toggleFavorite(activity, it) },
                        )
                        AppTab.QUEUE -> QueueScreen(
                            queue = queue,
                            currentIndex = currentIndex,
                            favorites = favorites,
                            pinnedTracks = pinnedTracks,
                            playlists = localPlaylists,
                            authState = authState,
                            ytmPlaylists = ytmPlaylists,
                            ytmPlaylistsLoading = ytmPlaylistsLoading,
                            ytmPlaylistsError = ytmPlaylistsError,
                            onRefreshYtmPlaylists = { loadYtmLibraryPlaylists(forceRefresh = true) },
                            onOpenLikedSongs = {
                                openOnlinePlaylist(
                                    PlaylistCard(browseId = "LM", title = "Lagu Disukai", subtitle = "YouTube Music"),
                                    forceRefresh = false,
                                )
                            },
                            onOpenOnlinePlaylist = { card -> openOnlinePlaylist(card, forceRefresh = false) },
                            onRequestSignIn = onRequestSignIn,
                            cacheBytes = cacheBytes,
                            offlineBytes = offlineBytes,
                            onClearCache = {
                                AudioCacheManager.clearCache(activity)
                                refreshCacheSize()
                                toast("Cache audio dihapus")
                            },
                            onPlayIndex = { idx -> playTracks(queue, idx) },
                            onPlayFavorites = { idx -> playTracks(favorites, idx) },
                            onPlayOffline = { idx -> playTracks(pinnedTracks, idx) },
                            onPlayNext = ::playNextTrack,
                            onAddToQueue = ::addTrackToQueue,
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onToggleOffline = ::toggleOfflineTrack,
                            onOpenLocalPlaylist = ::openLocalPlaylist,
                            onCreatePlaylist = { name ->
                                DriveModeStore.createPlaylist(activity, name)
                                toast("Playlist '$name' dibuat")
                            },
                            onDeletePlaylist = { pl ->
                                DriveModeStore.deletePlaylist(activity, pl.id)
                                toast("Playlist dihapus")
                            },
                            onToggleFav = { DriveModeStore.toggleFavorite(activity, it) },
                        )
                        AppTab.LYRICS -> LyricsScreen(
                            state = nowPlaying,
                            lyrics = lyrics,
                            activeIndex = activeLyricIndex,
                            positionMs = adjustedPositionMs,
                            rawPositionMs = positionMs,
                            durationMs = durationMs.coerceAtLeast(nowPlaying.durationMs),
                            lyricOffsetMs = lyricOffsetMs,
                            onShiftOffset = DriveModeStore::shiftLyricOffset,
                            onResetOffset = DriveModeStore::resetLyricOffset,
                            onPrev = ::skipPrev,
                            onTogglePlay = ::togglePlayPause,
                            onNext = ::skipNext,
                            tintBg = artworkTint,
                            onSeekTo = { ms ->
                                positionMs = ms
                                controller?.seekTo(ms)
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            val currentTrack = queue.getOrNull(currentIndex)
            val isFav = currentTrack != null && favorites.any { it.videoId == currentTrack.videoId }
            val sleepLabel = when {
                sleepTimerEndMs > 0L && sleepRemainingMs > 0L -> "Timer ${formatTime(sleepRemainingMs)}"
                sleepAfterCurrentTrack -> "Akhir lagu"
                else -> "Timer tidur"
            }
            val sleepActive = sleepTimerEndMs > 0L || sleepAfterCurrentTrack
            NowPlayingSheet(
                state = nowPlaying,
                positionMs = positionMs,
                durationMs = durationMs.coerceAtLeast(nowPlaying.durationMs),
                activeLyric = activeLine,
                isFav = isFav,
                profile = profile,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                sleepLabel = sleepLabel,
                sleepActive = sleepActive,
                tintBg = artworkTint,
                eqActive = eqEnabled,
                eqLabel = if (eqEnabled) "EQ: $eqPresetName" else "EQ",
                onSelectProfile = { DriveModeStore.setDataProfile(activity, it) },
                onToggleShuffle = { DriveModeStore.toggleShuffle(activity) },
                onCycleRepeat = { DriveModeStore.cycleRepeatMode(activity) },
                onOpenSleepTimer = { showSleepTimerDialog = true },
                onOpenEqualizer = { showEqualizerDialog = true },
                onDismiss = { showNowPlaying = false },
                onToggleFav = {
                    currentTrack?.let { DriveModeStore.toggleFavorite(activity, it) }
                },
                onAddToPlaylist = {
                    currentTrack?.let { playlistPickerTrack = it }
                },
                onSeek = { ms ->
                    positionMs = ms
                    controller?.seekTo(ms)
                },
                onPrev = ::skipPrev,
                onTogglePlay = ::togglePlayPause,
                onNext = ::skipNext,
                onOpenLyrics = {
                    showNowPlaying = false
                    activeTab = AppTab.LYRICS
                },
                onOpenDriving = {
                    showNowPlaying = false
                    DriveModeStore.setDriving(true, "Manual")
                },
            )
        }

        if (showAccountDialog) {
            AlertDialog(
                onDismissRequest = { showAccountDialog = false },
                containerColor = SurfaceBase,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (authState == AuthState.SIGNED_IN && !accountPhotoUrl.isNullOrBlank()) {
                            AlbumArtwork(
                                url = accountPhotoUrl,
                                contentDescription = accountName ?: "Profil",
                                cornerRadius = 18.dp,
                                maxPx = 128,
                                modifier = Modifier.size(36.dp).clip(CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            if (authState == AuthState.SIGNED_IN) (accountName ?: "Akun YouTube Music") else "Mode Tamu (Guest)",
                            color = Ink,
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (authState == AuthState.SIGNED_IN) {
                                "Sesi tersimpan terenkripsi di Android Keystore. Rekomendasi Beranda dan Playlist mengikuti akunmu."
                            } else {
                                "Masuk dengan akun YouTube Music untuk sinkron algoritma rekomendasi dan playlist pribadimu."
                            },
                            color = InkMuted,
                            fontSize = 13.sp,
                        )
                        HorizontalDivider(color = DividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Up Next Radio", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Lanjut putar lagu mirip saat antrian habis", color = InkMuted, fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = autoRadioEnabled,
                                onCheckedChange = { DriveModeStore.setAutoRadioEnabled(activity, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Bg),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Normalisasi Volume (LUFS)", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Seimbangkan volume lagu pelan ke target -14 LUFS", color = InkMuted, fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = loudnessNormEnabled,
                                onCheckedChange = { DriveModeStore.setLoudnessNormEnabled(activity, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Bg),
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                showAccountDialog = false
                                showEqualizerDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (eqEnabled) AccentInk else Ink,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (eqEnabled) "Equalizer ($eqPresetName)" else "Equalizer (Mati)",
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                showAccountDialog = false
                                showBluetoothDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Whitelist Bluetooth", fontSize = 13.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            enabled = !checkingUpdate,
                            onClick = {
                                checkingUpdate = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        AppUpdater.checkForUpdate(activity, force = true)
                                    }
                                    checkingUpdate = false
                                    result.onSuccess { info ->
                                        if (info != null) {
                                            showAccountDialog = false
                                            availableUpdate = info
                                        } else {
                                            toast("Sudah versi terbaru (v$appVersion)")
                                        }
                                    }.onFailure { err ->
                                        toast(err.message ?: "Gagal cek update")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (checkingUpdate) "Mengecek update..." else "Cek Update (v$appVersion)",
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (authState == AuthState.SIGNED_IN) {
                        TextButton(onClick = { showAccountDialog = false; onSignOut() }) {
                            Text("Keluar Akun", color = AccentInk)
                        }
                    } else {
                        TextButton(onClick = { showAccountDialog = false; onRequestSignIn() }) {
                            Text("Masuk YouTube Music", color = AccentInk)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAccountDialog = false }) {
                        Text("Tutup", color = InkMuted)
                    }
                },
            )
        }

        if (showSleepTimerDialog) {
            SleepTimerDialog(
                sleepTimerEndMs = sleepTimerEndMs,
                sleepRemainingMs = sleepRemainingMs,
                sleepAfterCurrentTrack = sleepAfterCurrentTrack,
                onSelectMinutes = { mins ->
                    DriveModeStore.setSleepTimerMinutes(activity, mins)
                    showSleepTimerDialog = false
                },
                onSelectAfterTrack = {
                    DriveModeStore.setSleepAfterTrack(activity, true)
                    showSleepTimerDialog = false
                },
                onClear = {
                    DriveModeStore.clearSleepTimer(activity)
                    showSleepTimerDialog = false
                },
                onDismiss = { showSleepTimerDialog = false },
            )
        }

        if (showEqualizerDialog) {
            EqualizerDialog(
                enabled = eqEnabled,
                activePreset = eqPresetName,
                bandsMb = eqBandsMb,
                customProfiles = eqCustomProfiles,
                capabilities = eqCapabilities,
                onToggleEnabled = { DriveModeStore.setEqEnabled(activity, it) },
                onSelectProfile = { DriveModeStore.applyEqProfile(activity, it) },
                onChangeBand = { bandIdx, mb -> DriveModeStore.setEqBandLevel(activity, bandIdx, mb) },
                onSaveCustom = { name ->
                    val ok = DriveModeStore.saveCustomEqProfile(activity, name)
                    if (ok) toast("Preset \"$name\" disimpan") else toast("Nama preset tidak valid atau dipakai bawaan")
                    ok
                },
                onDeleteCustom = { name ->
                    DriveModeStore.deleteCustomEqProfile(activity, name)
                    toast("Preset \"$name\" dihapus")
                },
                onResetFlat = {
                    DriveModeStore.applyEqProfile(activity, builtInEqProfiles.first())
                },
                onDismiss = { showEqualizerDialog = false },
            )
        }

        availableUpdate?.let { info ->
            UpdateAvailableDialog(
                info = info,
                currentVersion = appVersion,
                onOpenBrowser = {
                    val target = info.apkUrl ?: info.htmlUrl
                    val opened = runCatching {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                    }.isSuccess
                    if (!opened) toast("Tidak bisa membuka tautan update")
                },
                onInstallFile = { file ->
                    AppUpdater.launchInstaller(activity, file)
                        .onSuccess { opened ->
                            if (!opened) toast("Izinkan install aplikasi, lalu ketuk Install")
                        }
                        .onFailure { err ->
                            toast(err.message ?: "Gagal membuka installer")
                        }
                },
                onIgnore = {
                    AppUpdater.ignoreVersion(activity, info.version)
                    toast("Update v${info.version} diabaikan")
                    availableUpdate = null
                },
                onDismiss = { availableUpdate = null },
            )
        }

        if (showBluetoothDialog) {
            BluetoothSettingsDialog(
                activity = activity,
                autoDriveEnabled = autoDriveEnabled,
                rules = btRules,
                onToggleAutoDrive = { DriveModeStore.setAutoDriveEnabled(activity, it) },
                onUpsertDevice = { addr, name, play, pause ->
                    DriveModeStore.upsertDeviceRule(activity, addr, name, play, pause)
                },
                onRemoveDeviceByAddress = { DriveModeStore.removeDeviceRuleByAddress(activity, it) },
                onRemoveRuleAt = { DriveModeStore.removeRuleAt(activity, it) },
                onDismiss = { showBluetoothDialog = false },
            )
        }

        playlistPickerTrack?.let { target ->
            AddToPlaylistDialog(
                track = target,
                playlists = localPlaylists,
                onDismiss = { playlistPickerTrack = null },
                onPick = { pl ->
                    DriveModeStore.addTrackToPlaylist(activity, pl.id, target)
                    playlistPickerTrack = null
                    toast("Ditambah ke '${pl.name}'")
                },
                onCreate = { name ->
                    val pl = DriveModeStore.createPlaylist(activity, name, target)
                    playlistPickerTrack = null
                    toast("Disimpan ke playlist '${pl.name}'")
                },
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    selectedGenre: String,
    shelves: List<HomeShelf>,
    hasMore: Boolean,
    loading: Boolean,
    refreshing: Boolean,
    loadingMore: Boolean,
    error: String?,
    favorites: List<TrackItem>,
    pinnedIds: Set<String>,
    currentTrackId: String,
    profile: DataProfile,
    onSelectGenre: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    authState: AuthState,
    accountName: String?,
    accountPhotoUrl: String?,
    onOpenAccount: () -> Unit,
    onOpenDriving: () -> Unit,
    onOpenPlaylist: (PlaylistCard) -> Unit,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onAddToPlaylist: (TrackItem) -> Unit,
    onToggleOffline: (TrackItem) -> Unit,
    onToggleFav: (TrackItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, selectedGenre, hasMore, loadingMore) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last to info.totalItemsCount
        }.collect { (last, total) ->
            if (hasMore && !loadingMore && total > 3 && last >= total - 3) {
                onLoadMore()
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { KyokuMark(size = 28.dp); Spacer(Modifier.width(8.dp)); Text("Kyoku", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    Text(
                        "${if (authState == AuthState.SIGNED_IN) (accountName ?: "Akun YTM") else "Tamu"} • ${profile.label} ${profile.maxKbps} kbps",
                        color = InkMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang rekomendasi", tint = Ink)
                    }
                    IconButton(onClick = onOpenDriving) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = "Buka Mode Perjalanan", tint = AccentInk)
                    }
                    IconButton(onClick = onOpenAccount) {
                        if (authState == AuthState.SIGNED_IN && !accountPhotoUrl.isNullOrBlank()) {
                            AlbumArtwork(
                                url = accountPhotoUrl,
                                contentDescription = accountName ?: "Profil YouTube Music",
                                cornerRadius = 15.dp,
                                maxPx = 128,
                                modifier = Modifier.size(30.dp).clip(CircleShape),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = if (authState == AuthState.SIGNED_IN) "Akun YouTube Music" else "Mode Tamu, masuk akun",
                                tint = if (authState == AuthState.SIGNED_IN) AccentInk else InkMuted,
                            )
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                items(HOME_GENRES) { genre ->
                    FilterChip(
                        selected = genre == selectedGenre,
                        onClick = { onSelectGenre(genre) },
                        label = { Text(genre, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent,
                            selectedLabelColor = Bg,
                            containerColor = SurfaceBase,
                            labelColor = Ink,
                        ),
                    )
                }
            }
        }

        if (loading) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = Accent, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Memuat $selectedGenre...", color = InkMuted, fontSize = 13.sp)
                }
            }
            return@LazyColumn
        }

        if (error != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(error, color = AccentInk, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onRefresh) { Text("Coba lagi") }
                }
            }
            return@LazyColumn
        }

        shelves.forEach { shelf ->
            item(key = "hdr-${shelf.title}") {
                Text(
                    shelf.title,
                    color = Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                )
            }
            if (shelf.playlists.isNotEmpty()) {
                item(key = "pl-${shelf.title}") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.playlists) { card ->
                            PlaylistTile(card = card, onClick = { onOpenPlaylist(card) })
                        }
                    }
                }
            }
            if (shelf.songs.isNotEmpty()) {
                itemsIndexed(shelf.songs) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.videoId == currentTrackId,
                        isFav = favorites.any { it.videoId == track.videoId },
                        isPinned = track.videoId in pinnedIds,
                        onClick = { onPlay(shelf.songs, idx) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onToggleOffline = { onToggleOffline(track) },
                        onToggleFav = { onToggleFav(track) },
                    )
                }
            }
        }

        if (loadingMore) {
            item(key = "home-load-more") {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent, modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                }
            }
        }
    }
    }
}

@Composable
private fun PlaylistTile(card: PlaylistCard, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        AlbumArtwork(
            url = card.thumbnailUrl,
            contentDescription = card.title,
            cornerRadius = 12.dp,
            maxPx = 300,
            modifier = Modifier.size(146.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            card.title,
            color = Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotBlank()) {
            Text(card.subtitle, color = InkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaylistDetailScreen(
    title: String,
    tracks: List<TrackItem>,
    loading: Boolean,
    error: String?,
    favorites: List<TrackItem>,
    pinnedIds: Set<String>,
    currentTrackId: String,
    onBack: () -> Unit,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onAddToPlaylist: (TrackItem) -> Unit,
    onToggleOffline: (TrackItem) -> Unit,
    batchDownloading: Boolean,
    batchDone: Int,
    batchTotal: Int,
    batchCurrentTitle: String,
    onDownloadAllOffline: () -> Unit,
    onCancelBatchDownload: () -> Unit,
    onToggleFav: (TrackItem) -> Unit,
) {
    val allPinned = remember(tracks, pinnedIds) {
        tracks.isNotEmpty() && tracks.all { it.videoId in pinnedIds }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Kembali", tint = Ink)
            }
            Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (tracks.isNotEmpty()) {
                IconButton(
                    onClick = onDownloadAllOffline,
                    enabled = !batchDownloading && !allPinned,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (allPinned) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = if (allPinned) "Semua lagu tersimpan offline" else "Simpan semua offline",
                        tint = if (allPinned) AccentInk else Ink,
                    )
                }
                Button(
                    onClick = { onPlay(tracks, 0) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Putar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        if (batchDownloading && batchTotal > 0) {
            val pct = (batchDone.toFloat() / batchTotal.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceBase)
                    .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Menyimpan offline ($batchDone/$batchTotal)",
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (batchCurrentTitle.isNotBlank()) {
                            Text(
                                batchCurrentTitle,
                                color = InkMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    TextButton(onClick = onCancelBatchDownload) {
                        Text("Batal", color = AccentInk, fontSize = 12.sp)
                    }
                }
                LinearProgressIndicator(
                    progress = { pct },
                    color = Accent,
                    trackColor = SurfaceHigh,
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                )
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            error != null -> Text(error, color = AccentInk, modifier = Modifier.padding(20.dp))
            tracks.isEmpty() -> Text("Playlist kosong.", color = InkMuted, modifier = Modifier.padding(20.dp))
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(tracks) { idx, t ->
                    TrackRow(
                        track = t,
                        isActive = t.videoId == currentTrackId,
                        isFav = favorites.any { it.videoId == t.videoId },
                        isPinned = t.videoId in pinnedIds,
                        onClick = { onPlay(tracks, idx) },
                        onPlayNext = { onPlayNext(t) },
                        onAddToQueue = { onAddToQueue(t) },
                        onAddToPlaylist = { onAddToPlaylist(t) },
                        onToggleOffline = { onToggleOffline(t) },
                        onToggleFav = { onToggleFav(t) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    favorites: List<TrackItem>,
    pinnedIds: Set<String>,
    currentTrackId: String,
    onOpenPlaylist: (PlaylistCard) -> Unit,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onAddToPlaylist: (TrackItem) -> Unit,
    onToggleOffline: (TrackItem) -> Unit,
    onToggleFav: (TrackItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableIntStateOf(0) }
    var songResults by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var songContinuation by remember { mutableStateOf<String?>(null) }
    var playlistResults by remember { mutableStateOf<List<PlaylistCard>>(emptyList()) }
    var statusText by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<SearchSuggestion>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(true) }
    val searchListState = rememberLazyListState()

    // Debounced live search autocomplete (220ms) including account history when signed in.
    LaunchedEffect(query, showSuggestions) {
        if (!showSuggestions) return@LaunchedEffect
        val trimmed = query.trim()
        if (trimmed.isNotEmpty() && runCatching { YtmCoreNative.extractVideoId(trimmed) }.getOrDefault("").isNotBlank()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        val res = withContext(Dispatchers.IO) { InnertubeClient.fetchSuggestions(trimmed) }
        res.onSuccess { suggestions = it }
    }

    fun submitSearch(overrideQuery: String? = null) {
        val trimmed = (overrideQuery ?: query).trim()
        if (trimmed.isEmpty() || isLoading) return
        if (overrideQuery != null) query = overrideQuery
        showSuggestions = false
        keyboard?.hide()
        val directId = runCatching { YtmCoreNative.extractVideoId(trimmed) }.getOrDefault("")
        if (directId.isNotBlank()) {
            onPlay(listOf(TrackItem(directId, directId, "YouTube Music")), 0)
            statusText = "Membuka ID $directId"
            isError = false
            return
        }
        isLoading = true
        isError = false
        statusText = "Mencari..."
        scope.launch {
            if (searchMode == 0) {
                val res = withContext(Dispatchers.IO) { InnertubeClient.searchSongsPage(trimmed) }
                isLoading = false
                res.onSuccess { page ->
                    songResults = page.songs
                    songContinuation = page.continuation
                    statusText = if (page.songs.isEmpty()) "Tidak ada hasil lagu." else "${page.songs.size} lagu"
                }.onFailure {
                    isError = true
                    statusText = it.message ?: "Gagal mencari lagu."
                }
            } else {
                val res = withContext(Dispatchers.IO) { InnertubeClient.searchPlaylists(trimmed) }
                isLoading = false
                res.onSuccess {
                    playlistResults = it
                    statusText = if (it.isEmpty()) "Tidak ada hasil playlist." else "${it.size} playlist"
                }.onFailure {
                    isError = true
                    statusText = it.message ?: "Gagal mencari playlist."
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Cari", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceBase)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = InkMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "Lagu, artis, atau link YouTube",
                            color = InkMuted,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            showSuggestions = true
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                        cursorBrush = SolidColor(Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = ""; showSuggestions = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Hapus pencarian",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = searchMode == 0,
                    onClick = { searchMode = 0; if (query.isNotBlank()) submitSearch() },
                    label = { Text("Lagu", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Accent,
                        selectedLabelColor = Bg,
                        containerColor = SurfaceBase,
                        labelColor = Ink,
                    ),
                )
                FilterChip(
                    selected = searchMode == 1,
                    onClick = { searchMode = 1; if (query.isNotBlank()) submitSearch() },
                    label = { Text("Playlist", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Accent,
                        selectedLabelColor = Bg,
                        containerColor = SurfaceBase,
                        labelColor = Ink,
                    ),
                )
                Spacer(Modifier.weight(1f))
                if (statusText.isNotBlank()) {
                    Text(
                        statusText,
                        color = if (isError) AccentInk else InkMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (showSuggestions && suggestions.isNotEmpty()) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(suggestions) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { submitSearch(item.query) }
                            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (item.isHistory) Icons.Rounded.History else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (item.isHistory) AccentInk else InkMuted,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = item.query,
                            color = Ink,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { query = item.query; showSuggestions = true },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NorthWest,
                                contentDescription = "Isi kata kunci",
                                tint = InkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        } else if (isLoading) {
            Box(Modifier.fillMaxWidth().padding(top = 36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent, modifier = Modifier.size(28.dp))
            }
        } else if (searchMode == 0) {
            LaunchedEffect(searchListState, songContinuation, isLoadingMore) {
                snapshotFlow {
                    val info = searchListState.layoutInfo
                    val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                    last to info.totalItemsCount
                }.collect { (last, total) ->
                    val tok = songContinuation
                    if (tok != null && !isLoadingMore && total > 3 && last >= total - 3) {
                        isLoadingMore = true
                        val more = withContext(Dispatchers.IO) { InnertubeClient.searchSongsMore(tok).getOrNull() }
                        isLoadingMore = false
                        if (more != null) {
                            val seen = songResults.map { it.videoId }.toHashSet()
                            val fresh = more.songs.filter { seen.add(it.videoId) }
                            songResults = songResults + fresh
                            songContinuation = more.continuation
                            statusText = "${songResults.size} lagu"
                        }
                    }
                }
            }
            LazyColumn(state = searchListState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(songResults) { idx, t ->
                    TrackRow(
                        track = t,
                        isActive = t.videoId == currentTrackId,
                        isFav = favorites.any { it.videoId == t.videoId },
                        isPinned = t.videoId in pinnedIds,
                        onClick = { onPlay(songResults, idx) },
                        onPlayNext = { onPlayNext(t) },
                        onAddToQueue = { onAddToQueue(t) },
                        onAddToPlaylist = { onAddToPlaylist(t) },
                        onToggleOffline = { onToggleOffline(t) },
                        onToggleFav = { onToggleFav(t) },
                    )
                }
                if (isLoadingMore) {
                    item(key = "search-more") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(playlistResults) { pl ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenPlaylist(pl) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AlbumArtwork(url = pl.thumbnailUrl, contentDescription = pl.title, cornerRadius = 8.dp, maxPx = 192, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (pl.subtitle.isNotBlank()) Text(pl.subtitle, color = InkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun QueueScreen(
    queue: List<TrackItem>,
    currentIndex: Int,
    favorites: List<TrackItem>,
    pinnedTracks: List<TrackItem>,
    playlists: List<LocalPlaylist>,
    authState: AuthState,
    ytmPlaylists: List<PlaylistCard>,
    ytmPlaylistsLoading: Boolean,
    ytmPlaylistsError: String?,
    onRefreshYtmPlaylists: () -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenOnlinePlaylist: (PlaylistCard) -> Unit,
    onRequestSignIn: () -> Unit,
    cacheBytes: Long,
    offlineBytes: Long,
    onClearCache: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onPlayFavorites: (Int) -> Unit,
    onPlayOffline: (Int) -> Unit,
    onPlayNext: (TrackItem) -> Unit,
    onAddToQueue: (TrackItem) -> Unit,
    onAddToPlaylist: (TrackItem) -> Unit,
    onToggleOffline: (TrackItem) -> Unit,
    onOpenLocalPlaylist: (LocalPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (LocalPlaylist) -> Unit,
    onToggleFav: (TrackItem) -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0=Antrian, 1=Favorit, 2=Playlist, 3=Offline
    var showCreateDialog by remember { mutableStateOf(false) }
    val cacheMb = "%.1f MB".format(cacheBytes / (1024.0 * 1024.0))
    val offlineMb = "%.1f MB".format(offlineBytes / (1024.0 * 1024.0))

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Antrian", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                if (mode == 3) {
                    Text("Offline $offlineMb", color = InkMuted, fontSize = 11.sp, modifier = Modifier.padding(end = 12.dp))
                } else {
                    TextButton(onClick = onClearCache, modifier = Modifier.height(48.dp)) {
                        Text("Cache $cacheMb", color = InkMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Putar (${queue.size})") })
                }
                item {
                    FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Favorit (${favorites.size})") })
                }
                item {
                    FilterChip(
                        selected = mode == 2,
                        onClick = { mode = 2 },
                        label = { Text("Playlist (${playlists.size + if (authState == AuthState.SIGNED_IN) ytmPlaylists.size + 1 else 0})") },
                    )
                }
                item {
                    FilterChip(selected = mode == 3, onClick = { mode = 3 }, label = { Text("Offline (${pinnedTracks.size})") })
                }
            }
        }

        when (mode) {
            2 -> {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    if (authState == AuthState.SIGNED_IN) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("YouTube Music", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                IconButton(onClick = onRefreshYtmPlaylists) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan playlist", tint = InkMuted, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenLikedSongs() }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = AccentInk, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Lagu Disukai", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Sinkron dari akun YouTube Music", color = InkMuted, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        if (ytmPlaylistsLoading && ytmPlaylists.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Accent, modifier = Modifier.size(24.dp))
                                }
                            }
                        } else if (ytmPlaylistsError != null && ytmPlaylists.isEmpty()) {
                            item {
                                Text(ytmPlaylistsError, color = InkMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                            }
                        } else {
                            items(ytmPlaylists, key = { it.browseId }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenOnlinePlaylist(pl) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AlbumArtwork(
                                        url = pl.thumbnailUrl,
                                        contentDescription = pl.title,
                                        cornerRadius = 10.dp,
                                        maxPx = 144,
                                        modifier = Modifier.size(48.dp),
                                        placeholderColor = SurfaceHigh,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pl.subtitle.ifBlank { "Playlist YouTube Music" }, color = InkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    } else {
                        item {
                            Surface(
                                color = SurfaceBase,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Sinkron playlist akun", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Masuk YouTube Music untuk melihat Lagu Disukai", color = InkMuted, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = onRequestSignIn) {
                                        Text("Masuk", color = AccentInk)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Playlist Lokal",
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Buat playlist lokal baru")
                        }
                    }

                    if (playlists.isEmpty()) {
                        item {
                            Text(
                                "Belum ada playlist lokal. Buat di atas atau ketuk ikon titik tiga pada lagu.",
                                color = InkMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenLocalPlaylist(pl) }.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = AccentInk, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${pl.tracks.size} lagu", color = InkMuted, fontSize = 12.sp)
                                }
                                IconButton(onClick = { onDeletePlaylist(pl) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus playlist", tint = InkMuted)
                                }
                            }
                            HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
            else -> {
                val isFavTab = mode == 1
                val isOfflineTab = mode == 3
                val list = when {
                    isFavTab -> favorites
                    isOfflineTab -> pinnedTracks
                    else -> queue
                }
                if (list.isEmpty()) {
                    Text(
                        when {
                            isFavTab -> "Belum ada lagu favorit."
                            isOfflineTab -> "Belum ada lagu tersimpan offline. Ketuk titik tiga pada lagu lalu pilih Simpan Offline."
                            else -> "Antrian masih kosong. Putar lagu dari Beranda atau Cari."
                        },
                        color = InkMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(list) { idx, t ->
                            TrackRow(
                                track = t,
                                isActive = !isFavTab && !isOfflineTab && idx == currentIndex,
                                isFav = favorites.any { it.videoId == t.videoId },
                                isPinned = pinnedTracks.any { it.videoId == t.videoId },
                                onClick = {
                                    when {
                                        isFavTab -> onPlayFavorites(idx)
                                        isOfflineTab -> onPlayOffline(idx)
                                        else -> onPlayIndex(idx)
                                    }
                                },
                                onPlayNext = { onPlayNext(t) },
                                onAddToQueue = { onAddToQueue(t) },
                                onAddToPlaylist = { onAddToPlaylist(t) },
                                onToggleOffline = { onToggleOffline(t) },
                                onToggleFav = { onToggleFav(t) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = SurfaceBase,
            title = { Text("Playlist Baru", color = Ink) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Nama playlist") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) onCreatePlaylist(name)
                        showCreateDialog = false
                    },
                ) { Text("Buat", color = AccentInk) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal", color = InkMuted) }
            },
        )
    }
}

@Composable
private fun AddToPlaylistDialog(
    track: TrackItem,
    playlists: List<LocalPlaylist>,
    onDismiss: () -> Unit,
    onPick: (LocalPlaylist) -> Unit,
    onCreate: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = { Text("Tambah ke Playlist", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, color = InkMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (playlists.isNotEmpty()) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceHigh).clickable { onPick(pl) }.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(pl.name, color = Ink, fontWeight = FontWeight.Medium)
                            Text("${pl.tracks.size}", color = InkMuted, fontSize = 12.sp)
                        }
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Atau buat playlist baru") },
                )
            }
        },
        confirmButton = {
            TextButton(enabled = newName.isNotBlank(), onClick = { onCreate(newName) }) {
                Text("Buat & Simpan", color = AccentInk)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = InkMuted) }
        },
    )
}

@Composable
private fun LyricsScreen(
    state: NowPlayingState,
    lyrics: LyricsData?,
    activeIndex: Int,
    positionMs: Long,
    rawPositionMs: Long,
    durationMs: Long,
    lyricOffsetMs: Long,
    onShiftOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    tintBg: Color,
    onSeekTo: (Long) -> Unit,
) {
    var karaokeMode by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    // Compute normalized progress across the active line for smooth karaoke sweep.
    val lineProgress = remember(lyrics, activeIndex, positionMs) {
        val lines = lyrics?.lines ?: return@remember 0f
        if (activeIndex !in lines.indices) return@remember 0f
        val start = lines[activeIndex].timeMs ?: return@remember 0f
        val end = lines.getOrNull(activeIndex + 1)?.timeMs ?: (start + 4500L)
        val span = (end - start).coerceAtLeast(500L)
        ((positionMs - start).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    val bgModifier = if (karaokeMode) {
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tintBg, Bg, Bg)))
    } else {
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tintBg.copy(alpha = 0.45f), Bg, Bg)))
    }

    Column(modifier = bgModifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (karaokeMode) "Karaoke" else "Lirik", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${state.title} • ${state.artist}",
                    color = InkMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilterChip(
                selected = karaokeMode,
                onClick = {
                    val next = !karaokeMode
                    karaokeMode = next
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text(if (karaokeMode) "Aktif" else "Karaoke", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent,
                    selectedLabelColor = Bg,
                    selectedLeadingIconColor = Bg,
                    containerColor = SurfaceBase,
                    labelColor = Ink,
                    iconColor = InkMuted,
                ),
            )
        }

        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            if (lyrics == null || lyrics.lines.isEmpty()) {
                Text(
                    if (state.trackId.isBlank()) "Putar lagu dari Beranda atau Cari untuk lihat lirik."
                    else "Lirik belum tersedia di LRCLIB untuk lagu ini.",
                    color = InkMuted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (karaokeMode) 18.dp else 14.dp),
                ) {
                    itemsIndexed(lyrics.lines) { idx, line ->
                        val isCurrent = idx == activeIndex
                        val dist = kotlin.math.abs(idx - activeIndex)
                        val textColor = when {
                            isCurrent -> Ink
                            lyrics.synced && dist == 1 -> InkMuted
                            lyrics.synced -> InkMuted.copy(alpha = 0.5f)
                            else -> Ink
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = line.timeMs != null) { line.timeMs?.let(onSeekTo) }
                                .padding(vertical = 3.dp, horizontal = 2.dp),
                        ) {
                            Text(
                                text = line.text,
                                color = textColor,
                                fontSize = if (isCurrent && karaokeMode) 26.sp else if (isCurrent) 23.sp else 17.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = if (isCurrent && karaokeMode) 33.sp else if (isCurrent) 29.sp else 23.sp,
                            )
                            if (isCurrent && karaokeMode && lyrics.synced) {
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { lineProgress },
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = Accent,
                                    trackColor = SurfaceHigh,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (karaokeMode) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceBase)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sinkron Lirik", color = InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onShiftOffset(-500L) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("-0.5s", color = InkMuted, fontSize = 12.sp)
                        }
                        TextButton(onClick = onResetOffset, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                            Text("%.1fs".format(lyricOffsetMs / 1000f), color = AccentInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { onShiftOffset(500L) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("+0.5s", color = InkMuted, fontSize = 12.sp)
                        }
                    }
                }
                Slider(
                    value = if (durationMs > 0L) (rawPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { frac -> onSeekTo((frac * durationMs).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Ink,
                        activeTrackColor = Accent,
                        inactiveTrackColor = SurfaceHigh,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatTime(rawPositionMs), color = InkMuted, fontSize = 11.sp)
                    SpringIconButton(onClick = onPrev, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = Ink, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Accent)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                            tint = Bg,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    SpringIconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = Ink, modifier = Modifier.size(28.dp))
                    }
                    Text(formatTime(durationMs), color = InkMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: TrackItem,
    isActive: Boolean = false,
    isFav: Boolean = false,
    isPinned: Boolean = false,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleOffline: (() -> Unit)? = null,
    onToggleFav: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) SurfaceHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            url = track.thumbnailUrl,
            contentDescription = track.title,
            cornerRadius = 8.dp,
            maxPx = 192,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isActive) AccentInk else Ink,
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.subtitle.ifBlank { track.artist },
                color = InkMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onToggleFav) {
            Icon(
                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFav) "Hapus dari favorit" else "Simpan ke favorit",
                tint = if (isFav) AccentInk else InkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi lagu", tint = InkMuted, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceBase,
            ) {
                DropdownMenuItem(
                    text = { Text("Putar berikutnya", color = Ink) },
                    onClick = { menuExpanded = false; onPlayNext() },
                )
                DropdownMenuItem(
                    text = { Text("Tambah ke antrian", color = Ink) },
                    onClick = { menuExpanded = false; onAddToQueue() },
                )
                DropdownMenuItem(
                    text = { Text("Tambah ke playlist...", color = Ink) },
                    onClick = { menuExpanded = false; onAddToPlaylist() },
                )
                if (onToggleOffline != null) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Hapus Offline" else "Simpan Offline", color = if (isPinned) AccentInk else Ink) },
                        onClick = { menuExpanded = false; onToggleOffline() },
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    state: NowPlayingState,
    progress: Float,
    onOpenNowPlaying: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceHigh)
            .clickable(onClick = onOpenNowPlaying),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = Accent,
            trackColor = Color.Transparent,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtwork(url = state.artworkUrl, contentDescription = state.title, cornerRadius = 8.dp, maxPx = 160, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(state.title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (state.isBuffering) state.streamInfo.ifBlank { "Menyiapkan audio..." } else state.artist,
                    color = InkMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SpringIconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                    tint = Ink,
                    modifier = Modifier.size(28.dp),
                )
            }
            SpringIconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Lagu berikutnya", tint = Ink, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingSheet(
    state: NowPlayingState,
    positionMs: Long,
    durationMs: Long,
    activeLyric: String,
    isFav: Boolean,
    profile: DataProfile,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepLabel: String,
    sleepActive: Boolean,
    tintBg: Color,
    eqActive: Boolean,
    eqLabel: String,
    onSelectProfile: (DataProfile) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onDismiss: () -> Unit,
    onToggleFav: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenDriving: () -> Unit,
) {
    val bgBrush = Brush.verticalGradient(listOf(tintBg, Bg, Bg))
    var draggingValue by remember { mutableStateOf<Float?>(null) }
    val sliderPos = draggingValue ?: if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup layar putar", tint = Ink, modifier = Modifier.size(30.dp))
            }
            Text(state.streamInfo.ifBlank { "Sedang diputar" }, color = InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            IconButton(onClick = onOpenDriving) {
                Icon(Icons.Rounded.DirectionsCar, contentDescription = "Mode Perjalanan", tint = Ink)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            AlbumArtwork(
                url = state.artworkUrl,
                contentDescription = state.title,
                cornerRadius = 18.dp,
                maxPx = 512,
                modifier = Modifier.fillMaxWidth(0.84f).aspectRatio(1f),
                placeholderColor = SurfaceHigh,
            )
            if (activeLyric.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    activeLyric,
                    color = AccentInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onOpenLyrics),
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.title, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.artist, color = InkMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onAddToPlaylist) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Tambah ke playlist", tint = InkMuted)
                }
                IconButton(onClick = onToggleFav) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFav) "Hapus dari favorit" else "Simpan ke favorit",
                        tint = if (isFav) AccentInk else InkMuted,
                    )
                }
            }

            Slider(
                value = sliderPos,
                onValueChange = { draggingValue = it },
                onValueChangeFinished = {
                    draggingValue?.let { frac -> onSeek((frac * durationMs).toLong()) }
                    draggingValue = null
                },
                colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Accent, inactiveTrackColor = SurfaceHigh),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(if (draggingValue != null) (sliderPos * durationMs).toLong() else positionMs), color = InkMuted, fontSize = 12.sp)
                Text(formatTime(durationMs), color = InkMuted, fontSize = 12.sp)
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SpringIconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = if (shuffleEnabled) "Matikan acak" else "Aktifkan acak",
                        tint = if (shuffleEnabled) AccentInk else InkMuted,
                        modifier = Modifier.size(24.dp),
                    )
                }
                SpringIconButton(onClick = onPrev, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = Ink, modifier = Modifier.size(38.dp))
                }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.90f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "playScale",
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(Accent)
                        .clickable(interactionSource = interaction, indication = null, onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(color = Bg, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                            tint = Bg,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                SpringIconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = Ink, modifier = Modifier.size(38.dp))
                }
                SpringIconButton(onClick = onCycleRepeat, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = when (repeatMode) {
                            RepeatMode.OFF -> "Ulang mati"
                            RepeatMode.ALL -> "Ulang semua"
                            RepeatMode.ONE -> "Ulang satu lagu"
                        },
                        tint = if (repeatMode != RepeatMode.OFF) AccentInk else InkMuted,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                DataProfile.entries.forEach { p ->
                    FilterChip(
                        selected = p == profile,
                        onClick = { onSelectProfile(p) },
                        label = { Text("${p.label} ${p.maxKbps}", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = Ink),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenSleepTimer,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = if (sleepActive) AccentInk else InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(sleepLabel, color = if (sleepActive) AccentInk else InkMuted, fontSize = 12.sp, maxLines = 1)
                }
                TextButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (eqActive) AccentInk else InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(eqLabel, color = if (eqActive) AccentInk else InkMuted, fontSize = 12.sp, maxLines = 1)
                }
                TextButton(
                    onClick = onOpenLyrics,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Lirik penuh", color = AccentInk, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(
    sleepTimerEndMs: Long,
    sleepRemainingMs: Long,
    sleepAfterCurrentTrack: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectAfterTrack: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isOff = sleepTimerEndMs <= 0L && !sleepAfterCurrentTrack
    val options = listOf(15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = { Text("Timer Tidur", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (sleepTimerEndMs > 0L && sleepRemainingMs > 0L) {
                    Text(
                        "Berhenti otomatis dalam ${formatTime(sleepRemainingMs)}",
                        color = AccentInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                } else if (sleepAfterCurrentTrack) {
                    Text(
                        "Berhenti setelah lagu ini selesai",
                        color = AccentInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Mati", color = if (isOff) AccentInk else Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (isOff) Icon(Icons.Rounded.Check, contentDescription = null, tint = AccentInk, modifier = Modifier.size(18.dp))
                }
                options.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectMinutes(mins) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("$mins menit", color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSelectAfterTrack)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Akhir lagu", color = if (sleepAfterCurrentTrack) AccentInk else Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (sleepAfterCurrentTrack) Icon(Icons.Rounded.Check, contentDescription = null, tint = AccentInk, modifier = Modifier.size(18.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = InkMuted)
            }
        },
    )
}

@Composable
private fun SpringIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp),
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btnScale",
    )
    Box(
        modifier = modifier.scale(scale).clip(CircleShape).clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun DrivingScreen(
    deviceName: String,
    state: NowPlayingState,
    activeLyric: String,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onExitDriving: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF281016), Bg, Bg)))
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(48.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Mode Perjalanan", color = AccentInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(deviceName, color = InkMuted, fontSize = 13.sp)
            }
            IconButton(onClick = onOpenBluetoothSettings, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = "Atur Bluetooth", tint = Ink)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AlbumArtwork(url = state.artworkUrl, contentDescription = state.title, cornerRadius = 18.dp, maxPx = 384, modifier = Modifier.size(164.dp), placeholderColor = SurfaceHigh)
            Spacer(Modifier.height(18.dp))
            Text(state.title, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(state.artist, color = InkMuted, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (activeLyric.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(activeLyric, color = AccentInk, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f).height(82.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = Ink, modifier = Modifier.size(38.dp))
                }
                Button(
                    onClick = onTogglePlay,
                    modifier = Modifier.weight(1.3f).height(82.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                        modifier = Modifier.size(44.dp),
                    )
                }
                OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f).height(82.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = Ink, modifier = Modifier.size(38.dp))
                }
            }
            OutlinedButton(onClick = onExitDriving, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Keluar Mode Perjalanan", fontSize = 15.sp, color = Ink)
            }
        }
    }
}

@Composable
private fun BluetoothSettingsDialog(
    activity: ComponentActivity,
    autoDriveEnabled: Boolean,
    rules: List<BluetoothDeviceRule>,
    onToggleAutoDrive: (Boolean) -> Unit,
    onUpsertDevice: (address: String, name: String, autoPlay: Boolean, autoPause: Boolean) -> Unit,
    onRemoveDeviceByAddress: (String) -> Unit,
    onRemoveRuleAt: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var hasBtPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasBtPerm = granted }

    val pairedDevices = remember(hasBtPerm) {
        if (!hasBtPerm) return@remember emptyList<Pair<String, String>>()
        runCatching {
            val mgr = activity.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = mgr?.adapter ?: return@runCatching emptyList()
            if (!adapter.isEnabled) return@runCatching emptyList()
            adapter.bondedDevices
                .orEmpty()
                .map { dev -> (dev.address.orEmpty()) to (dev.name.orEmpty().ifBlank { "Perangkat Bluetooth" }) }
                .filter { it.first.isNotBlank() }
                .sortedBy { it.second.lowercase() }
        }.getOrDefault(emptyList())
    }

    val keywordRules = rules.mapIndexedNotNull { idx, r ->
        if (r.address.isNullOrBlank() && !r.nameContains.isNullOrBlank()) idx to r else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = { Text("Whitelist Bluetooth", color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Deteksi otomatis", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Masuk Mode Perjalanan saat BT tersambung", color = InkMuted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = autoDriveEnabled,
                        onCheckedChange = onToggleAutoDrive,
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Bg),
                    )
                }
                HorizontalDivider(color = DividerColor)

                Text("Perangkat terpasang", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (!hasBtPerm) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                permLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Izinkan akses Bluetooth", color = AccentInk, fontSize = 13.sp)
                    }
                } else if (pairedDevices.isEmpty()) {
                    Text(
                        "Tidak ada perangkat Bluetooth terpasang atau Bluetooth sedang mati.",
                        color = InkMuted,
                        fontSize = 12.sp,
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                        items(pairedDevices, key = { it.first }) { (address, name) ->
                            val existing = rules.firstOrNull {
                                !it.address.isNullOrBlank() && it.address.equals(address, ignoreCase = true)
                            }
                            val enabled = existing != null
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(address.takeLast(8), color = InkMuted, fontSize = 11.sp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked ->
                                            if (checked) onUpsertDevice(address, name, true, true)
                                            else onRemoveDeviceByAddress(address)
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Bg),
                                    )
                                }
                                if (existing != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = existing.autoPlayOnConnect,
                                            onClick = {
                                                onUpsertDevice(address, name, !existing.autoPlayOnConnect, existing.autoPauseOnDisconnect)
                                            },
                                            label = { Text("Auto Play", fontSize = 11.sp) },
                                        )
                                        FilterChip(
                                            selected = existing.autoPauseOnDisconnect,
                                            onClick = {
                                                onUpsertDevice(address, name, existing.autoPlayOnConnect, !existing.autoPauseOnDisconnect)
                                            },
                                            label = { Text("Auto Pause", fontSize = 11.sp) },
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = DividerColor)
                        }
                    }
                }

                if (keywordRules.isNotEmpty()) {
                    Text("Kata kunci bawaan", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(keywordRules, key = { it.first }) { (idx, r) ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveRuleAt(idx) },
                                label = { Text("${r.nameContains} ×", fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai", color = AccentInk)
            }
        },
    )
}


private fun formatFreqHz(hz: Int): String =
    if (hz >= 1000) {
        val khz = hz / 1000.0
        if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
    } else {
        "$hz Hz"
    }

private fun formatDb(mb: Int): String {
    val db = mb / 100.0
    val sign = if (db > 0.05) "+" else ""
    return "$sign${String.format(Locale.US, "%.1f", db)} dB"
}

@Composable
private fun EqualizerDialog(
    enabled: Boolean,
    activePreset: String,
    bandsMb: List<Int>,
    customProfiles: List<EqProfile>,
    capabilities: EqCapabilities,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectProfile: (EqProfile) -> Unit,
    onChangeBand: (Int, Int) -> Unit,
    onSaveCustom: (String) -> Boolean,
    onDeleteCustom: (String) -> Unit,
    onResetFlat: () -> Unit,
    onDismiss: () -> Unit,
) {
    val bands = capabilities.bands
    val levels = remember(bandsMb, bands) { scaleEqBands(bandsMb, bands) }
    var showSaveInput by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    val allProfiles = remember(customProfiles) { builtInEqProfiles + customProfiles }

    if (showSaveInput) {
        AlertDialog(
            onDismissRequest = { showSaveInput = false },
            containerColor = SurfaceBase,
            title = { Text("Simpan Preset Custom", color = Ink) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    singleLine = true,
                    placeholder = { Text("Mis. Mobil, Headset, Malam", color = InkMuted) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (onSaveCustom(presetNameInput)) {
                            presetNameInput = ""
                            showSaveInput = false
                        }
                    },
                ) {
                    Text("Simpan", color = AccentInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveInput = false }) {
                    Text("Batal", color = InkMuted)
                }
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Equalizer", color = Ink, fontWeight = FontWeight.Bold)
                    Text(
                        if (enabled) "Preset: $activePreset" else "Mati",
                        color = if (enabled) AccentInk else InkMuted,
                        fontSize = 12.sp,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Bg),
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (capabilities.checked && !capabilities.supported) {
                    Text(
                        "Equalizer hardware tidak tersedia di perangkat ini.",
                        color = AccentInk,
                        fontSize = 12.sp,
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(allProfiles, key = { "${it.builtIn}_${it.name}" }) { prof ->
                        val selected = activePreset.equals(prof.name, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProfile(prof) },
                            label = {
                                Text(prof.name, fontSize = 12.sp, maxLines = 1)
                            },
                            trailingIcon = if (!prof.builtIn) {
                                {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Hapus preset ${prof.name}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteCustom(prof.name) },
                                    )
                                }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent,
                                selectedLabelColor = Ink,
                                selectedTrailingIconColor = Ink,
                            ),
                        )
                    }
                }

                HorizontalDivider(color = DividerColor)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    bands.forEachIndexed { idx, band ->
                        val valueMb = levels.getOrElse(idx) { 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatFreqHz(band.centerFreqHz),
                                color = InkMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.width(56.dp),
                            )
                            Slider(
                                value = valueMb.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = (raw / 50f).toInt() * 50
                                    onChangeBand(idx, snapped)
                                },
                                valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (enabled) Accent else InkMuted,
                                    activeTrackColor = if (enabled) Accent else InkMuted,
                                    inactiveTrackColor = SurfaceHigh,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatDb(valueMb),
                                color = if (enabled && valueMb != 0) AccentInk else InkMuted,
                                fontSize = 11.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(52.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onResetFlat, modifier = Modifier.height(48.dp)) {
                        Text("Reset Flat", color = InkMuted, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            presetNameInput = if (!activePreset.equals("Custom", ignoreCase = true) &&
                                customProfiles.any { it.name.equals(activePreset, ignoreCase = true) }
                            ) activePreset else ""
                            showSaveInput = true
                        },
                        modifier = Modifier.height(44.dp),
                    ) {
                        Text("Simpan Preset", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = Ink)
            }
        },
    )
}


@Composable
private fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    currentVersion: String,
    onOpenBrowser: () -> Unit,
    onInstallFile: (java.io.File) -> Unit,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(-1L) }
    var readyFile by remember { mutableStateOf<java.io.File?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    fun startDownload() {
        val url = info.apkUrl
        if (url.isNullOrBlank()) {
            onOpenBrowser()
            return
        }
        downloadJob?.cancel()
        downloadError = null
        readyFile = null
        downloadedBytes = 0L
        totalBytes = -1L
        isDownloading = true
        downloadJob = scope.launch {
            val res = withContext(Dispatchers.IO) {
                AppUpdater.downloadApk(context, url) { done, total ->
                    scope.launch(Dispatchers.Main) {
                        downloadedBytes = done
                        totalBytes = total
                    }
                }
            }
            isDownloading = false
            res.onSuccess { file ->
                readyFile = file
                onInstallFile(file)
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    downloadError = err.message ?: "Unduhan gagal"
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    // One-shot choreographed vinyl ring + equalizer entrance (no endless loop, respects reduced motion).
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val sheetShift = remember { Animatable(if (reduceMotion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            launch {
                sheetShift.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            launch {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val cleanNotes = remember(info.notes) {
        info.notes
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith(">") }
            .map { line ->
                line
                    .replace(Regex("^#+\\s*"), "")
                    .replace(Regex("^[-*]\\s+"), "• ")
                    .replace("**", "")
                    .replace("`", "")
            }
            .joinToString("\n")
            .take(700)
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Bg.copy(alpha = 0.72f * (1f - sheetShift.value * 0.5f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = sheetShift.value * 420f
                    }
                    .clip(sheetShape)
                    .background(SurfaceBase)
                    .border(width = 1.dp, color = Color(0xFF352E3C), shape = sheetShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF4B4354)),
                )

                Spacer(Modifier.height(20.dp))

                // Asymmetric editorial hero: vinyl progress disc + large version numeral
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Canvas(modifier = Modifier.size(76.dp)) {
                        val p = progress.value
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension / 2f - 4.dp.toPx()

                        // Vinyl body and subtle concentric grooves
                        drawCircle(color = Bg, radius = outerR, center = Offset(cx, cy))
                        drawCircle(
                            color = Color(0xFF2E2836),
                            radius = outerR * 0.80f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                        drawCircle(
                            color = Color(0xFF2E2836),
                            radius = outerR * 0.62f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx()),
                        )

                        // One-shot crimson sweep ring showing release arrival
                        drawArc(
                            color = Accent,
                            startAngle = -90f,
                            sweepAngle = 360f * p,
                            useCenter = false,
                            topLeft = Offset(cx - outerR, cy - outerR),
                            size = Size(outerR * 2f, outerR * 2f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // 5 equalizer bars settling into a balanced chord inside the disc label
                        val targets = listOf(0.42f, 0.85f, 0.62f, 0.96f, 0.50f)
                        val barW = 3.4.dp.toPx()
                        val gap = 3.dp.toPx()
                        val totalW = targets.size * barW + (targets.size - 1) * gap
                        val startX = cx - totalW / 2f
                        val maxH = outerR * 0.92f
                        targets.forEachIndexed { i, target ->
                            val delayFactor = i * 0.08f
                            val local = ((p - delayFactor) / (1f - delayFactor)).coerceIn(0f, 1f)
                            val h = (maxH * (0.20f + 0.80f * target * local)).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                color = if (i == 1 || i == 3) AccentInk else Ink,
                                topLeft = Offset(startX + i * (barW + gap), cy - h / 2f),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rilis baru tersedia",
                            color = AccentInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "v${info.version}",
                            color = Ink,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 36.sp,
                        )
                        Text(
                            text = "Terpasang v$currentVersion",
                            color = InkMuted,
                            fontSize = 12.sp,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Silahkan update untuk mendapatkan pengalaman yang lebih baik.",
                    color = Ink,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )

                if (cleanNotes.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = DividerColor)
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        cleanNotes.lineSequence().forEach { line ->
                            val isHeader = line.startsWith("Highlights", ignoreCase = true) ||
                                line.startsWith("Footprint", ignoreCase = true)
                            Text(
                                text = line,
                                color = if (isHeader) Ink else InkMuted,
                                fontSize = if (isHeader) 12.sp else 13.sp,
                                fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                when {
                    isDownloading -> {
                        val fraction = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
                        val statusText = if (totalBytes > 0L) {
                            "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)} (${((fraction ?: 0f) * 100).toInt()}%)"
                        } else {
                            "Mengunduh ${formatBytes(downloadedBytes)}..."
                        }
                        Text(statusText, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = Accent,
                                trackColor = SurfaceHigh,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = Accent,
                                trackColor = SurfaceHigh,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = {
                                downloadJob?.cancel()
                                isDownloading = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Batal", color = InkMuted, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                    readyFile != null -> {
                        Text(
                            "Unduhan selesai. Ketuk Install jika jendela installer belum terbuka.",
                            color = AccentInk,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Tutup", color = InkMuted, fontSize = 14.sp, maxLines = 1)
                            }
                            Button(
                                onClick = { readyFile?.let(onInstallFile) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                                modifier = Modifier.weight(1.4f).height(48.dp),
                            ) {
                                Text("Install", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    downloadError != null -> {
                        Text(
                            "Gagal mengunduh: $downloadError",
                            color = AccentInk,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenBrowser,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Browser", color = InkMuted, fontSize = 14.sp, maxLines = 1)
                            }
                            Button(
                                onClick = ::startDownload,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                                modifier = Modifier.weight(1.4f).height(48.dp),
                            ) {
                                Text("Coba lagi", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onIgnore,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Abaikan", color = InkMuted, fontSize = 14.sp, maxLines = 1)
                            }
                            Button(
                                onClick = ::startDownload,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                                modifier = Modifier.weight(1.4f).height(48.dp),
                            ) {
                                Text("Update", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
