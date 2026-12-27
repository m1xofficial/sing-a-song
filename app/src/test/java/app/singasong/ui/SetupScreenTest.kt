package app.singasong.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.data.PairedDevice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule val compose = createComposeRule()
    private var asked = 0
    private var linked: PairedDevice? = null

    private fun show(allowed: Boolean = true, devices: List<PairedDevice> = emptyList(), bluetooth: Bluetooth? = null) = compose.setContent {
        SetupScreen(
            bluetooth = bluetooth ?: if (allowed) Bluetooth.READY else Bluetooth.NOT_ALLOWED,
            devices = devices,
            onAllowBluetooth = { asked++ },
            onOpenBluetoothSettings = {},
            onAdd = { linked = it },
        )
    }

    @Test fun refusedPermissionOffersRetry() {
        show(allowed = false)
        compose.onNodeWithText("Allow Bluetooth").performScrollTo().performClick()
        assertEquals(1, asked)
    }

    @Test fun permanentRefusalPointsToAppSettings() {
        show(bluetooth = Bluetooth.REFUSED)
        compose.onNodeWithText("Open app settings").performScrollTo().performClick()
        assertEquals(1, asked)
    }

    @Test fun bluetoothOffSaysToTurnItOn() {
        show(bluetooth = Bluetooth.OFF)
        compose.onNodeWithText("Turn on Bluetooth to see your devices.").performScrollTo().assertIsDisplayed()
    }

    @Test fun noPairedDevicesExplains() {
        show()
        compose.onNodeWithText("Pair your speaker or headphones in Android's Bluetooth settings first.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun tappingADeviceOfAnyBrandAddsIt() {
        val sony = PairedDevice("Sony WH-1000XM5", "2")
        show(devices = listOf(PairedDevice("Car", "1"), sony))
        compose.onNodeWithText("Sony WH-1000XM5").performScrollTo().performClick()
        assertEquals(sony, linked)
    }

    @Test fun listSaysHowToAddAMissingDevice() {
        show(devices = listOf(PairedDevice("Car", "1")))
        compose.onNodeWithText("Not in the list? Pair it with your phone first.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open Bluetooth settings").performScrollTo().assertIsDisplayed()
    }
}
