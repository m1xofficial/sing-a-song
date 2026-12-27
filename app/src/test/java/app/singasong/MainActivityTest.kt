package app.singasong

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.speaker.BluetoothOutput
import app.singasong.speaker.TuningService
import app.singasong.tuning.Tuning
import app.singasong.tuning.curve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val XTREME = "00:11:22:33:44:55"
private const val SONY = "66:77:88:99:AA:BB"

@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class MainActivityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    @Test fun asksForBluetoothWhenNotAllowed() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Allow Bluetooth").assertIsDisplayed()
        }
    }

    @Test fun losingPermissionLaterReturnsToTheExplanation() {
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Allow Bluetooth").assertIsDisplayed()
        }
    }

    @Test fun anotherSpeakersTuningIsNotClaimed() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        app.sessions.start(Tuning())
        app.sessions.open(7, "Spotify")
        app.connectedSpeaker.value = "66:77:88:99:AA:BB"
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Connect your device to start tuning.").assertIsDisplayed()
            app.connectedSpeaker.value = XTREME
            compose.waitForIdle()
            compose.onNodeWithText("Tuning Spotify").assertIsDisplayed()
        }
    }

    @Test fun turningBluetoothOnUpdatesTheOpenScreen() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        val adapter = shadowOf(app.getSystemService(BluetoothManager::class.java).adapter)
        adapter.setState(BluetoothAdapter.STATE_OFF)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Turn on Bluetooth to see your devices.").performScrollTo().assertIsDisplayed()
            adapter.setState(BluetoothAdapter.STATE_ON)
            app.sendBroadcast(Intent(BluetoothAdapter.ACTION_STATE_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            compose.onNodeWithText("Pair your speaker or headphones in Android's Bluetooth settings first.")
                .performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun linkingThenTuningIsSaved() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        val device = adapter.getRemoteDevice(XTREME)
        shadowOf(device).setName("JBL Xtreme 3")
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        shadowOf(adapter).setBondedDevices(setOf(device))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("JBL Xtreme 3").performScrollTo().performClick()
            compose.onNodeWithText("Connect your device to start tuning.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Bass").performScrollTo()
                .performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
            compose.waitForIdle()
        }
        assertEquals(4f, app.store.data.value.speakers.single().activeProfile.tuning.tone.bass, 0.001f)
    }

    @Test fun listsAudioDevicesOfAnyBrandButNotOtherThings() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        fun device(last: Int, name: String, type: Int?) = adapter.getRemoteDevice("00:11:22:33:44:0$last").also {
            shadowOf(it).setName(name)
            if (type != null) shadowOf(it).setBluetoothClass(bluetoothClass(type))
        }
        shadowOf(adapter).setBondedDevices(
            setOf(
                device(1, "Sony WH-1000XM5", BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES),
                device(2, "Car", BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO),
                device(3, "Mystery box", null),
                device(4, "Keyboard", BluetoothClass.Device.PERIPHERAL_KEYBOARD),
                device(5, "Watch", BluetoothClass.Device.WEARABLE_WRIST_WATCH),
                device(6, "Laptop", BluetoothClass.Device.COMPUTER_LAPTOP),
            ),
        )
        ActivityScenario.launch(MainActivity::class.java).use {
            listOf("Car", "Mystery box", "Sony WH-1000XM5").forEach { compose.onNodeWithText(it).assertExists() }
            listOf("Keyboard", "Watch", "Laptop").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
            compose.onNodeWithText("Sony WH-1000XM5").performScrollTo().performClick()
        }
        assertEquals("Sony WH-1000XM5", app.store.data.value.speakers.single().name)
    }

    /** Pairs both devices with the phone and connects [connected]. */
    private fun phoneWith(vararg connected: String) {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        shadowOf(adapter).setBondedDevices(
            mapOf(XTREME to "JBL Xtreme 3", SONY to "Sony WH-1000XM5").map { (address, name) ->
                adapter.getRemoteDevice(address).also { shadowOf(it).setName(name) }
            }.toSet(),
        )
        app.outputs = connected.map { BluetoothOutput("XX:XX:XX:XX:" + it.takeLast(5), "") }
    }

    private fun startedFor() =
        shadowOf(app).nextStartedService?.getStringExtra(TuningService.EXTRA_ADDRESS)

    @Test fun opensOnTheSavedDeviceThatIsConnected() {
        phoneWith(SONY)
        app.store.addSpeaker("Sony WH-1000XM5", SONY)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Sony WH-1000XM5").assertIsDisplayed()
            assertEquals(SONY, startedFor())
        }
    }

    @Test fun checksAgainWhenTheOwnerComesBack() {
        phoneWith()
        app.store.addSpeaker("Sony WH-1000XM5", SONY)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("JBL Xtreme 3").assertIsDisplayed()
            assertEquals(null, startedFor())
            it.moveToState(Lifecycle.State.CREATED)
            phoneWith(SONY)
            it.moveToState(Lifecycle.State.RESUMED)
            compose.onNodeWithText("Sony WH-1000XM5").assertIsDisplayed()
        }
    }

    @Test fun staysOnTheChosenDeviceWhenTheScreenTurns() {
        phoneWith(SONY)
        app.store.addSpeaker("Sony WH-1000XM5", SONY)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            app.store.selectSpeaker(XTREME)
            it.recreate()
            compose.onNodeWithText("JBL Xtreme 3").assertIsDisplayed()
        }
    }

    @Test fun offersANewDeviceThatIsConnected() {
        phoneWith(SONY)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Sony WH-1000XM5 is connected").assertIsDisplayed()
            assertEquals(1, app.store.data.value.speakers.size)
            compose.onNodeWithText("Tune it").performClick()
            compose.onNodeWithText("Sony WH-1000XM5").assertIsDisplayed()
            compose.onNodeWithText("Tune it").assertDoesNotExist()
            assertEquals(SONY, startedFor())
        }
    }

    @Test fun firstLaunchShowsWhatIsConnected() {
        phoneWith(SONY)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Connected now", substring = true).assertExists()
        }
    }

    private fun bluetoothClass(type: Int): BluetoothClass =
        BluetoothClass::class.java.getDeclaredConstructor(Int::class.java).apply { isAccessible = true }.newInstance(type)

    private fun center(label: String) =
        compose.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot.center

    private fun openTuning(test: () -> Unit) {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        app.store.addSpeaker("JBL Xtreme 3", XTREME)
        ActivityScenario.launch(MainActivity::class.java).use { test() }
    }

    private val savedTuning get() = app.store.data.value.speakers.single().activeProfile.tuning

    /** Drags a band and a tone slider with two fingers, noting the saved values after every step. */
    private fun dragTogether(tone: String, steps: Int, bandStep: Float, toneStep: Float): List<Tuning> {
        val band = center("1000 hertz")
        val slider = center(tone)
        val seen = mutableListOf<Tuning>()
        compose.onRoot().performTouchInput {
            down(0, band)
            down(1, slider)
        }
        repeat(steps) { step ->
            compose.onRoot().performTouchInput {
                updatePointerTo(0, band - Offset(0f, bandStep * (step + 1)))
                updatePointerTo(1, slider + Offset(toneStep * (step + 1), 0f))
                move()
            }
            seen += savedTuning
        }
        compose.onRoot().performTouchInput {
            up(0)
            up(1)
        }
        return seen
    }

    @Config(qualifiers = "w400dp-h1000dp")
    @Test fun movingABandAndVocalsTogetherNeverJumpsBack() = openTuning {
        // Big steps, so that both change in the same moment.
        val seen = dragTogether("Vocals", steps = 6, bandStep = 14f, toneStep = 14f)
        val bands = seen.map { it.curve()[5] }
        val vocals = seen.map { it.tone.vocals }
        assertTrue("bands $bands vocals $vocals", bands == bands.sorted() && vocals == vocals.sorted())
        assertTrue("bands $bands vocals $vocals", bands.last() >= 4f && vocals.last() >= 3f)
    }

    @Config(qualifiers = "w400dp-h1000dp")
    @Test fun movingABandThenVocalsKeepsBoth() = openTuning {
        val band = center("1000 hertz")
        val vocals = center("Vocals")
        compose.onRoot().performTouchInput {
            swipe(band, band - Offset(0f, 80f))
            swipe(vocals, vocals + Offset(80f, 0f))
        }
        compose.waitForIdle()
        assertTrue("band ${savedTuning.curve()[5]}", savedTuning.curve()[5] >= 4f)
        assertTrue("vocals ${savedTuning.tone.vocals}", savedTuning.tone.vocals >= 3f)
    }
}
