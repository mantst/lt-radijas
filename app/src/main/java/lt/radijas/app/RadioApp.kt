package lt.radijas.app

import android.app.Application
import lt.radijas.app.data.StationRepository

class RadioApp : Application() {

    lateinit var repository: StationRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = StationRepository(this)
        // Kas 3 dienas atnaujinami stočių adresai ir logotipai iš Radio Browser
        repository.refreshInBackground()
    }
}
