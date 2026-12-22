package app.singasong.speaker

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.TestApp
import app.singasong.audio.TuningStatus
import app.singasong.data.Product
import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import app.singasong.tuning.curve
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

private const val XTREME = "00:11:22:33:44:55"
private const val STRANGER = "66:77:88:99:AA:BB"

@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class SpeakerTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val status get() = app.sessions.status.value

    @Before fun setUp() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        app.store.addSpeaker(Product.XTREME_3, XTREME)
    }

    private fun device(address: String): BluetoothDevice =
        app.getSystemService(BluetoothManager::class.java).adapter.getRemoteDevice(address)

    private fun receiveConnect(address: String) = SpeakerReceiver().onReceive(
        app,
        Intent(BluetoothDevice.ACTION_ACL_CONNECTED).putExtra(BluetoothDevice.EXTRA_DEVICE, device(address)),
    )

    private fun startService(): ServiceController<TuningService> {
        val intent = Intent(app, TuningService::class.java).putExtra(TuningService.EXTRA_ADDRESS, XTREME)
        return Robolectric.buildService(TuningService::class.java, intent).create().startCommand(0, 1)
    }

    private fun audioConnection(address: String, state: Int) = broadcast(
        Intent(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            .putExtra(BluetoothDevice.EXTRA_DEVICE, device(address))
            .putExtra(BluetoothProfile.EXTRA_STATE, state),
    )

    private fun playerOpens(session: Int) = broadcast(
        Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, "com.example.music"),
    )

    private fun broadcast(intent: Intent) {
        app.sendBroadcast(intent)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun savedSpeakerStartsService() {
        receiveConnect(XTREME)
        assertEquals(TuningService::class.java.name, shadowOf(app).nextStartedService.component?.className)
    }

    @Test fun unknownDeviceDoesNothing() {
        receiveConnect(STRANGER)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun missingPermissionDoesNothing() {
        shadowOf(app).denyPermissions(BLUETOOTH_CONNECT)
        receiveConnect(XTREME)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun showsNotificationNamingTheSpeaker() {
        val notification = shadowOf(startService().get()).lastForegroundNotification
        assertEquals("On for JBL Xtreme 3", notification.extras.getString("android.title"))
    }

    @Test fun playerIsTunedOnceSpeakerPlaysAudio() {
        startService()
        assertEquals(TuningStatus.SpeakerNotConnected, status)
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        assertEquals(TuningStatus.WaitingForPlayer, status)
        playerOpens(7)
        assertEquals(TuningStatus.Active(setOf("com.example.music")), status)
    }

    @Test fun connectingSelectsThatSpeaker() {
        app.store.addSpeaker(Product.OTHER, STRANGER)
        startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        assertEquals(XTREME, app.store.data.value.selected)
    }

    @Test fun profileChangeReachesSessions() {
        startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        playerOpens(7)
        val outdoors = Tuning(tone = Tone(bass = 6f))
        app.store.addProfile(XTREME, "Outdoors", outdoors)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(outdoors.curve(), app.effects.single().curve)
    }

    @Test fun disconnectStops() {
        val service = startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        playerOpens(7)
        audioConnection(XTREME, BluetoothProfile.STATE_DISCONNECTED)
        assertEquals(TuningStatus.SpeakerNotConnected, status)
        assertTrue(app.effects.single().released)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test fun otherDeviceDisconnectingKeepsTuning() {
        startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        audioConnection(STRANGER, BluetoothProfile.STATE_DISCONNECTED)
        assertEquals(TuningStatus.WaitingForPlayer, status)
    }

    @Test fun stopsWhenAudioNeverConnects() {
        val service = startService()
        assertFalse(shadowOf(service.get()).isStoppedBySelf)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(31))
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }
}
