# LT Radijas – Android programėlė

Lietuviškų radijo stočių grotuvas **be įkyrios reklamos**. Jame nėra reklamų, sekimo ir registracijos, tik radijas.

## Funkcijos
- **26 lietuviškos stotys su logotipais:** LRT Radijas, LRT Klasika, LRT Opus, M-1, M-1 Plius, M-1 Dance, Lietus, Laluna, Power Hit Radio, Radiocentras, Radio R, ZIP FM, Relax FM, Gold FM, Kelyje, European Hit Radio, Easy FM, Rock FM, Žinių radijas, Radio 3 (buv. Extra FM), Geras FM, Jazz FM, Pūkas, Pūkas-2, Start FM, Marijos radijas.
- **Garso ekvalaizeris** su išankstiniais nustatymais (Pop, Rokas, Džiazas, Klasika ir kt.), atskiromis dažnių juostomis ir žemųjų dažnių (bass) stiprinimu.
- **Valdiklis pradiniame ekrane:** rodo grojančią stotį, turi ⏯ mygtuką ir mėgstamų stočių logotipus, todėl stotį galima paleisti neatidarius programėlės.
- **Grojimas fone ir užrakinus telefoną.** Valdymas pranešime, užrakinimo ekrane, ausinėmis ir per Bluetooth.
- **Android Auto:** mėgstamos ir visos stotys, paieška ir balso komandos.
- **Automatinis prisijungimas iš naujo.** Nutrūkus ryšiui (tunelyje, persijungiant tarp Wi-Fi ir mobiliojo ryšio), programėlė jungiasi iš naujo, o neveikiant vienam stoties adresui pereina prie atsarginio.
- **Mėgstamos stotys** su keičiama tvarka. ⏮ ⏭ perjungia tik mėgstamas.
- **Patogus horizontalus vaizdas** telefone, planšetėje ir automobilio multimedijoje.
- Grojančios dainos pavadinimas, miego laikmatis, paieška.
- Neveikiančią stotį galima paslėpti iš sąrašo.

## Atsisiuntimas
Naujausią APK rasite skiltyje **[Releases](../../releases/latest)**. Atsisiųskite `LT-Radijas.apk` ir įdiekite telefone. Telefonas paprašys leisti diegti iš šio šaltinio.

## Android Auto
Automobilio ekrane rodomi du sąrašai, „Mėgstamos“ ir „Visos stotys“. Galima ieškoti stoties ir naudoti balso komandą, pvz.: „Ok Google, paleisk Laluna per LT Radijas“.

Programėlė įdiegta ne iš Google Play, todėl Android Auto jos pagal nutylėjimą nerodo. Kaip tai įjungti (reikia padaryti vieną kartą):
1. Telefone atidarykite **Android Auto nustatymus**: *Nustatymai → Prijungti įrenginiai → Ryšio nuostatos → Android Auto*, arba Android Auto programėlę.
2. Slinkite į apačią ir **10 kartų paspauskite „Versija“**. Sutikite įjungti kūrėjo režimą.
3. Viršuje ⋮ → **Kūrėjo nustatymai** → pažymėkite **„Nežinomi šaltiniai“** (*Unknown sources*).
4. Grįžkite į Android Auto nustatymus → **Tvarkyti paleidimo priemonę** (*Customise launcher*) → įjunkite **LT Radijas**.
5. Prijunkite telefoną prie automobilio.

## Kaip surinkti APK
1. Išarchyvuokite projektą ir Android Studio pasirinkite **File → Open**, tada nurodykite aplanką `LietuviskasRadijas`.
2. Palaukite, kol baigsis Gradle sinchronizacija. Pirmą kartą ji gali užtrukti kelias minutes.
3. Telefoną galite prijungti USB laidu (su įjungtu „USB derinimu“) ir spausti ▶ **Run**.
   Kitas būdas: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**. Failą rasite čia: `app/build/outputs/apk/debug/app-debug.apk`.
4. Nusiųskite APK į telefoną ir įdiekite. Telefonas paprašys leisti diegti iš šio šaltinio.

Jei Android Studio pasiūlys atnaujinti Gradle ar bibliotekų versijas, galite sutikti.

## Jei radijas nutyla užrakinus telefoną
Xiaomi, Samsung, Huawei ir kai kurie kiti telefonai agresyviai stabdo programas fone.
Programėlėje atidarykite meniu ⋮ → **Neleisti sistemai stabdyti** ir prie „LT Radijas“ pasirinkite **Neoptimizuoti**.
Xiaomi telefonuose dar papildomai: *Nustatymai → Programos → LT Radijas → Akumuliatorius → Be apribojimų*.

## Struktūra
```
app/src/main/java/lt/radijas/app/
├── RadioApp.kt                 – programėlės pradžia
├── data/
│   ├── Station.kt              – stočių sąrašas (čia galima pridėti stočių)
│   ├── RadioBrowser.kt         – adresų ir logotipų paieška kataloge
│   └── StationRepository.kt    – mėgstamos, savos stotys, nustatymai
├── playback/
│   ├── PlaybackService.kt      – grojimas fone, prisijungimas iš naujo, laikmatis
│   ├── RadioPlayer.kt          – ⏮ ⏭ ir grįžimas į eterį po pauzės
│   ├── PlaylistResolver.kt     – .pls / .m3u nuorodų atpažinimas
│   └── PlaybackState.kt
└── ui/                         – ekranai (Jetpack Compose)
```
