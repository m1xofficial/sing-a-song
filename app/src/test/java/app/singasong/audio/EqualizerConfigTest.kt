package app.singasong.audio

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.tuning.BAND_HZ
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EqualizerConfigTest {
    /** Android splits sound into evenly spaced slices; a band that covers no slice does nothing. */
    @Test fun everyBandCoversPartOfTheSound() {
        for (sampleRate in listOf(44_100, 48_000)) {
            val samples = equalizerConfig().preferredFrameDuration * sampleRate / 1000
            var block = 1
            while (block < samples) block *= 2
            val sliceHz = sampleRate.toFloat() / block
            val edges = BAND_HZ.indices.map { (upperEdgeHz(it) / sliceHz).toInt() }
            assertTrue("$sampleRate Hz: $edges", edges.first() >= 1 && edges.zipWithNext().all { (a, b) -> b > a })
        }
    }
}
