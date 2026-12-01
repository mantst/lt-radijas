package lt.radijas.app.playback

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.radijas.app.data.Station

/** Pranešimas apie prisijungimą iš naujo, rodomas vartotojo sąsajoje. */
object PlaybackStatus {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun set(msg: String?) {
        _message.value = msg
    }
}

/** Miego laikmatis. Laikas skaičiuojamas pagal elapsedRealtime. */
object SleepTimer {
    private val _endsAt = MutableStateFlow<Long?>(null)
    val endsAt: StateFlow<Long?> = _endsAt

    fun start(minutes: Int) {
        _endsAt.value = SystemClock.elapsedRealtime() + minutes * 60_000L
    }

    fun cancel() {
        _endsAt.value = null
    }
}

/**
 * MediaItem be adreso – adresą parenka servisas (onSetMediaItems).
 * Logotipas perduodamas kaip content:// (žr. ArtworkProvider), kad jį matytų ir Android Auto.
 */
fun Station.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(name)
                .setStation(name)
                .setArtworkUri(ArtworkProvider.uriFor(logoUrl))
                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .setGenre(genre)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build()
        )
        .build()

/** Priskiria srauto adresą; HLS atpažįstamas pagal .m3u8. */
fun MediaItem.withStreamUri(uri: String): MediaItem =
    buildUpon()
        .setUri(uri)
        .setMimeType(if (uri.contains(".m3u8", ignoreCase = true)) MimeTypes.APPLICATION_M3U8 else null)
        .build()
