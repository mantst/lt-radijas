package lt.radijas.app.data

/** Stotis, kurią mato vartotojo sąsaja ir grotuvas. */
data class Station(
    val id: String,
    val name: String,
    val genre: String,
    val city: String = "",
    val logoUrl: String? = null,
    /** Srauto adresai pagal prioritetą. Nutrūkus ryšiui, grotuvas bando kitą adresą. */
    val urls: List<String> = emptyList(),
    val isCustom: Boolean = false,
)

/**
 * Įtaisytos stoties aprašas.
 * [aliases] – pavadinimai, pagal kuriuos stotis randama Radio Browser kataloge.
 * [fallbackUrl] – atsarginis adresas, jei katalogas nepasiekiamas.
 */
data class StationDef(
    val id: String,
    val name: String,
    val genre: String,
    val city: String = "",
    val aliases: List<String> = listOf(name),
    val fallbackUrl: String? = null,
)

/** Vartotojo pridėta stotis. */
data class CustomStation(val id: String, val name: String, val url: String)

object BuiltInStations {
    val all: List<StationDef> = listOf(
        StationDef(
            "lrt_radijas", "LRT Radijas", "Žinios, kultūra", "Vilnius",
            listOf("LRT Radijas", "LRT Radio", "Lietuvos Radijas", "Lietuvos Radijas 1", "Lietuvos Radijas 1 (LRT)", "LR1"),
        ),
        StationDef(
            "lrt_klasika", "LRT Klasika", "Klasika", "Vilnius",
            listOf("LRT Klasika", "LRT Klasika (LR2)", "Lietuvos Radijas 2"),
        ),
        StationDef(
            "lrt_opus", "LRT Opus", "Alternatyva", "Vilnius",
            listOf("LRT Opus", "LRT OPUS (LR3)", "Opus 3"),
        ),
        StationDef(
            "m1", "M-1", "Pop, hitai", "Vilnius",
            listOf("M-1", "M1", "M-1 Radio", "Radijo stotis M-1"),
            "http://radio.m-1.fm/m1/mp3",
        ),
        StationDef(
            "m1_plius", "M-1 Plius", "Ramūs hitai", "Vilnius",
            listOf("M-1 Plius", "M1 Plius"),
            "http://radio.m-1.fm/m1plius/mp3",
        ),
        StationDef(
            "m1_dance", "M-1 Dance", "Šokių muzika", "Vilnius",
            listOf("M-1 Dance", "M1 Dance"),
            "http://radio.m-1.fm/m1dance/mp3",
        ),
        StationDef(
            "lietus", "Lietus", "Lietuviška muzika", "Vilnius",
            listOf("Lietus", "Radio Lietus", "Radijo stotis Lietus"),
            "http://radio.m-1.fm/lietus/mp3",
        ),
        StationDef(
            "laluna", "Laluna", "Pop, hitai", "Klaipėda",
            listOf("Laluna", "Laluna FM", "Radio stotis Laluna", "Radijo stotis Laluna", "Laluna Radijo 94.9 FM"),
            "http://radio.m-1.fm/laluna/mp3",
        ),
        StationDef(
            "power_hit", "Power Hit Radio", "Hitai", "Vilnius",
            listOf("Power Hit Radio", "Power Hit Radio Lietuva"),
        ),
        StationDef(
            "radiocentras", "Radiocentras", "Pop", "Vilnius",
            listOf("Radiocentras", "Radio Centras", "Radijo stotis Radiocentras"),
        ),
        StationDef(
            "zip_fm", "ZIP FM", "Pop, šokių", "Vilnius",
            listOf("ZIP FM", "ZipFM"),
        ),
        StationDef(
            "relax_fm", "Relax FM", "Atpalaiduojanti", "Vilnius",
            listOf("Relax FM", "Relax"),
        ),
        StationDef(
            "gold_fm", "Gold FM", "Auksiniai hitai", "Vilnius",
            listOf("Gold FM", "Gold"),
        ),
        StationDef(
            "kelyje", "Kelyje", "Lietuviška estrada", "Kaunas",
            listOf("Kelyje", "Radijo stotis Kelyje", "Kelyje FM"),
        ),
        StationDef(
            "european_hit", "European Hit Radio", "Europos hitai", "Vilnius",
            listOf("European Hit Radio", "EHR"),
        ),
        StationDef(
            "easy_fm", "Easy FM", "Lengva muzika", "Vilnius",
            listOf("Easy FM"),
        ),
        StationDef(
            "classic_rock", "Classic Rock FM", "Rokas", "Vilnius",
            listOf("Classic Rock FM", "Rock Classic FM", "Classic Rock"),
        ),
        StationDef(
            "ziniu", "Žinių radijas", "Žinios, pokalbiai", "Vilnius",
            listOf("Žinių radijas", "Ziniu Radijas"),
        ),
        StationDef(
            "extra_fm", "Extra FM", "Hitai", "Vilnius",
            listOf("Extra FM"),
        ),
        StationDef(
            "geras_fm", "Geras FM", "90-ųjų šokių", "Vilnius",
            listOf("Geras FM"),
        ),
        StationDef(
            "saules", "Saulės radijas", "Pop, hitai", "Šiauliai",
            listOf("Saulės radijas", "Saules Radijas LT", "Saulės Radijas FM", "Saulės Radijas FM 102.5"),
        ),
        StationDef(
            "jazz_fm", "Jazz FM", "Džiazas", "Vilnius",
            listOf("Jazz FM"),
        ),
        StationDef(
            "pukas", "Pūkas", "Regioninis", "Kaunas",
            listOf("Pūkas", "Pukas Radio", "Pūkas FM"),
        ),
        StationDef(
            "start_fm", "Start FM", "Alternatyvus rokas", "Vilnius",
            listOf("Start FM", "Start FM 94.2"),
        ),
        StationDef(
            "marijos", "Marijos radijas", "Religinė", "Kaunas",
            listOf("Marijos radijas", "Radio Maria Lithuania"),
        ),
    )
}
