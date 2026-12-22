package app.singasong

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.data.Product
import app.singasong.tuning.Tuning
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val XTREME = "00:11:22:33:44:55"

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
        app.store.addSpeaker(Product.XTREME_3, XTREME)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Allow Bluetooth").assertIsDisplayed()
        }
    }

    @Test fun anotherSpeakersTuningIsNotClaimed() {
        shadowOf(app).grantPermissions(BLUETOOTH_CONNECT)
        app.store.addSpeaker(Product.XTREME_3, XTREME)
        app.sessions.start(Tuning())
        app.sessions.open(7, "Spotify")
        app.connectedSpeaker.value = "66:77:88:99:AA:BB"
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Connect your speaker to start tuning.").assertIsDisplayed()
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
            compose.onNodeWithText("Turn on Bluetooth to see your speaker.").performScrollTo().assertIsDisplayed()
            adapter.setState(BluetoothAdapter.STATE_ON)
            app.sendBroadcast(Intent(BluetoothAdapter.ACTION_STATE_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            compose.onNodeWithText("Pair your speaker in Android's Bluetooth settings first.")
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
            compose.onNodeWithText("Link JBL Xtreme 3").performScrollTo().performClick()
            compose.onNodeWithText("Connect your speaker to start tuning.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Bass").performScrollTo()
                .performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
            compose.waitForIdle()
        }
        assertEquals(4f, app.store.data.value.speakers.single().activeProfile.tuning.tone.bass, 0.001f)
    }
}
