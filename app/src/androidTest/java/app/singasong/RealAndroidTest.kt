package app.singasong

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.singasong.audio.DynamicsEffect
import app.singasong.audio.SessionManager
import app.singasong.audio.TuningStatus
import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a phone or emulator: checks what simulated Android can't. */
@RunWith(AndroidJUnit4::class)
class RealAndroidTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun appOpens() {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity { activity -> check(!activity.isFinishing) } }
    }

    @Test fun realPlayerIsTuned() {
        val rate = 44_100
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(rate * 4)
            .build()
        track.write(ShortArray(rate * 2) { (it % 200 * 100).toShort() }, 0, rate * 2)
        track.play()
        instrumentation.runOnMainSync {
            DynamicsEffect(track.audioSessionId).release() // shows the real error, which SessionManager hides
            val manager = SessionManager(::DynamicsEffect)
            manager.start(Tuning(tone = Tone(vocals = 8f)))
            manager.open(track.audioSessionId, "test")
            assertEquals(TuningStatus.Active(setOf("test")), manager.status.value)
            manager.update(Tuning(tone = Tone(bass = 4f)))
            assertEquals(TuningStatus.Active(setOf("test")), manager.status.value)
            manager.stop()
        }
        track.release()
    }

    /** The speaker service is not running here: the app must notice players by itself. */
    @Test fun announcedPlayerIsRememberedUntilTheSpeakerConnects() {
        val app = instrumentation.targetContext.applicationContext as SingApp
        val session = app.getSystemService(AudioManager::class.java).generateAudioSessionId()
        app.sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
                .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, "com.example.music"),
        )
        Thread.sleep(5_000)
        instrumentation.runOnMainSync {
            app.sessions.start(Tuning(tone = Tone(bass = 4f)))
            assertEquals(TuningStatus.Active(setOf("com.example.music")), app.sessions.status.value)
            app.sessions.stop()
        }
    }
}
