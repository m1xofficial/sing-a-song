package app.singasong

import android.app.Application
import android.media.AudioManager
import app.singasong.audio.DynamicsEffect
import app.singasong.audio.PlayerReceiver
import app.singasong.audio.SessionManager
import app.singasong.data.ProfileStore
import app.singasong.speaker.BluetoothOutput
import app.singasong.speaker.bluetoothOutputs
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

/** Holds the two objects that the screens and the background service share. */
open class SingApp : Application() {
    val store by lazy { ProfileStore(File(filesDir, "speakers.json")) }

    /** Address of the saved speaker now receiving sound from this phone, if any. */
    val connectedSpeaker = MutableStateFlow<String?>(null)
    open val sessions by lazy { SessionManager(::DynamicsEffect) }

    open fun bluetoothOutputs(): List<BluetoothOutput> = getSystemService(AudioManager::class.java).bluetoothOutputs()

    override fun onCreate() {
        super.onCreate()
        PlayerReceiver(sessions).register(this)
    }
}
