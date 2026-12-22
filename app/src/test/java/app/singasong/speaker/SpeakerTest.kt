package app.singasong.speaker

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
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
import org.robolectric.shadow.api.Shadow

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

    @Test fun notificationNamesTheSpeakerOnlyOnceConnected() {
        val service = shadowOf(startService().get())
        fun title() = service.lastForegroundNotification.extras.getString("android.title")
        assertEquals("Looking for your speaker", title())
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        assertEquals("On for JBL Xtreme 3", title())
    }

    @Test fun turningBluetoothOffStops() {
        val service = startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        playerOpens(7)
        broadcast(
            Intent(BluetoothAdapter.ACTION_STATE_CHANGED)
                .putExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.STATE_TURNING_OFF),
        )
        assertEquals(TuningStatus.SpeakerNotConnected, status)
        assertNull(app.connectedSpeaker.value)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test fun otherConnectedSpeakerTakesOverWhenOneDisconnects() {
        val proxy = connectBoth()
        val service = startService()
        shadowOf(Looper.getMainLooper()).idle()
        playerOpens(7)
        shadowOf(proxy).removeDevice(device(XTREME))
        audioConnection(XTREME, BluetoothProfile.STATE_DISCONNECTED)
        assertEquals(STRANGER, app.connectedSpeaker.value)
        assertEquals(TuningStatus.Active(setOf("com.example.music")), status)
        assertFalse(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test fun removingTheConnectedSpeakerStops() {
        val service = startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        app.store.removeSpeaker(XTREME)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(TuningStatus.SpeakerNotConnected, status)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test fun startingTwiceThenStoppingLeavesNoBluetoothConnectionOpen() {
        connectBoth()
        val service = startService()
        service.startCommand(0, 2)
        shadowOf(Looper.getMainLooper()).idle()
        service.destroy()
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        assertFalse(shadowOf(adapter).hasActiveProfileProxy(BluetoothProfile.A2DP))
    }

    @Test fun onlyAKnownOtherOutputCountsAsElsewhere() {
        assertFalse(isElsewhere(emptyList(), XTREME))
        assertFalse(isElsewhere(listOf(Output(true, XTREME)), XTREME))
        assertFalse(isElsewhere(listOf(Output(true, "XX:XX:XX:XX:44:55")), XTREME))
        assertFalse(isElsewhere(listOf(Output(true, "")), XTREME))
        assertTrue(isElsewhere(listOf(Output(true, STRANGER)), XTREME))
        assertTrue(isElsewhere(listOf(Output(false, "")), XTREME))
    }

    private fun connectBoth(): BluetoothA2dp {
        app.store.addSpeaker(Product.OTHER, STRANGER)
        val proxy = Shadow.newInstanceOf(BluetoothA2dp::class.java)
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter)
            .setProfileProxy(BluetoothProfile.A2DP, proxy)
        shadowOf(proxy).addDevice(device(XTREME), BluetoothProfile.STATE_CONNECTED)
        shadowOf(proxy).addDevice(device(STRANGER), BluetoothProfile.STATE_CONNECTED)
        return proxy
    }

    @Test fun choosingAnotherConnectedSpeakerSwitchesToIt() {
        val proxy = Shadow.newInstanceOf(BluetoothA2dp::class.java)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setProfileProxy(BluetoothProfile.A2DP, proxy)
        shadowOf(proxy).addDevice(device(XTREME), BluetoothProfile.STATE_CONNECTED)
        shadowOf(proxy).addDevice(device(STRANGER), BluetoothProfile.STATE_CONNECTED)
        val service = startService()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(XTREME, app.connectedSpeaker.value)
        app.store.addSpeaker(Product.OTHER, STRANGER)
        service.get().onStartCommand(Intent().putExtra(TuningService.EXTRA_ADDRESS, STRANGER), 0, 2)
        assertEquals(STRANGER, app.connectedSpeaker.value)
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

    @Test fun playerLeftOpenIsTunedAgainWhenTheSpeakerReturns() {
        val first = startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        playerOpens(7)
        audioConnection(XTREME, BluetoothProfile.STATE_DISCONNECTED)
        first.destroy()
        startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        assertEquals(TuningStatus.Active(setOf("com.example.music")), status)
    }

    @Test fun playerOpenedBeforeTheSpeakerIsTunedOnceItConnects() {
        playerOpens(7)
        startService()
        audioConnection(XTREME, BluetoothProfile.STATE_CONNECTED)
        assertEquals(TuningStatus.Active(setOf("com.example.music")), status)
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
