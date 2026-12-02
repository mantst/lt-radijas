package lt.radijas.app.playback

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import lt.radijas.app.RadioApp
import lt.radijas.app.data.USER_AGENT
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Android Auto nemoka pats parsisiųsti paveikslėlių iš interneto – jam reikia content:// adresų.
 * Šis tiekėjas parsiunčia stoties logotipą, laiko jį podėlyje ir atiduoda kaip failą.
 * Saugumui aptarnaujami tik žinomų stočių logotipai.
 */
class ArtworkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("Nėra konteksto")
        uri.getQueryParameter("a")?.let { return openAsset(ctx, it) }
        val url = uri.getQueryParameter("u") ?: throw FileNotFoundException("Nėra adreso")
        val repo = (ctx.applicationContext as RadioApp).repository
        if (repo.allStations().none { it.logoUrl == url }) throw FileNotFoundException("Nežinomas logotipas")

        val dir = File(ctx.cacheDir, "artwork").apply { mkdirs() }
        val file = File(dir, sha1(url))
        if (!file.exists() || file.length() == 0L) {
            val tmp = File(dir, file.name + ".tmp")
            try {
                download(url, tmp)
                if (!tmp.renameTo(file)) throw IOException("Nepavyko išsaugoti")
            } catch (e: Exception) {
                tmp.delete()
                throw FileNotFoundException(e.message ?: "Klaida")
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** Programėlėje įdėtas logotipas: nukopijuojamas į podėlį ir atiduodamas kaip failas. */
    private fun openAsset(ctx: android.content.Context, path: String): ParcelFileDescriptor {
        if (!ASSET_PATH.matches(path)) throw FileNotFoundException("Netinkamas kelias")
        val dir = File(ctx.cacheDir, "artwork").apply { mkdirs() }
        val file = File(dir, "asset_" + path.substringAfterLast('/'))
        if (!file.exists() || file.length() == 0L) {
            try {
                ctx.assets.open(path).use { input -> file.outputStream().use { input.copyTo(it) } }
            } catch (e: Exception) {
                file.delete()
                throw FileNotFoundException(e.message ?: "Nėra failo")
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun download(url: String, target: File) {
        var current = url
        repeat(5) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", USER_AGENT)
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    // HttpURLConnection neseka http <-> https peradresavimų, todėl tai darome patys
                    current = URL(URL(current), conn.getHeaderField("Location") ?: throw IOException("Be Location")).toString()
                    return@repeat
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                conn.inputStream.use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(16_384)
                        var total = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_BYTES) throw IOException("Per didelis paveikslėlis")
                            out.write(buf, 0, n)
                        }
                    }
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Per daug peradresavimų")
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    override fun getType(uri: Uri): String = "image/*"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "lt.radijas.app.artwork"
        private const val MAX_BYTES = 3 * 1024 * 1024

        private const val ASSET_PREFIX = "file:///android_asset/"
        private val ASSET_PATH = Regex("^logos/[a-z0-9_]+\\.png$")

        fun uriFor(url: String?): Uri? = when {
            url == null -> null
            url.startsWith(ASSET_PREFIX) ->
                Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("asset")
                    .appendQueryParameter("a", url.removePrefix(ASSET_PREFIX)).build()
            url.startsWith("http") ->
                Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("logo")
                    .appendQueryParameter("u", url).build()
            else -> null
        }
    }
}
