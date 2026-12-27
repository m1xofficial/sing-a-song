package app.singasong.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.audio.TuningStatus
import app.singasong.data.Product
import app.singasong.data.Profile
import app.singasong.data.Speaker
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

    private fun draw(name: String, dark: Boolean, fontScale: Float, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                SingTheme(dark, content)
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
        Bluetooth.READY, listOf(PairedDevice("Car", "1"), PairedDevice("JBL Xtreme 3", "2")), {}, {}, { _, _ -> },
    )

    @Composable private fun Tune() = TuneScreen(
        Speaker(
            Product.XTREME_3, "a",
            listOf(
                Profile("1", "Everyday", Tuning()),
                Profile("2", "Outdoors", Tuning(List(10) { if (it == 6) 3.5f else 0f }, Tone(bass = 1.5f, vocals = 2f))),
            ),
            "2",
        ),
        TuningStatus.Active(setOf("Spotify")), {}, {}, {}, {}, {}, {},
    )

    @Test fun setupLight() = draw("setup-light", false, 1f) { Setup() }
    @Test fun setupDarkLargeText() = draw("setup-dark-large", true, 2f) { Setup() }
    @Test fun tuneLight() = draw("tune-light", false, 1f) { Tune() }
    @Test fun tuneDark() = draw("tune-dark", true, 1f) { Tune() }
    @Test fun tuneLightLargeText() = draw("tune-light-large", false, 2f) { Tune() }
}
