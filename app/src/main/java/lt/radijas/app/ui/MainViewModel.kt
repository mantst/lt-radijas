package lt.radijas.app.ui

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.radijas.app.RadioApp
import lt.radijas.app.data.Station
import lt.radijas.app.playback.PlaybackService
import lt.radijas.app.playback.PlaybackStatus
import lt.radijas.app.playback.SleepTimer
import lt.radijas.app.playback.toMediaItem

data class PlayerUiState(
    val stationId: String? = null,
    val stationName: String? = null,
    val logoUrl: String? = null,
    val song: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playWhenReady: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val repo = (app as RadioApp).repository
    val stations = repo.stations
    val favorites = repo.favorites
    val hidden = repo.hidden
    val refreshing = repo.refreshing
    val status = PlaybackStatus.message
    val sleepEndsAt = SleepTimer.endsAt
    val effects = (app as RadioApp).effects

    private val _player = MutableStateFlow(PlayerUiState())
    val player: StateFlow<PlayerUiState> = _player

    private var controller: MediaController? = null
    private val controllerFuture: ListenableFuture<MediaController>

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(app, token).buildAsync()
        controllerFuture.addListener({
            val c = runCatching { controllerFuture.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            sync()
        }, ContextCompat.getMainExecutor(app))
    }

    private fun sync() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val meta = item?.mediaMetadata
        _player.value = PlayerUiState(
            stationId = item?.mediaId,
            stationName = meta?.title?.toString(),
            logoUrl = meta?.artworkUri?.toString(),
            song = meta?.artist?.toString(),
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            playWhenReady = c.playWhenReady,
        )
    }

    fun play(station: Station) {
        val c = controller ?: return
        repo.setLastStation(station.id)
        if (c.currentMediaItem?.mediaId == station.id) {
            if (!c.playWhenReady || c.playerError != null) {
                c.prepare()
                c.play()
            }
            return
        }
        val list = repo.playlistFor(station.id)
        val index = list.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
        c.setMediaItems(list.map { it.toMediaItem() }, index, C.TIME_UNSET)
        c.repeatMode = Player.REPEAT_MODE_ALL
        c.prepare()
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.playWhenReady) {
            c.pause()
        } else if (c.mediaItemCount == 0) {
            val last = repo.stationById(repo.lastStationId()) ?: repo.favoriteStations().firstOrNull()
            last?.let { play(it) }
        } else {
            c.play()
        }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun setSleepTimer(minutes: Int?) {
        if (minutes == null) SleepTimer.cancel() else SleepTimer.start(minutes)
    }

    suspend fun refreshNow(): Boolean = repo.refreshFromRadioBrowser(force = true)

    override fun onCleared() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}
