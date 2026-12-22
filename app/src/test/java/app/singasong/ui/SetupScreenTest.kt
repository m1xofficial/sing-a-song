package app.singasong.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.data.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule val compose = createComposeRule()
    private var asked = 0
    private var linked: Pair<Product, String>? = null

    private fun show(allowed: Boolean = true, devices: List<PairedDevice> = emptyList(), bluetooth: Bluetooth? = null) = compose.setContent {
        SetupScreen(
            bluetooth = bluetooth ?: if (allowed) Bluetooth.READY else Bluetooth.NOT_ALLOWED,
            devices = devices,
            onAllowBluetooth = { asked++ },
            onOpenBluetoothSettings = {},
            onLink = { product, address -> linked = product to address },
        )
    }

    @Test fun xtremeIsListedFirstAndChosen() {
        show()
        compose.onNodeWithText("JBL Xtreme 3").assertIsSelected()
        val xtreme = compose.onNodeWithText("JBL Xtreme 3").getUnclippedBoundsInRoot().top
        val other = compose.onNodeWithText("Another JBL product").getUnclippedBoundsInRoot().top
        assertTrue(xtreme < other)
    }

    @Test fun unofficialNoticeIsShown() {
        show()
        compose.onNodeWithText("Unofficial app. Not made or endorsed by JBL.").performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithText("Turn on Bluetooth to see your speaker.").performScrollTo().assertIsDisplayed()
    }

    @Test fun noPairedDevicesExplains() {
        show()
        compose.onNodeWithText("Pair your speaker in Android's Bluetooth settings first.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun matchingDeviceIsListedFirst() {
        show(devices = listOf(PairedDevice("Car", "1"), PairedDevice("JBL Xtreme 3", "2")))
        val match = compose.onNodeWithText("Link JBL Xtreme 3").getUnclippedBoundsInRoot().top
        val car = compose.onNodeWithText("Link Car").getUnclippedBoundsInRoot().top
        assertTrue(match < car)
    }

    @Test fun choosingADeviceLinksIt() {
        show(devices = listOf(PairedDevice("Garden speaker", "2")))
        compose.onNodeWithText("Another JBL product").performClick()
        compose.onNodeWithText("Link Garden speaker").performScrollTo().performClick()
        assertEquals(Product.OTHER to "2", linked)
    }
}
