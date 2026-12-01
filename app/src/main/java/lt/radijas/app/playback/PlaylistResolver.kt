package lt.radijas.app.playback

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lt.radijas.app.data.httpGet

/**
 * ExoPlayer nemoka groti .pls / .m3u (ne HLS) grojaraščių,
 * todėl iš jų ištraukiamas pirmas tikras srauto adresas.
 */
object PlaylistResolver {

    suspend fun resolve(url: String): String = withContext(Dispatchers.IO) {
        val path = url.substringBefore('?').lowercase()
        val isPlaylist = path.endsWith(".pls") || path.endsWith(".m3u") || path.endsWith(".asx")
        if (!isPlaylist) return@withContext url
        try {
            val body = httpGet(url, timeoutMs = 8_000, maxChars = 100_000)
            body.lineSequence()
                .map { it.trim() }
                .mapNotNull { line ->
                    when {
                        line.startsWith("http", ignoreCase = true) -> line
                        line.startsWith("file", ignoreCase = true) && line.contains('=') ->
                            line.substringAfter('=').trim()
                        line.contains("href=\"http", ignoreCase = true) ->
                            line.substringAfter("href=\"").substringBefore('"')
                        else -> null
                    }
                }
                .firstOrNull { it.startsWith("http", ignoreCase = true) }
                ?: url
        } catch (e: Exception) {
            url
        }
    }
}
