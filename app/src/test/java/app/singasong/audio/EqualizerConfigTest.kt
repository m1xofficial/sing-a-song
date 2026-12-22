package app.singasong.audio

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.tuning.BAND_HZ
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EqualizerConfigTest {
    @Test fun limiterGuardsAgainstDistortion() {
        val config = equalizerConfig()
        assertTrue(config.isLimiterInUse)
        val limiter = config.getChannelByChannelIndex(0).limiter
        assertTrue(limiter.isEnabled && limiter.threshold < 0f && limiter.ratio >= 10f && limiter.postGain == 0f)
    }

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
