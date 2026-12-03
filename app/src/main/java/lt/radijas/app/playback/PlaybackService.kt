package lt.radijas.app.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import lt.radijas.app.R
import lt.radijas.app.RadioApp
import lt.radijas.app.data.StationRepository
import lt.radijas.app.data.USER_AGENT
import lt.radijas.app.ui.MainActivity
import lt.radijas.app.widget.WidgetState
import lt.radijas.app.widget.updateRadioWidgets
import kotlin.math.max
import kotlin.math.min

/**
 * Grojimas fone ir Android Auto. Media3 MediaLibraryService pati rūpinasi:
 *  - foreground servisu ir pranešimu su ⏮ ⏯ ⏭,
 *  - valdymu užrakintame ekrane, ausinių / Bluetooth / laikrodžio mygtukais,
 *  - garso fokusu (skambučiai, navigacija) ir ausinių ištraukimu.
 *
 * Čia pridėta radijui svarbi logika:
 *  - automatinis prisijungimas iš naujo nutrūkus ryšiui (su didėjančiu laukimu),
 *  - tinklo stebėjimas: grįžus internetui srautas paleidžiamas iš karto,
 *  - „užstrigusio“ buferio sargas,
 *  - perjungimas į atsarginį srauto adresą, jei pagrindinis neveikia,
 *  - dainos pavadinimas iš ICY metaduomenų,
 *  - miego laikmatis su švelniu nutildymu.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private lateinit var exo: ExoPlayer
    private lateinit var player: RadioPlayer
    private lateinit var repo: StationRepository
    private lateinit var effects: AudioEffects
    private lateinit var connectivity: ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var retryJob: Job? = null
    private var watchdogJob: Job? = null
    private var retryAttempt = 0
    private var failuresOnUrl = 0
    /** Ar dabartinis adresas jau buvo pagrojęs (jei ne – klaida greičiausiai dėl adreso, keičiam iš karto). */
    private var playedOnUrl = false
    private var allUrlsFailed = false
    private val urlIndex = mutableMapOf<String, Int>()
    private var lastForcedRefresh = 0L

    override fun onCreate() {
        super.onCreate()
        repo = (application as RadioApp).repository
        connectivity = getSystemService(ConnectivityManager::class.java)

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val mediaSourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(this, httpFactory))
            // ExoPlayer pats kelis kartus bando atnaujinti krovimą, kol groja buferis
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(LOADER_RETRIES))

        // Didesnis buferis – trumpi ryšio trūkiai (tuneliai, Wi-Fi -> 4G) nesigirdi
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 2_500, 5_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK) // CPU ir Wi-Fi neužmiega užrakinus ekraną
            .build()
        exo.repeatMode = Player.REPEAT_MODE_ALL
        exo.addListener(playerListener)
        effects = (application as RadioApp).effects
        effects.attach(exo.audioSessionId)
        player = RadioPlayer(exo)

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        mediaSession = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(openApp)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        )

        connectivity.registerDefaultNetworkCallback(networkCallback)
        observeSleepTimer()
        observeLibraryChanges()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    // ------------------------------------------------------------------
    // Valdiklio komandos (be jokio lango)
    // ------------------------------------------------------------------

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY -> {
                startForegroundPlaceholder()
                scope.launch { widgetPlay() }
            }
            ACTION_WIDGET_NEXT -> {
                startForegroundPlaceholder()
                scope.launch { widgetNext() }
            }
            ACTION_WIDGET_PAUSE -> player.pause()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private suspend fun widgetPlay() {
        if (exo.mediaItemCount > 0) {
            player.play()
        } else {
            val id = repo.lastStationId() ?: repo.favoriteStations().firstOrNull()?.id
            if (id != null) playStationDirect(id)
        }
        releasePlaceholderIfIdle()
    }

    private suspend fun widgetNext() {
        if (exo.mediaItemCount > 1) {
            player.seekToNext()
            player.play()
        } else {
            val favs = repo.favoriteStations()
            if (favs.isNotEmpty()) {
                val last = favs.indexOfFirst { it.id == repo.lastStationId() }
                playStationDirect(favs[(last + 1).mod(favs.size)].id)
            }
        }
        releasePlaceholderIfIdle()
    }

    /** Paleidžia stotį tiesiai grotuve (adresai parenkami čia pat, be valdiklio). */
    private suspend fun playStationDirect(stationId: String): Boolean {
        val list = repo.playlistFor(stationId)
        val items = resolveIds(list.map { it.id })
        if (items.isEmpty()) return false
        urlIndex.clear()
        repo.setLastStation(stationId)
        val index = items.indexOfFirst { it.mediaId == stationId }.coerceAtLeast(0)
        player.setMediaItems(items, index, C.TIME_UNSET)
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.prepare()
        player.play()
        return true
    }

    /**
     * Paleidus servisą iš valdiklio kaip „foreground“, Android reikalauja per kelias sekundes parodyti pranešimą.
     * Laikinas pranešimas naudoja tą patį ID kaip Media3 grotuvo pranešimas, todėl pradėjus groti jį pakeičia.
     */
    private fun startForegroundPlaceholder() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(PLACEHOLDER_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(PLACEHOLDER_CHANNEL, "Grotuvas", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(this, PLACEHOLDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Jungiamasi…")
            .setSilent(true)
            .build()
        runCatching {
            ServiceCompat.startForeground(
                this, DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        }
    }

    /** Jei nepavyko pradėti groti – laikinas pranešimas nuimamas. */
    private suspend fun releasePlaceholderIfIdle() {
        delay(4_000)
        if (!exo.playWhenReady) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    /** Nubraukus programėlę iš naujausių sąrašo radijas groja toliau; jei sustabdytas – servisas baigiamas. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        // Servisas baigia darbą – valdiklyje rodoma „Sustabdyta“
        WidgetState.save(this, exo.currentMediaItem?.mediaId ?: repo.lastStationId(), false, null)
        val appContext = applicationContext
        CoroutineScope(Dispatchers.Default).launch { updateRadioWidgets(appContext) }
        effects.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        PlaybackStatus.set(null)
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Grotuvo įvykiai
    // ------------------------------------------------------------------

    private val playerListener = object : Player.Listener {

        override fun onPlayerError(error: PlaybackException) {
            if (!exo.playWhenReady) return
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                exo.seekToDefaultPosition()
                exo.prepare()
                return
            }
            // Jei interneto nėra, adresas nekaltas – tiesiog laukiam ryšio
            if (isOnline()) failuresOnUrl++
            scheduleRetry(immediate = !playedOnUrl && !allUrlsFailed)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                retryAttempt = 0
                failuresOnUrl = 0
                playedOnUrl = true
                allUrlsFailed = false
                retryJob?.cancel()
                PlaybackStatus.set(null)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            watchdogJob?.cancel()
            if (playbackState == Player.STATE_BUFFERING && exo.playWhenReady) {
                watchdogJob = scope.launch {
                    delay(BUFFERING_TIMEOUT_MS)
                    if (exo.playbackState == Player.STATE_BUFFERING && exo.playWhenReady) {
                        // Srautas „pakibo“ – jungiamės iš naujo
                        if (isOnline()) failuresOnUrl++
                        exo.stop()
                        scheduleRetry(immediate = true)
                    }
                }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            pushWidgetState()
            if (!playWhenReady) {
                retryJob?.cancel()
                watchdogJob?.cancel()
                PlaybackStatus.set(null)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            retryAttempt = 0
            failuresOnUrl = 0
            playedOnUrl = false
            allUrlsFailed = false
            retryJob?.cancel()
            PlaybackStatus.set(null)
            mediaItem?.mediaId?.let { repo.setLastStation(it) }
            pushWidgetState()
            if (mediaItem?.mediaMetadata?.artist != null) updateSong(null)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            effects.attach(audioSessionId)
        }

        override fun onMetadata(metadata: Metadata) {
            for (i in 0 until metadata.length()) {
                val entry = metadata.get(i)
                if (entry is IcyInfo) {
                    val title = entry.title?.trim()?.takeIf { it.isNotEmpty() && it != "-" }
                    updateSong(title)
                }
            }
        }
    }

    private var lastWidgetState: Triple<String?, Boolean, String?>? = null

    /** Valdiklis pradiniame ekrane atnaujinamas tik pasikeitus stočiai arba grojimo būsenai. */
    private fun pushWidgetState() {
        val item = exo.currentMediaItem
        val state = Triple(item?.mediaId, exo.playWhenReady, item?.mediaMetadata?.artist?.toString())
        if (state == lastWidgetState) return
        lastWidgetState = state
        WidgetState.save(this, state.first, state.second, state.third)
        scope.launch { updateRadioWidgets(this@PlaybackService) }
    }

    /** Dainos pavadinimas rodomas pranešime ir užrakinimo ekrane (kaip „atlikėjas“). */
    private fun updateSong(song: String?) {
        val item = exo.currentMediaItem ?: return
        if (item.mediaMetadata.artist?.toString() == song) return
        val meta = item.mediaMetadata.buildUpon().setArtist(song).build()
        // Tas pats adresas -> ExoPlayer atnaujina tik metaduomenis, grojimas nenutrūksta
        exo.replaceMediaItem(exo.currentMediaItemIndex, item.buildUpon().setMediaMetadata(meta).build())
        pushWidgetState()
    }

    // ------------------------------------------------------------------
    // Prisijungimas iš naujo
    // ------------------------------------------------------------------

    private fun scheduleRetry(immediate: Boolean) {
        retryJob?.cancel()
        if (!isOnline()) {
            PlaybackStatus.set("Nėra interneto ryšio – laukiama…")
            return // tęs networkCallback
        }
        val delayMs = if (immediate) 500L else BACKOFF_MS[min(retryAttempt, BACKOFF_MS.lastIndex)]
        retryAttempt++
        PlaybackStatus.set(
            if (allUrlsFailed) "Stotis šiuo metu nepasiekiama – bandoma toliau…"
            else if (!playedOnUrl) "Jungiamasi…"
            else "Ryšys nutrūko – jungiamasi iš naujo ($retryAttempt)…"
        )
        retryJob = scope.launch {
            delay(delayMs)
            reconnect()
        }
    }

    private suspend fun reconnect() {
        if (!exo.playWhenReady || exo.mediaItemCount == 0) return
        if (!isOnline()) {
            PlaybackStatus.set("Nėra interneto ryšio – laukiama…")
            return
        }
        val threshold = if (playedOnUrl) FAILURES_BEFORE_SWITCH else 1
        if (failuresOnUrl >= threshold) {
            failuresOnUrl = 0
            switchToNextUrl()
        }
        if (exo.playbackState == Player.STATE_IDLE) {
            exo.prepare()
        }
    }

    /** Pagrindinis adresas neveikia – bandom kitą; visus išbandžius atnaujinam iš Radio Browser. */
    private suspend fun switchToNextUrl() {
        val item = exo.currentMediaItem ?: return
        val index = exo.currentMediaItemIndex
        val stationId = item.mediaId
        var urls = repo.stationById(stationId)?.urls ?: return
        var next = (urlIndex[stationId] ?: 0) + 1
        if (next >= urls.size) {
            allUrlsFailed = true
            if (maybeForceRefresh()) {
                urls = repo.stationById(stationId)?.urls ?: urls
            }
            next = 0
        }
        if (urls.isEmpty()) return
        urlIndex[stationId] = next
        playedOnUrl = false
        val uri = PlaylistResolver.resolve(urls[next])
        if (uri != item.localConfiguration?.uri?.toString()) {
            // Svarbu: per laukimą vartotojas galėjo perjungti stotį
            if (exo.currentMediaItem?.mediaId == stationId) {
                exo.replaceMediaItem(index, item.withStreamUri(uri))
            }
        }
    }

    private suspend fun maybeForceRefresh(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (lastForcedRefresh != 0L && now - lastForcedRefresh < 10 * 60_000L) return false
        lastForcedRefresh = now
        return repo.refreshFromRadioBrowser(force = true)
    }

    private fun isOnline(): Boolean {
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch { onNetworkAvailable() }
        }
    }

    private suspend fun onNetworkAvailable() {
        if (!exo.playWhenReady || exo.mediaItemCount == 0) return
        if (exo.playbackState == Player.STATE_IDLE || exo.playerError != null) {
            retryJob?.cancel()
            retryAttempt = 0
            PlaybackStatus.set("Ryšys atsirado – jungiamasi…")
            delay(1_000) // leidžiam tinklui nusistovėti
            reconnect()
        }
    }

    // ------------------------------------------------------------------
    // Miego laikmatis
    // ------------------------------------------------------------------

    private fun observeSleepTimer() {
        scope.launch {
            SleepTimer.endsAt.collectLatest { endsAt ->
                exo.volume = 1f
                if (endsAt == null) return@collectLatest
                while (true) {
                    val left = endsAt - SystemClock.elapsedRealtime()
                    if (left <= 0) break
                    if (left < FADE_MS) exo.volume = left.toFloat() / FADE_MS
                    delay(min(left, 500L))
                }
                player.pause()
                exo.volume = 1f
                SleepTimer.cancel()
            }
        }
    }

    // ------------------------------------------------------------------
    // Valdiklių užklausos ir Android Auto naršymas
    // ------------------------------------------------------------------

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val extras = Bundle().apply {
                putBoolean(CONTENT_STYLE_SUPPORTED, true)
                putInt(CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_LIST)
                putInt(CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_GRID)
                putBoolean(SEARCH_SUPPORTED, true)
            }
            val rootParams = MediaLibraryService.LibraryParams.Builder().setExtras(extras).build()
            return Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT_ID, "LT Radijas"), rootParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items: List<MediaItem> = when (parentId) {
                ROOT_ID -> listOf(folder(FAVORITES_ID, "Mėgstamos"), folder(ALL_ID, "Visos stotys"))
                FAVORITES_ID -> repo.favoriteStations().map { it.toMediaItem() }
                ALL_ID -> repo.visibleStations().map { it.toMediaItem() }
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(paged(items, page, pageSize), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = when (mediaId) {
                ROOT_ID -> folder(ROOT_ID, "LT Radijas")
                FAVORITES_ID -> folder(FAVORITES_ID, "Mėgstamos")
                ALL_ID -> folder(ALL_ID, "Visos stotys")
                else -> repo.stationById(mediaId)?.toMediaItem()
            }
            return Futures.immediateFuture(
                if (item != null) LibraryResult.ofItem(item, null)
                else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
            )
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            session.notifySearchResultChanged(browser, query, repo.search(query).size, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items = repo.search(query).map { it.toMediaItem() }
            return Futures.immediateFuture(LibraryResult.ofItemList(paged(items, page, pageSize), params))
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            urlIndex.clear()
            var ids = mediaItems.mapNotNull { stationIdFor(it) }
            val startId = mediaItems.getOrNull(max(0, startIndex))?.let { stationIdFor(it) } ?: ids.firstOrNull()
            // Android Auto / balsas paleidžia vieną stotį – grojaraštis papildomas mėgstamomis, kad veiktų ⏮ ⏭
            if (ids.size == 1) ids = repo.playlistFor(ids[0]).map { it.id }.ifEmpty { ids }
            val resolved = resolveIds(ids)
            check(resolved.isNotEmpty()) { "Nerasta ką groti" }
            val newIndex = max(0, resolved.indexOfFirst { it.mediaId == startId })
            MediaSession.MediaItemsWithStartPosition(resolved, newIndex, C.TIME_UNSET)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = scope.future {
            resolveIds(mediaItems.mapNotNull { stationIdFor(it) }).toMutableList()
        }

        /** Bluetooth / ausinių / automobilio „play“, kai programėlė išjungta – paleidžiama paskutinė stotis. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val lastId = repo.lastStationId() ?: repo.favorites.value.firstOrNull()
            val items = resolveIds(repo.playlistFor(lastId).map { it.id })
            check(items.isNotEmpty()) { "Nėra ką groti" }
            val index = max(0, items.indexOfFirst { it.mediaId == lastId })
            MediaSession.MediaItemsWithStartPosition(items, index, C.TIME_UNSET)
        }
    }

    /**
     * Stoties ID iš užklausos. Balso komanda („Ok Google, paleisk Laluna per LT Radijas“)
     * atkeliauja kaip MediaItem be ID, bet su paieškos tekstu.
     */
    private fun stationIdFor(item: MediaItem): String? {
        if (item.mediaId.isNotEmpty() && repo.stationById(item.mediaId) != null) return item.mediaId
        val query = item.requestMetadata.searchQuery?.trim()
        if (query != null) {
            if (query.isEmpty()) return repo.lastStationId() ?: repo.favorites.value.firstOrNull()
            return repo.search(query).firstOrNull()?.id
        }
        return null
    }

    private fun folder(id: String, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                    .build()
            )
            .build()

    private fun paged(items: List<MediaItem>, page: Int, pageSize: Int): ImmutableList<MediaItem> {
        if (pageSize <= 0 || pageSize == Int.MAX_VALUE) return ImmutableList.copyOf(items)
        val from = (page.toLong() * pageSize).coerceAtMost(items.size.toLong()).toInt()
        return ImmutableList.copyOf(items.drop(from).take(pageSize))
    }

    /** Android Auto sąrašai atnaujinami, kai pasikeičia mėgstamos, paslėptos ar stočių duomenys. */
    private fun observeLibraryChanges() {
        scope.launch {
            combine(repo.stations, repo.favorites, repo.hidden) { _, _, _ -> }.drop(1).collect {
                mediaSession?.let { s ->
                    s.notifyChildrenChanged(FAVORITES_ID, repo.favoriteStations().size, null)
                    s.notifyChildrenChanged(ALL_ID, repo.visibleStations().size, null)
                }
            }
        }
    }

    private suspend fun resolveIds(ids: List<String>): List<MediaItem> {
        var stations = repo.allStations()
        if (ids.any { id -> stations.firstOrNull { it.id == id }?.urls.isNullOrEmpty() }) {
            // Pirmas paleidimas be podėlio – palaukiam Radio Browser
            withTimeoutOrNull(8_000) { repo.refreshFromRadioBrowser(force = false) }
            stations = repo.allStations()
        }
        return ids.mapNotNull { id ->
            val st = stations.firstOrNull { it.id == id } ?: return@mapNotNull null
            val url = st.urls.firstOrNull() ?: return@mapNotNull null
            st.toMediaItem().withStreamUri(PlaylistResolver.resolve(url))
        }
    }

    companion object {
        const val ACTION_WIDGET_PLAY = "lt.radijas.app.widget.PLAY"
        const val ACTION_WIDGET_PAUSE = "lt.radijas.app.widget.PAUSE"
        const val ACTION_WIDGET_NEXT = "lt.radijas.app.widget.NEXT"

        fun widgetIntent(context: Context, action: String): Intent =
            Intent(context, PlaybackService::class.java).setAction(action)

        private const val PLACEHOLDER_CHANNEL = "player_start"
        private const val ROOT_ID = "root"
        private const val FAVORITES_ID = "favorites"
        private const val ALL_ID = "all"
        private const val CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val CONTENT_STYLE_BROWSABLE_HINT = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val CONTENT_STYLE_PLAYABLE_HINT = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"
        private const val CONTENT_STYLE_LIST = 1
        private const val CONTENT_STYLE_GRID = 2
        private const val LOADER_RETRIES = 6
        private const val FAILURES_BEFORE_SWITCH = 2
        private const val BUFFERING_TIMEOUT_MS = 25_000L
        private const val FADE_MS = 15_000L
        private val BACKOFF_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000, 30_000)
    }
}
