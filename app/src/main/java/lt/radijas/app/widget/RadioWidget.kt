package lt.radijas.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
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
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lt.radijas.app.R
import lt.radijas.app.RadioApp
import lt.radijas.app.data.Station
import lt.radijas.app.ui.MainActivity

/**
 * Valdiklis pradiniame ekrane:
 *  - viršuje grojanti (arba paskutinė) stotis ir ⏯ mygtukas,
 *  - apačioje mėgstamų stočių logotipai – paspaudus stotis iškart pradeda groti.
 * Kiek logotipų telpa, priklauso nuo valdiklio pločio.
 */
class RadioWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as RadioApp).repository
        val favorites = repo.favoriteStations()
        val currentId = WidgetState.stationId(context) ?: repo.lastStationId() ?: favorites.firstOrNull()?.id
        val current = repo.stationById(currentId)
        val playing = WidgetState.isPlaying(context)
        val logos = withContext(Dispatchers.IO) {
            (listOfNotNull(current) + favorites).distinctBy { it.id }
                .associate { it.id to loadLogo(context, it.logoUrl) }
        }
        provideContent {
            WidgetContent(current, playing, favorites, logos)
        }
    }
}

class RadioWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RadioWidget()
}

/** Kas groja – įrašo grotuvo servisas, skaito valdiklis. */
object WidgetState {
    private fun prefs(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    fun save(c: Context, stationId: String?, playing: Boolean) {
        prefs(c).edit().putString("station", stationId).putBoolean("playing", playing).apply()
    }

    fun stationId(c: Context): String? = prefs(c).getString("station", null)
    fun isPlaying(c: Context): Boolean = prefs(c).getBoolean("playing", false)
}

suspend fun updateRadioWidgets(context: Context) {
    runCatching { RadioWidget().updateAll(context.applicationContext) }
}

private const val ASSET_PREFIX = "file:///android_asset/"
private val WidgetBackground = Color(0xFF161A23)
private val AccentYellow = Color(0xFFFDB913)

private fun loadLogo(context: Context, url: String?): Bitmap? {
    if (url == null || !url.startsWith(ASSET_PREFIX)) return null
    return runCatching {
        context.assets.open(url.removePrefix(ASSET_PREFIX)).use { BitmapFactory.decodeStream(it) }
            ?.let { Bitmap.createScaledBitmap(it, 144, 144, true) }
    }.getOrNull()
}

@Composable
private fun WidgetContent(
    current: Station?,
    playing: Boolean,
    favorites: List<Station>,
    logos: Map<String, Bitmap?>,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBackground)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WidgetLogo(current, logos, 44.dp)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    current?.name ?: "LT Radijas",
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    if (playing) "Groja" else "Sustabdyta",
                    style = TextStyle(color = ColorProvider(Color(0xFFB0B6C3)), fontSize = 12.sp),
                    maxLines = 1,
                )
            }
            Box(
                modifier = GlanceModifier
                    .size(48.dp)
                    .background(AccentYellow)
                    .cornerRadius(24.dp)
                    .clickable(actionStartActivity(WidgetActionActivity.toggleIntent(context))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play),
                    contentDescription = if (playing) "Pauzė" else "Groti",
                    modifier = GlanceModifier.size(28.dp),
                )
            }
        }
        if (size.height >= 110.dp && favorites.isNotEmpty()) {
            val tile = 52.dp
            val count = ((size.width.value - 24f + 8f) / (tile.value + 8f)).toInt().coerceIn(1, 8)
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                favorites.take(count).forEachIndexed { i, st ->
                    if (i > 0) Spacer(GlanceModifier.width(8.dp))
                    Box(
                        GlanceModifier.clickable(
                            actionStartActivity(WidgetActionActivity.playIntent(context, st.id))
                        )
                    ) {
                        WidgetLogo(st, logos, tile)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetLogo(station: Station?, logos: Map<String, Bitmap?>, size: Dp) {
    val bitmap = station?.let { logos[it.id] }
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
