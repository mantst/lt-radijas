package lt.radijas.app

import android.app.Application
import lt.radijas.app.data.StationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import lt.radijas.app.playback.AudioEffects
import lt.radijas.app.widget.updateRadioWidgets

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

        // Pasikeitus mėgstamoms ar paslėptoms stotims – atnaujinamas valdiklis
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(repository.favorites, repository.hidden) { _, _ -> }.drop(1).collect {
                updateRadioWidgets(this@RadioApp)
            }
        }
    }
}
