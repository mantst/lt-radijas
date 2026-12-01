package lt.radijas.app.playback

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Radijui pritaikytas grotuvas:
 *  - ⏮ / ⏭ visada perjungia stotį (o ne „persuka į pradžią“);
 *  - po ilgesnės pauzės grįžtama į tiesioginį eterį, o ne grojama sena buferio dalis;
 *  - paspaudus „groti“ po klaidos srautas paruošiamas iš naujo.
 */
@OptIn(UnstableApi::class)
class RadioPlayer(private val exo: ExoPlayer) : ForwardingPlayer(exo) {

    private var pausedAt = 0L

    override fun play() {
        val stale = pausedAt != 0L && SystemClock.elapsedRealtime() - pausedAt > RESYNC_AFTER_PAUSE_MS
        pausedAt = 0L
        if (exo.mediaItemCount > 0) {
            if (stale) {
                exo.stop()
                exo.prepare()
            } else if (exo.playbackState == Player.STATE_IDLE) {
                exo.prepare()
            }
        }
        super.play()
    }

    override fun pause() {
        pausedAt = SystemClock.elapsedRealtime()
        super.pause()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) play() else pause()
    }

    override fun seekToNext() {
        exo.seekToNextMediaItem()
    }

    override fun seekToPrevious() {
        exo.seekToPreviousMediaItem()
    }

    private companion object {
        const val RESYNC_AFTER_PAUSE_MS = 10_000L
    }
}
