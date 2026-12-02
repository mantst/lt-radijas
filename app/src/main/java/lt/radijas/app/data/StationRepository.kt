package lt.radijas.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * Visi duomenys: stočių sąrašas, mėgstamos, vartotojo stotys,
 * rankiniai adresų pakeitimai ir Radio Browser podėlis.
 * Saugoma SharedPreferences – asmeninei programėlei to pakanka.
 */
class StationRepository(context: Context) {

    private val prefs = context.getSharedPreferences("radio", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val refreshMutex = Mutex()

    /** Programėlėje įdėti logotipai (assets/logos/<id>.png) – veikia ir be interneto. */
    private val assetLogos: Set<String> =
        runCatching { context.assets.list("logos")?.toSet() }.getOrNull().orEmpty()

    private val _favorites = MutableStateFlow(loadFavorites())
    val favorites: StateFlow<List<String>> = _favorites

    private val _custom = MutableStateFlow(loadCustom())
    // Rankinis adresų keitimas pašalintas – seni pakeitimai išvalomi, kad netrukdytų
    private val _overrides = MutableStateFlow<Map<String, String>>(emptyMap())
        .also { prefs.edit().remove(KEY_OVERRIDES).apply() }
    private val _rb = MutableStateFlow(loadRb())

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    val stations: StateFlow<List<Station>> =
        combine(_custom, _overrides, _rb) { c, o, rb -> build(c, o, rb) }
            .stateIn(scope, SharingStarted.Eagerly, build(_custom.value, _overrides.value, _rb.value))

    /** Visada naujausias sąrašas (be StateFlow vėlavimo) – naudoja grotuvo servisas. */
    fun allStations(): List<Station> = build(_custom.value, _overrides.value, _rb.value)

    fun stationById(id: String?): Station? = id?.let { i -> allStations().firstOrNull { it.id == i } }

    /** Mėgstamos be paslėptų. */
    fun favoriteStations(): List<Station> {
        val map = allStations().associateBy { it.id }
        val hidden = _hidden.value
        return _favorites.value.filter { it !in hidden }.mapNotNull { map[it] }
    }

    /** Visos stotys be paslėptų (Android Auto sąrašui). */
    fun visibleStations(): List<Station> = allStations().filter { it.id !in _hidden.value }

    /** Stoties paieška pagal pavadinimą (balso komandoms ir Android Auto paieškai). */
    fun search(query: String): List<Station> {
        val q = RadioBrowser.normalize(query)
        if (q.isEmpty()) return emptyList()
        val list = visibleStations()
        val exact = list.filter { RadioBrowser.normalize(it.name) == q }
        if (exact.isNotEmpty()) return exact
        val plainQ = q.joinToString(" ")
        return list.filter { st ->
            val n = RadioBrowser.normalize(st.name)
            n.containsAll(q) || n.joinToString(" ").contains(plainQ) ||
                st.genre.lowercase().contains(query.trim().lowercase())
        }
    }

    // ---------- Paslėptos stotys ----------

    private val _hidden = MutableStateFlow(
        prefs.getString(KEY_HIDDEN, "").orEmpty().split(",").filter { it.isNotBlank() }.toSet()
    )
    val hidden: StateFlow<Set<String>> = _hidden

    fun setHidden(id: String, hide: Boolean) {
        val set = if (hide) _hidden.value + id else _hidden.value - id
        _hidden.value = set
        prefs.edit().putString(KEY_HIDDEN, set.joinToString(",")).apply()
    }

    /** Grojaraštis: mėgstamos stotys (⏮ ⏭ perjungia tik jas). Nemėgstama stotis dedama priekyje. */
    fun playlistFor(stationId: String?): List<Station> {
        val favs = favoriteStations()
        val st = stationById(stationId) ?: return favs
        return if (favs.any { it.id == st.id }) favs else listOf(st) + favs
    }

    private fun build(
        custom: List<CustomStation>,
        overrides: Map<String, String>,
        rb: Map<String, RadioBrowser.Match>,
    ): List<Station> {
        val builtIn = BuiltInStations.all.map { d ->
            val m = rb[d.id]
            // Eilė: rankinis adresas -> patikrinti adresai -> atsarginiai iš katalogo
            val urls = buildList {
                overrides[d.id]?.let { add(it) }
                addAll(d.urls)
                m?.urls?.filter { u -> d.blockUrls.none { u.contains(it, ignoreCase = true) } }?.let { addAll(it) }
            }.withHttpFallback()
            val logo = if ("${d.id}.png" in assetLogos) "$ASSET_LOGO_PREFIX${d.id}.png" else m?.logo
            Station(d.id, d.name, d.genre, d.city, logo, urls)
        }
        val mine = custom.map { c ->
            val urls = listOfNotNull(overrides[c.id], c.url).withHttpFallback()
            Station(c.id, c.name, "Mano stotis", "", null, urls, isCustom = true)
        }
        return (builtIn + mine).sortedBy { it.name.lowercase() }
    }

    /**
     * Jei HTTPS neveikia (pvz. pasibaigęs serverio sertifikatas), paskutiniais bandomi
     * tie patys adresai per paprastą HTTP.
     */
    private fun List<String>.withHttpFallback(): List<String> {
        val base = distinct()
        val http = base.filter { it.startsWith("https://", ignoreCase = true) }
            .map { "http://" + it.substring(8) }
        return (base + http).distinct()
    }

    // ---------- Mėgstamos ----------

    fun isFavorite(id: String) = id in _favorites.value

    fun toggleFavorite(id: String) {
        val list = _favorites.value.toMutableList()
        if (!list.remove(id)) list.add(id)
        saveFavorites(list)
    }

    fun moveFavorite(id: String, delta: Int) {
        val list = _favorites.value.toMutableList()
        val from = list.indexOf(id)
        if (from < 0) return
        // Šokam per paslėptas stotis iki artimiausios matomos
        var to = from + delta
        while (to in list.indices && list[to] in _hidden.value) to += delta
        if (to !in list.indices) return
        list.removeAt(from)
        list.add(to, id)
        saveFavorites(list)
    }

    private fun saveFavorites(list: List<String>) {
        _favorites.value = list
        prefs.edit().putString(KEY_FAVORITES, list.joinToString(",")).apply()
    }

    private fun loadFavorites(): List<String> {
        val saved = prefs.getString(KEY_FAVORITES, null)
            ?: return listOf("m1", "lietus", "laluna", "zip_fm", "lrt_radijas") // pradinis rinkinys
        return saved.split(",").filter { it.isNotBlank() }
    }

    // ---------- Vartotojo stotys ----------

    fun addCustom(name: String, url: String) {
        val id = "custom_" + System.currentTimeMillis()
        val list = _custom.value + CustomStation(id, name.trim(), url.trim())
        saveCustom(list)
        toggleFavorite(id)
    }

    fun deleteCustom(id: String) {
        saveCustom(_custom.value.filterNot { it.id == id })
        if (isFavorite(id)) toggleFavorite(id)
        setOverride(id, null)
    }

    private fun saveCustom(list: List<CustomStation>) {
        _custom.value = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url)) }
        prefs.edit().putString(KEY_CUSTOM, arr.toString()).apply()
    }

    private fun loadCustom(): List<CustomStation> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_CUSTOM, "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            CustomStation(o.getString("id"), o.getString("name"), o.getString("url"))
        }
    }.getOrDefault(emptyList())

    // ---------- Rankiniai adresų pakeitimai ----------

    fun overrideFor(id: String): String? = _overrides.value[id]

    fun setOverride(id: String, url: String?) {
        val map = _overrides.value.toMutableMap()
        if (url.isNullOrBlank()) map.remove(id) else map[id] = url.trim()
        _overrides.value = map
        prefs.edit().putString(KEY_OVERRIDES, JSONObject(map.toMap()).toString()).apply()
    }

    private fun loadOverrides(): Map<String, String> = runCatching {
        val o = JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    // ---------- Radio Browser ----------

    fun refreshInBackground(force: Boolean = false) {
        scope.launch { refreshFromRadioBrowser(force) }
    }

    /** Atnaujina adresus ir logotipus. Grąžina true, jei duomenys yra (švieži arba ką tik gauti). */
    suspend fun refreshFromRadioBrowser(force: Boolean = false): Boolean = refreshMutex.withLock {
        val age = System.currentTimeMillis() - prefs.getLong(KEY_RB_TIME, 0)
        if (!force && _rb.value.isNotEmpty() && age < RB_MAX_AGE_MS) return@withLock true
        _refreshing.value = true
        try {
            val list = RadioBrowser.fetchLithuanian()
            val map = BuiltInStations.all
                .filter { it.aliases.isNotEmpty() }
                .mapNotNull { d -> RadioBrowser.match(d.aliases, list)?.let { d.id to it } }
                .toMap()
            if (map.isNotEmpty()) saveRb(map)
            map.isNotEmpty()
        } catch (e: Exception) {
            false
        } finally {
            _refreshing.value = false
        }
    }

    private fun saveRb(map: Map<String, RadioBrowser.Match>) {
        _rb.value = map
        val root = JSONObject()
        map.forEach { (id, m) ->
            root.put(id, JSONObject().put("urls", JSONArray(m.urls)).put("logo", m.logo ?: ""))
        }
        prefs.edit()
            .putString(KEY_RB, root.toString())
            .putLong(KEY_RB_TIME, System.currentTimeMillis())
            .apply()
    }

    private fun loadRb(): Map<String, RadioBrowser.Match> = runCatching {
        val root = JSONObject(prefs.getString(KEY_RB, "{}") ?: "{}")
        root.keys().asSequence().associateWith { id ->
            val o = root.getJSONObject(id)
            val arr = o.getJSONArray("urls")
            RadioBrowser.Match(
                urls = (0 until arr.length()).map { arr.getString(it) },
                logo = o.optString("logo").takeIf { it.startsWith("http") },
            )
        }
    }.getOrDefault(emptyMap())

    // ---------- Paskutinė stotis ----------

    fun lastStationId(): String? = prefs.getString(KEY_LAST, null)

    fun setLastStation(id: String) {
        prefs.edit().putString(KEY_LAST, id).apply()
    }

    private companion object {
        const val KEY_FAVORITES = "favorites"
        const val KEY_CUSTOM = "custom"
        const val KEY_OVERRIDES = "overrides"
        const val KEY_RB = "rb_cache"
        const val KEY_RB_TIME = "rb_time"
        const val KEY_LAST = "last_station"
        const val KEY_HIDDEN = "hidden"
        const val ASSET_LOGO_PREFIX = "file:///android_asset/logos/"
        const val RB_MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000
    }
}
