package app.singasong

import android.app.Application
import app.singasong.audio.DynamicsEffect
import app.singasong.audio.SessionManager
import app.singasong.data.ProfileStore
import java.io.File

/** Holds the two objects that the screens and the background service share. */
open class SingApp : Application() {
    val store by lazy { ProfileStore(File(filesDir, "speakers.json")) }
    open val sessions by lazy { SessionManager(::DynamicsEffect) }
}
