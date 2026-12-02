package lt.radijas.app.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Ką leidžia telefono garso sistema. */
data class EqInfo(
    /** Juostų centriniai dažniai, Hz. */
    val bandsHz: List<Int>,
    /** Juostos lygio ribos, milibelais (pvz. -1500..1500 = ±15 dB). */
    val minMb: Int,
    val maxMb: Int,
    val presets: List<String>,
    val bassSupported: Boolean,
)

data class EqSettings(
    val enabled: Boolean = false,
    /** Išankstinis nustatymas; -1 – savas. */
    val preset: Int = -1,
    val levelsMb: List<Int> = emptyList(),
    /** Žemųjų dažnių stiprinimas 0..1000. */
    val bass: Int = 0,
)

/**
 * Ekvalaizeris ir žemųjų dažnių stiprintuvas (Android audiofx), prijungti prie grotuvo garso sesijos.
 * Nustatymai išsaugomi ir pritaikomi kiekvieną kartą paleidus grotuvą.
 * Visi kvietimai – iš pagrindinės gijos.
 */
class AudioEffects(context: Context) {

    private val prefs = context.getSharedPreferences("equalizer", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<EqSettings> = _settings

    private val _info = MutableStateFlow<EqInfo?>(null)
    val info: StateFlow<EqInfo?> = _info

    private var eq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var sessionId = 0

    fun attach(audioSessionId: Int) {
        if (audioSessionId == sessionId && eq != null) return
        release()
        if (audioSessionId <= 0) return
        sessionId = audioSessionId
        eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            ?.takeIf { runCatching { it.strengthSupported }.getOrDefault(false) }
        eq?.let { e ->
            runCatching {
                val range = e.bandLevelRange
                val bands = e.numberOfBands.toInt()
                _info.value = EqInfo(
                    bandsHz = (0 until bands).map { e.getCenterFreq(it.toShort()) / 1000 },
                    minMb = range[0].toInt(),
                    maxMb = range[1].toInt(),
                    presets = (0 until e.numberOfPresets.toInt()).map { translate(e.getPresetName(it.toShort())) },
                    bassSupported = bassBoost != null,
                )
                // Pirmą kartą – lygiai iš „Normal“ (plokščio) nustatymo
                if (_settings.value.levelsMb.size != bands) {
                    update(_settings.value.copy(levelsMb = (0 until bands).map { e.getBandLevel(it.toShort()).toInt() }))
                }
            }
        }
        apply()
    }

    fun release() {
        runCatching { eq?.release() }
        runCatching { bassBoost?.release() }
        eq = null
        bassBoost = null
        sessionId = 0
    }

    fun setEnabled(enabled: Boolean) {
        update(_settings.value.copy(enabled = enabled))
        apply()
    }

    fun selectPreset(index: Int) {
        val e = eq
        var levels = _settings.value.levelsMb
        if (e != null && index in 0 until e.numberOfPresets) {
            runCatching {
                e.usePreset(index.toShort())
                levels = (0 until e.numberOfBands.toInt()).map { e.getBandLevel(it.toShort()).toInt() }
            }
        }
        update(_settings.value.copy(preset = index, levelsMb = levels, enabled = true))
        apply()
    }

    fun setBandLevel(band: Int, levelMb: Int) {
        val levels = _settings.value.levelsMb.toMutableList()
        if (band !in levels.indices) return
        levels[band] = levelMb
        update(_settings.value.copy(preset = -1, levelsMb = levels, enabled = true))
        runCatching { eq?.setBandLevel(band.toShort(), levelMb.toShort()) }
        runCatching { eq?.enabled = true }
    }

    fun setBass(strength: Int) {
        update(_settings.value.copy(bass = strength.coerceIn(0, 1000), enabled = true))
        applyBass()
    }

    fun reset() {
        val bands = _info.value?.bandsHz?.size ?: 0
        update(EqSettings(enabled = _settings.value.enabled, preset = -1, levelsMb = List(bands) { 0 }, bass = 0))
        apply()
    }

    private fun apply() {
        val s = _settings.value
        eq?.let { e ->
            runCatching {
                if (s.preset in 0 until e.numberOfPresets) {
                    e.usePreset(s.preset.toShort())
                } else {
                    s.levelsMb.forEachIndexed { i, level ->
                        if (i < e.numberOfBands) e.setBandLevel(i.toShort(), level.toShort())
                    }
                }
                e.enabled = s.enabled
            }
        }
        applyBass()
    }

    private fun applyBass() {
        val s = _settings.value
        bassBoost?.let { b ->
            runCatching {
                if (s.bass > 0) b.setStrength(s.bass.toShort())
                b.enabled = s.enabled && s.bass > 0
            }
        }
    }

    private fun update(s: EqSettings) {
        _settings.value = s
        val json = JSONObject()
            .put("enabled", s.enabled)
            .put("preset", s.preset)
            .put("levels", JSONArray(s.levelsMb))
            .put("bass", s.bass)
        prefs.edit().putString("settings", json.toString()).apply()
    }

    private fun load(): EqSettings = runCatching {
        val o = JSONObject(prefs.getString("settings", null) ?: return EqSettings())
        val arr = o.getJSONArray("levels")
        EqSettings(
            enabled = o.optBoolean("enabled"),
            preset = o.optInt("preset", -1),
            levelsMb = (0 until arr.length()).map { arr.getInt(it) },
            bass = o.optInt("bass"),
        )
    }.getOrDefault(EqSettings())

    private fun translate(name: String): String = when (name.lowercase()) {
        "normal" -> "Įprastas"
        "classical" -> "Klasika"
        "dance" -> "Šokių"
        "flat" -> "Plokščias"
        "folk" -> "Liaudies"
        "heavy metal" -> "Sunkusis metalas"
        "hip hop" -> "Hiphopas"
        "jazz" -> "Džiazas"
        "pop" -> "Pop"
        "rock" -> "Rokas"
        else -> name
    }
}
