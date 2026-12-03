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
 * [urls] – patikrinti srauto adresai (bandomi pirmi).
 * [aliases] – pavadinimai, pagal kuriuos Radio Browser kataloge ieškoma atsarginių adresų ir logotipo.
 *             Tuščias sąrašas – katalogu nesinaudojama (kai jame stoties nėra arba duomenys klaidingi).
 * [blockUrls] – katalogo adresai, kuriuose yra šios eilutės, ignoruojami (klaidingi įrašai kataloge).
 */
data class StationDef(
    val id: String,
    val name: String,
    val genre: String,
    val city: String = "",
    val urls: List<String> = emptyList(),
    val aliases: List<String> = listOf(name),
    val blockUrls: List<String> = emptyList(),
)

/** Vartotojo pridėta stotis. */
data class CustomStation(val id: String, val name: String, val url: String)

/**
 * Adresai patikrinti 2026-12-01: kiekvienas atidarytas ir patikrintas, kad
 * transliuoja būtent tą stotį (pagal icy-name antraštę).
 */
object BuiltInStations {
    val all: List<StationDef> = listOf(
        StationDef(
            "lrt_radijas", "LRT Radijas", "Žinios, kultūra", "Vilnius",
            urls = listOf("https://stream-live.lrt.lt/radijas/master.m3u8"),
            aliases = listOf("LRT Radijas", "LRT Radio", "Lietuvos Radijas", "Lietuvos Radijas 1"),
        ),
        StationDef(
            "lrt_klasika", "LRT Klasika", "Klasika", "Vilnius",
            urls = listOf("https://stream-live.lrt.lt/klasika/master.m3u8"),
            aliases = listOf("LRT Klasika", "Lietuvos Radijas 2"),
        ),
        StationDef(
            "lrt_opus", "LRT Opus", "Alternatyva", "Vilnius",
            urls = listOf("https://stream-live.lrt.lt/opus/master.m3u8"),
            aliases = listOf("LRT Opus"),
        ),
        StationDef(
            "m1", "M-1", "Pop, hitai", "Vilnius",
            urls = listOf(
                "https://stream.m-1.fm/m1/mp3",
                "http://radio.m-1.fm/m1/mp3",
                "https://stream.m-1.fm/m1/aacp64",
            ),
            aliases = listOf("M-1", "M1", "M-1 Radio", "Radijo stotis M-1"),
            // Kataloge įrašas „m-1“ klaidingai rodo į Lietaus srautą
            blockUrls = listOf("/lietus"),
        ),
        StationDef(
            "m1_plius", "M-1 Plius", "Ramūs hitai", "Vilnius",
            urls = listOf("http://radio.m-1.fm/m1plius/mp3", "https://radio.m-1.fm/m1plius/aacp64"),
            aliases = listOf("M-1 Plius", "M1 Plius"),
        ),
        StationDef(
            "m1_dance", "M-1 Dance", "Šokių muzika", "Vilnius",
            urls = listOf("https://radio.m-1.fm/m-1dance/aac"),
            aliases = listOf("M-1 Dance", "M1 Dance"),
        ),
        StationDef(
            "lietus", "Lietus", "Lietuviška muzika", "Vilnius",
            urls = listOf("https://stream.m-1.fm/lietus/mp3", "http://radio.m-1.fm/lietus/mp3"),
            aliases = listOf("Lietus", "Radio Lietus", "Radijo stotis Lietus"),
        ),
        StationDef(
            "laluna", "Laluna", "Pop, hitai", "Klaipėda",
            urls = listOf(
                "http://radio.m-1.fm/laluna/mp3",
                "https://radio.m-1.fm/laluna/mp3",
                "http://radio.m-1.fm/laluna/high",
            ),
            aliases = listOf("Laluna", "Laluna FM", "Radio stotis Laluna", "Radijo stotis Laluna"),
        ),
        StationDef(
            "power_hit", "Power Hit Radio", "Hitai", "Vilnius",
            // Lietuviškas PHR – tas pats srautas, kurį groja powerhitradio.tv3.lt.
            // ice.leviracloud.eu yra estiškos Power Hit Radio serveris, todėl blokuojamas.
            urls = listOf(
                "https://stream.rcs.revma.com/f31w7e0fveuvv",
                "https://n02a-eu.rcs.revma.com/f31w7e0fveuvv",
                "https://ice2.powerhitradio.lt/PHR_AAC",
            ),
            aliases = listOf("Power Hit Radio LT", "PowerHitRadio Lithuania"),
            blockUrls = listOf("leviracloud"),
        ),
        StationDef(
            "radiocentras", "Radiocentras", "Pop", "Vilnius",
            // stream2.rc.lt HTTPS sertifikatas pasibaigęs – naudojamas stream1 arba http
            urls = listOf("https://stream1.rc.lt/rc128.mp3", "http://stream2.rc.lt/rc128.mp3", "http://stream1.rc.lt/rc128.mp3"),
            aliases = listOf("Radiocentras"),
            // Vienas katalogo įrašas „Radiocentras“ iš tikrųjų yra Rock FM
            blockUrls = listOf("rockfm", "https://stream2.rc.lt"),
        ),
        // Buvęs „Русское Радио Балтия“ (icy-name: RUSRADIOLT)
        StationDef(
            "radio_r", "Radio R", "Hitai rusų kalba", "Vilnius",
            urls = listOf("https://stream1.relaxfm.lt/rrb128.mp3"),
            aliases = listOf("Radio R"),
        ),
        StationDef(
            "zip_fm", "ZIP FM", "Pop, šokių", "Vilnius",
            // stream2.zipfm.lt HTTPS sertifikatas pasibaigęs – naudojamas stream1 arba http
            urls = listOf("https://stream1.zipfm.lt/zipfm128.mp3", "http://stream2.zipfm.lt/zipfm128.mp3", "http://stream1.zipfm.lt/zipfm128.mp3"),
            aliases = listOf("ZIP FM", "ZipFM"),
            blockUrls = listOf("https://stream2.zipfm.lt"),
        ),
        StationDef(
            "relax_fm", "Relax FM", "Atpalaiduojanti", "Vilnius",
            urls = listOf("https://stream1.relaxfm.lt/relaxfm128.mp3", "https://stream4.radijas.lt/relaxfm"),
            aliases = listOf("Relax FM", "RELAX FM Lietuva"),
        ),
        StationDef(
            "gold_fm", "Gold FM", "Auksiniai hitai", "Vilnius",
            urls = listOf("https://stream.goldfm.lt/goldfm.mp3"),
            aliases = listOf("Gold FM"),
        ),
        StationDef(
            "kelyje", "Kelyje", "Lietuviška estrada", "Kaunas",
            urls = listOf(
                "https://solid55.streamupsolutions.com/proxy/ugeiluxh/stream",
                "https://solid55.streamupsolutions.com/proxy/opcubjpd/stream",
            ),
            aliases = listOf("Kelyje", "Radijo stotis Kelyje"),
        ),
        StationDef(
            "european_hit", "European Hit Radio", "Europos hitai", "Vilnius",
            urls = listOf("https://stream.ehr.lt:8443/ehr"),
            aliases = listOf("European Hit Radio"),
        ),
        StationDef(
            "easy_fm", "Easy FM", "Lengva muzika", "Vilnius",
            urls = listOf("https://netradio.ziniur.lt/easyfm.mp3"),
            aliases = listOf("Easy FM"),
        ),
        // Buvęs „Classic Rock FM“ dabar transliuojamas kaip „Rock FM“
        StationDef(
            "classic_rock", "Rock FM", "Klasikinis rokas", "Vilnius",
            urls = listOf("https://stream1.rockfm.lt/crf128.mp3", "https://stream2.rockfm.lt/crf128.mp3"),
            aliases = emptyList(),
        ),
        StationDef(
            "ziniu", "Žinių radijas", "Žinios, pokalbiai", "Vilnius",
            urls = listOf("https://netradio.ziniur.lt/ziniur.mp3", "http://netradio.ziniur.lt/ziniur_64.mp3"),
            aliases = listOf("Žinių radijas"),
        ),
        // 2025 m. „TV3 grupė“ įsigijo „Extra FM“; dabar jos dažniais transliuojamas „Radio 3“
        StationDef(
            "extra_fm", "Radio 3 (buv. Extra FM)", "Hitai", "Vilnius",
            urls = listOf("https://n23-eu.rcs.revma.com/8cwskd80zxcwv"),
            aliases = emptyList(),
        ),
        StationDef(
            "geras_fm", "Geras FM", "90-ųjų šokių", "Vilnius",
            urls = listOf("http://stream.goldfm.lt/gerasfm.aac"),
            aliases = listOf("Geras FM"),
        ),
        StationDef(
            "jazz_fm", "Jazz FM", "Džiazas", "Vilnius",
            urls = listOf("https://wowzaott1.penki.lt/jazzfm/jazzfm.stream/playlist.m3u8"),
            aliases = listOf("Jazz FM"),
        ),
        StationDef(
            "pukas", "Pūkas", "Regioninis", "Kaunas",
            urls = listOf("http://212.95.45.82:8000/stream"),
            aliases = emptyList(),
        ),
        StationDef(
            "pukas2", "Pūkas-2", "Regioninis", "Kaunas",
            urls = listOf("http://217.20.120.23:8074/stream"),
            aliases = listOf("Pūkas-2", "Pukas 2"),
        ),
        StationDef(
            "start_fm", "Start FM", "Alternatyvus rokas", "Vilnius",
            urls = listOf("http://eteris.startfm.lt/startfm.mp3"),
            aliases = listOf("Start FM", "Start FM 94.2 MHz Vilnius"),
        ),
        StationDef(
            "marijos", "Marijos radijas", "Religinė", "Kaunas",
            urls = listOf("http://stream.marijosradijas.lt:8001/marijosradijas.mp3"),
            aliases = listOf("Marijos radijas"),
        ),
    )
}
