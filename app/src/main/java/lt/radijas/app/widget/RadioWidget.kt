package lt.radijas.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.MutableStateFlow
import lt.radijas.app.R
import lt.radijas.app.RadioApp
import lt.radijas.app.data.Station
import lt.radijas.app.playback.PlaybackService
import lt.radijas.app.ui.MainActivity

/**
 * Valdiklis pradiniame ekrane:
 * viena eilutė su grojančios (arba paskutinės) stoties logotipu, pavadinimu,
 * dainos pavadinimu ir ⏯ / ⏭ mygtukais – kaip užrakinimo ekrane.
 */
class RadioWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as RadioApp).repository
        val initial = WidgetState.load(context)
        provideContent {
            // Būsena gaunama tiesiogiai iš grotuvo – valdiklis atsinaujina iškart,
            // net kol Android jį laiko atmintyje
            val live by WidgetState.live.collectAsState()
            val data = live ?: initial
            val station = remember(data.stationId) {
                repo.stationById(data.stationId ?: repo.lastStationId() ?: repo.favoriteStations().firstOrNull()?.id)
            }
            val logo = remember(station?.logoUrl) { loadLogo(context, station?.logoUrl) }
            WidgetContent(station, data.playing, data.song, logo)
        }
    }
}

class RadioWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RadioWidget()
}

data class WidgetData(val stationId: String?, val playing: Boolean, val song: String?)

/** Kas groja – įrašo grotuvo servisas, skaito valdiklis. */
object WidgetState {
    /** Gyva būsena tame pačiame procese; išsaugota kopija – kai procesas paleidžiamas iš naujo. */
    val live = MutableStateFlow<WidgetData?>(null)

    fun load(c: Context) = WidgetData(stationId(c), isPlaying(c), song(c))

    private fun prefs(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    fun save(c: Context, stationId: String?, playing: Boolean, song: String?) {
        prefs(c).edit().putString("station", stationId).putBoolean("playing", playing).putString("song", song).apply()
        live.value = WidgetData(stationId, playing, song)
    }

    fun song(c: Context): String? = prefs(c).getString("song", null)

    fun stationId(c: Context): String? = prefs(c).getString("station", null)
    fun isPlaying(c: Context): Boolean = prefs(c).getBoolean("playing", false)
}

suspend fun updateRadioWidgets(context: Context) {
    runCatching { RadioWidget().updateAll(context.applicationContext) }
}

private const val ASSET_PREFIX = "file:///android_asset/"
private val WidgetBackground = Color(0xFF161A23)

private fun loadLogo(context: Context, url: String?): Bitmap? {
    if (url == null || !url.startsWith(ASSET_PREFIX)) return null
    return runCatching {
        context.assets.open(url.removePrefix(ASSET_PREFIX)).use { BitmapFactory.decodeStream(it) }
            ?.let { Bitmap.createScaledBitmap(it, 144, 144, true) }
    }.getOrNull()
}

/** Viena eilutė, kaip užrakinimo ekrane: logotipas, stotis ir daina, ⏯, ⏭. */
@Composable
private fun WidgetContent(
    current: Station?,
    playing: Boolean,
    song: String?,
    logo: Bitmap?,
) {
    val context = LocalContext.current
    val height = LocalSize.current.height
    val logoSize = (height - 16.dp).coerceIn(32.dp, 52.dp)
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetLogo(current, logo, logoSize)
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                current?.name ?: "LT Radijas",
                style = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                if (playing) song?.takeIf { it.isNotBlank() } ?: "Groja" else "Sustabdyta",
                style = TextStyle(color = ColorProvider(Color(0xFFB0B6C3)), fontSize = 12.sp),
                maxLines = 1,
            )
        }
        // Komandos siunčiamos tiesiai grotuvo servisui – jokių langų ir animacijų.
        // Pradedant groti servisas paleidžiamas kaip „foreground“ (Android tai leidžia iš valdiklio).
        WidgetButton(
            icon = if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            description = if (playing) "Pauzė" else "Groti",
            action = if (playing) {
                actionStartService(PlaybackService.widgetIntent(context, PlaybackService.ACTION_WIDGET_PAUSE), isForegroundService = false)
            } else {
                actionStartService(PlaybackService.widgetIntent(context, PlaybackService.ACTION_WIDGET_PLAY), isForegroundService = true)
            },
        )
        WidgetButton(
            icon = R.drawable.ic_widget_next,
            description = "Kita mėgstama",
            action = actionStartService(PlaybackService.widgetIntent(context, PlaybackService.ACTION_WIDGET_NEXT), isForegroundService = true),
        )
    }
}

@Composable
private fun WidgetButton(icon: Int, description: String, action: Action) {
    Box(
        modifier = GlanceModifier
            .size(44.dp)
            .cornerRadius(22.dp)
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = description,
            modifier = GlanceModifier.size(28.dp),
        )
    }
}

@Composable
private fun WidgetLogo(station: Station?, bitmap: Bitmap?, size: Dp) {
    if (bitmap != null) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = station?.name,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.size(size).cornerRadius(12.dp),
        )
    } else {
        Box(
            modifier = GlanceModifier.size(size).background(Color(0xFF006A44)).cornerRadius(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials(station?.name ?: "LT"),
                style = TextStyle(color = ColorProvider(Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

private fun initials(name: String): String =
    name.split(' ', '-')
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { w -> w.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "♪" }
