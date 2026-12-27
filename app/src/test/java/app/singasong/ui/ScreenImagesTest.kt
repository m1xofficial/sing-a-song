package app.singasong.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.audio.TuningStatus
import app.singasong.data.PairedDevice
import app.singasong.data.Profile
import app.singasong.data.Speaker
import app.singasong.tuning.Preset
import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the screens to app/build/screens so their look can be checked without a phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w384dp-h900dp-xhdpi")
class ScreenImagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun draw(name: String, fontScale: Float, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                SingTheme(content)
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(image)) }
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable private fun Setup() = SetupScreen(
        Bluetooth.READY, listOf("Car", "JBL Xtreme 3", "Sony WH-1000XM5").map { PairedDevice(it, it) }, {}, {}, {},
        connected = listOf(PairedDevice("Sony WH-1000XM5", "Sony WH-1000XM5")),
    )

    @Composable private fun Tune() = TuneScreen(
        Speaker(
            "JBL Xtreme 3", "a",
            listOf(
                Profile("1", "Everyday", Tuning()),
                Profile("2", "Outdoors", Tuning(List(10) { if (it == 6) 3.5f else 0f }, Tone(bass = 1.5f, vocals = 2f))),
            ),
            "2",
        ),
        TuningStatus.Active(setOf("Spotify")), {}, {}, { _, _ -> }, {}, {}, {},
    )

    @Test fun newDevice() = draw("new-device", 1f) {
        TuneScreen(
            Speaker("JBL Xtreme 3", "a", listOf(Profile("1", "Everyday", Tuning())), "1"),
            TuningStatus.SpeakerNotConnected, {}, {}, { _, _ -> }, {}, {}, {}, PairedDevice("Sony WH-1000XM5", "b"),
        )
    }

    /** Only the form: a text field in a dialog never counts as idle here, so the dialog can't be drawn. */
    @Composable private fun Presets() = Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box(Modifier.padding(24.dp).width(296.dp)) { NewProfileForm("Party", Preset.PARTY) { _, _ -> } }
    }

    @Test fun presets() = draw("presets", 1f) { Presets() }
    @Test fun presetsLargeText() = draw("presets-large", 2f) { Presets() }

    @Test fun setup() = draw("setup", 1f) { Setup() }
    @Test fun setupLargeText() = draw("setup-large", 2f) { Setup() }
    @Test fun tune() = draw("tune", 1f) { Tune() }
    @Test fun tuneLargeText() = draw("tune-large", 2f) { Tune() }
}
