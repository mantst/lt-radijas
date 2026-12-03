package lt.radijas.app.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import lt.radijas.app.data.StationRepository

/**
 * Paleidžia stotį. Grojaraštis – mėgstamos stotys, kad ⏮ ⏭ jas perjunginėtų.
 * Grąžina false, jei nėra ką groti.
 */
fun Player.playStation(repo: StationRepository, stationId: String): Boolean {
    val list = repo.playlistFor(stationId)
    if (list.none { it.id == stationId }) return false
    repo.setLastStation(stationId)
    if (currentMediaItem?.mediaId == stationId) {
        if (!playWhenReady || playerError != null) {
            prepare()
            play()
        }
        return true
    }
    val index = list.indexOfFirst { it.id == stationId }.coerceAtLeast(0)
    setMediaItems(list.map { it.toMediaItem() }, index, C.TIME_UNSET)
    repeatMode = Player.REPEAT_MODE_ALL
    prepare()
    play()
    return true
}
