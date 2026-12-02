package lt.radijas.app

import android.app.Application
import lt.radijas.app.data.StationRepository
import lt.radijas.app.playback.AudioEffects

class RadioApp : Application() {

    lateinit var repository: StationRepository
        private set
    lateinit var effects: AudioEffects
        private set

    override fun onCreate() {
        super.onCreate()
        repository = StationRepository(this)
        effects = AudioEffects(this)
        // Kas 3 dienas atnaujinami stočių adresai ir logotipai iš Radio Browser
        repository.refreshInBackground()
    }
}
