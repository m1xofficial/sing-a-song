package app.singasong.audio

import android.media.audiofx.DynamicsProcessing
import app.singasong.tuning.BAND_HZ
import kotlin.math.sqrt

/** The sound adjustment attached to one player. */
interface SessionEffect {
    /** True only while the adjustment is switched on and no other app has taken it over. */
    val hasControl: Boolean
    var onControlChanged: () -> Unit
    fun apply(curve: List<Float>, preampDb: Float)
    fun release()
}

private const val PRIORITY = 100
private const val STEREO = 2

class DynamicsEffect(sessionId: Int) : SessionEffect {
    private val effect = DynamicsProcessing(
        PRIORITY,
        sessionId,
        DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            STEREO,
            true, BAND_HZ.size, // the equalizer; every other stage stays off
            false, 0,
            false, 0,
            false,
        ).build(),
    )

    override var onControlChanged: () -> Unit = {}
    override val hasControl: Boolean get() = effect.hasControl() && effect.enabled

    init {
        effect.setControlStatusListener { _, granted ->
            if (granted) effect.enabled = true // the other app may have switched it off
            onControlChanged()
        }
        effect.setEnableStatusListener { _, _ -> onControlChanged() }
    }

    override fun apply(curve: List<Float>, preampDb: Float) {
        val eq = DynamicsProcessing.Eq(true, true, curve.size)
        curve.forEachIndexed { i, gain ->
            eq.setBand(i, DynamicsProcessing.EqBand(true, upperEdgeHz(i), gain))
        }
        effect.setPreEqAllChannelsTo(eq)
        effect.setInputGainAllChannelsTo(preampDb)
        if (!effect.enabled) effect.enabled = true
    }

    override fun release() = effect.release()

    private fun upperEdgeHz(band: Int): Float =
        if (band == BAND_HZ.lastIndex) 20_000f else sqrt(BAND_HZ[band].toFloat() * BAND_HZ[band + 1])
}
