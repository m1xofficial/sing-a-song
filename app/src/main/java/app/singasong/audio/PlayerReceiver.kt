package app.singasong.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import androidx.core.content.ContextCompat
import app.singasong.R

/**
 * Notes which music players are open. Most announce themselves only once, when they open, so this
 * listens for as long as the app is alive, whether or not the speaker is connected.
 */
class PlayerReceiver(private val sessions: SessionManager) : BroadcastReceiver() {
    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        // Exported because music players are other apps.
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val session = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION ->
                sessions.open(session, playerName(context, intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)))
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> sessions.close(session)
        }
    }

    private fun playerName(context: Context, packageName: String?): String {
        if (packageName == null) return context.getString(R.string.unknown_player)
        val packages = context.packageManager
        return try {
            packages.getApplicationInfo(packageName, 0).loadLabel(packages).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
