package lt.radijas.app.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import lt.radijas.app.RadioApp
import lt.radijas.app.playback.PlaybackService
import lt.radijas.app.playback.playStation

/**
 * Nematomas langas valdiklio mygtukams.
 * Android neleidžia pradėti groti fone tiesiog iš valdiklio, bet leidžia atidaryti langą –
 * todėl langas trumpam prisijungia prie grotuvo, perduoda komandą ir užsidaro.
 */
class WidgetActionActivity : ComponentActivity() {

    private var future: ListenableFuture<MediaController>? = null
    private var finished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as RadioApp).repository
        val action = intent?.action
        val stationId = intent?.data?.lastPathSegment

        val f = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java)))
            .buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull()
            if (c == null) {
                finishNow()
                return@addListener
            }
            val starting = when (action) {
                ACTION_PLAY -> stationId != null && c.playStation(repo, stationId)
                ACTION_TOGGLE -> when {
                    c.playWhenReady -> {
                        c.pause()
                        false
                    }
                    c.mediaItemCount == 0 -> {
                        val id = repo.lastStationId() ?: repo.favoriteStations().firstOrNull()?.id
                        id != null && c.playStation(repo, id)
                    }
                    else -> {
                        c.play()
                        true
                    }
                }
                ACTION_NEXT -> when {
                    c.mediaItemCount > 1 -> {
                        c.seekToNext()
                        if (!c.playWhenReady) c.play()
                        true
                    }
                    else -> {
                        // Grotuvas dar neparuoštas – paleidžiama kita mėgstama po paskutinės klausytos
                        val favs = repo.favoriteStations()
                        val last = favs.indexOfFirst { it.id == repo.lastStationId() }
                        val id = favs.getOrNull((last + 1).mod(favs.size.coerceAtLeast(1)))?.id
                        id != null && c.playStation(repo, id)
                    }
                }
                else -> false
            }
            if (!starting) {
                window.decorView.postDelayed({ finishNow() }, 300)
                return@addListener
            }
            // Laukiam, kol grotuvas pradės jungtis (servisas tada tampa „foreground“) – tik tada atsijungiam
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (player.playWhenReady && player.playbackState != Player.STATE_IDLE) {
                        window.decorView.postDelayed({ finishNow() }, 500)
                    }
                }
            })
            window.decorView.postDelayed({ finishNow() }, 6_000)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun finishNow() {
        if (finished) return
        finished = true
        future?.let { MediaController.releaseFuture(it) }
        finish()
    }

    override fun onDestroy() {
        if (!finished) {
            finished = true
            future?.let { MediaController.releaseFuture(it) }
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "lt.radijas.app.widget.PLAY"
        const val ACTION_TOGGLE = "lt.radijas.app.widget.TOGGLE"
        const val ACTION_NEXT = "lt.radijas.app.widget.NEXT"

        fun playIntent(context: Context, stationId: String): Intent =
            Intent(context, WidgetActionActivity::class.java)
                .setAction(ACTION_PLAY)
                .setData(Uri.parse("ltradijas://play/$stationId")) // kiekvienai stočiai savas PendingIntent
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun nextIntent(context: Context): Intent =
            Intent(context, WidgetActionActivity::class.java)
                .setAction(ACTION_NEXT)
                .setData(Uri.parse("ltradijas://next"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun toggleIntent(context: Context): Intent =
            Intent(context, WidgetActionActivity::class.java)
                .setAction(ACTION_TOGGLE)
                .setData(Uri.parse("ltradijas://toggle"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
