package lt.radijas.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

const val USER_AGENT = "LietuviskasRadijas/1.0 (Android)"

/**
 * Atviras radijo stočių katalogas https://www.radio-browser.info.
 * Iš jo gaunami patikrinti srautų adresai ir logotipai, todėl pasikeitus
 * stoties adresui programėlės perrašyti nereikia.
 */
object RadioBrowser {

    private val servers = listOf(
        "all.api.radio-browser.info",
        "de1.api.radio-browser.info",
        "de2.api.radio-browser.info",
        "fi1.api.radio-browser.info",
    )

    data class RbStation(
        val name: String,
        val url: String,
        val favicon: String,
        val codec: String,
        val votes: Int,
        val clicks: Int,
        val ok: Boolean,
        val key: Set<String>,
    )

    data class Match(val urls: List<String>, val logo: String?)

    suspend fun fetchLithuanian(): List<RbStation> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (host in servers) {
            try {
                val body = httpGet("https://$host/json/stations/bycountrycodeexact/LT?hidebroken=false&limit=2000")
                return@withContext parse(body)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Radio Browser nepasiekiamas")
    }

    private fun parse(body: String): List<RbStation> {
        val arr = JSONArray(body)
        val out = ArrayList<RbStation>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.optString("name").trim()
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }.trim()
            if (name.isEmpty() || !url.startsWith("http")) continue
            out += RbStation(
                name = name,
                url = url,
                favicon = o.optString("favicon").trim(),
                codec = o.optString("codec"),
                votes = o.optInt("votes"),
                clicks = o.optInt("clickcount"),
                ok = o.optInt("lastcheckok", 0) == 1,
                key = normalize(name),
            )
        }
        return out
    }

    /** Suranda stotį kataloge pagal pavadinimų variantus. */
    fun match(aliases: List<String>, list: List<RbStation>): Match? {
        val keys = aliases.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
        val hits = list.filter { it.key in keys }
            .sortedWith(
                compareByDescending<RbStation> { it.ok }
                    .thenByDescending { codecScore(it.codec) }
                    .thenByDescending { it.votes + it.clicks }
            )
        if (hits.isEmpty()) return null
        val urls = hits.map { it.url }.distinct().take(4)
        val logo = hits.firstOrNull { it.favicon.startsWith("http") }?.favicon
        return Match(urls, logo)
    }

    private fun codecScore(codec: String): Int = when (codec.uppercase()) {
        "MP3" -> 3
        "AAC" -> 2
        "AAC+" -> 1
        else -> 0
    }

    private val noise = setOf(
        "fm", "radijas", "radio", "radijo", "stotis", "lt", "mp3", "aac", "aacp", "hq", "lq",
        "online", "live", "lithuania", "lietuva", "kbps", "64", "128", "160", "192", "256", "320",
    )

    /** "Radijo stotis Laluna [MP3]" -> {"laluna"}, "M-1 PLIUS" -> {"m1", "plius"} */
    fun normalize(name: String): Set<String> {
        val plain = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("-", "")
        return plain.replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() && it !in noise }
            .toSet()
    }
}

/** Paprastas HTTP GET su dydžio riba (kad netyčia neskaitytume begalinio audio srauto). */
internal fun httpGet(url: String, timeoutMs: Int = 10_000, maxChars: Int = 5_000_000): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = timeoutMs
    conn.readTimeout = timeoutMs
    conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", USER_AGENT)
    try {
        val code = conn.responseCode
        if (code !in 200..299) throw IOException("HTTP $code")
        conn.inputStream.bufferedReader().use { reader ->
            val sb = StringBuilder()
            val buf = CharArray(8192)
            while (sb.length < maxChars) {
                val n = reader.read(buf)
                if (n < 0) break
                sb.append(buf, 0, n)
            }
            return sb.toString()
        }
    } finally {
        conn.disconnect()
    }
}
