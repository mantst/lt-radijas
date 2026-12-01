# LT Radijas – Android programėlė

Lietuviškų radijo stočių grotuvas asmeniniam naudojimui.

## Funkcijos
- 25 stotys: LRT Radijas, LRT Klasika, LRT Opus, M-1, M-1 Plius, M-1 Dance, Lietus, **Laluna**, **Saulės radijas**, Power Hit Radio, Radiocentras, ZIP FM, Relax FM, Gold FM, Kelyje, European Hit Radio, Easy FM, Classic Rock FM, Žinių radijas, Extra FM, Geras FM, Jazz FM, Pūkas, Start FM, Marijos radijas.
- Grojimas fone ir užrakinus telefoną, valdymas pranešime, užrakinimo ekrane, ausinėmis ir per Bluetooth.
- ⏮ ⏭ perjungia **tik mėgstamas** stotis.
- Automatinis prisijungimas iš naujo: kai nutrūksta ryšys, programėlė bando jungtis vis retesniais intervalais (1 s → 30 s), o grįžus internetui jungiasi iš karto. Jei srautas „pakimba“, prisijungia iš naujo. Jei adresas neveikia, perjungia į atsarginį.
- Mėgstamų stočių sąrašas, kurio tvarką galima keisti (⇅ mygtukas).
- Dainos pavadinimas (jei stotis jį siunčia).
- Miego laikmatis, kurio pabaigoje garsas švelniai nutildomas.
- Paieška, galima pridėti savo stotį. Ilgai palaikius stotį, galima pakeisti jos srauto adresą.
- Stočių adresai ir logotipai automatiškai atnaujinami iš atviro katalogo radio-browser.info.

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
