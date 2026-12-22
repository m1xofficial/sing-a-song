package app.singasong.audio

import android.media.audiofx.DynamicsProcessing
import app.singasong.tuning.BAND_HZ
import kotlin.math.sqrt

/** The sound adjustment attached to one player. */
interface SessionEffect {
    /** False while another app has taken the adjustment over. */
    val hasControl: Boolean

    /** True only while the adjustment is switched on and under our control. */
    val isActive: Boolean
    var onControlChanged: () -> Unit
    fun apply(curve: List<Float>, preampDb: Float)
    fun release()
}

private const val PRIORITY = 100
private const val STEREO = 2

/** Long enough for the two lowest bands to have an effect; Android's usual 10 ms is not. */
private const val FRAME_MS = 40f

internal fun equalizerConfig(): DynamicsProcessing.Config = DynamicsProcessing.Config.Builder(
    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
    STEREO,
    true, BAND_HZ.size, // the equalizer
    false, 0,
    false, 0,
    true, // the limiter
).setPreferredFrameDuration(FRAME_MS).setLimiterAllChannelsTo(limiter()).build()

/** Holds back the loudest peaks, so that boosted bands don't distort. */
private fun limiter() = DynamicsProcessing.Limiter(
    /* inUse = */ true,
    /* enabled = */ true,
    /* linkGroup = */ 0, // both channels together, so the stereo image stays put
    /* attackTime (ms) = */ 1f,
    /* releaseTime (ms) = */ 60f,
    /* ratio = */ 10f,
    /* threshold (dB) = */ -1f,
    /* postGain (dB) = */ 0f,
)

internal fun upperEdgeHz(band: Int): Float =
    if (band == BAND_HZ.lastIndex) 20_000f else sqrt(BAND_HZ[band].toFloat() * BAND_HZ[band + 1])

class DynamicsEffect(sessionId: Int) : SessionEffect {
    private val effect = DynamicsProcessing(
        PRIORITY,
        sessionId,
        equalizerConfig(),
    )

    private var released = false
    override var onControlChanged: () -> Unit = {}
    override val hasControl: Boolean get() = effect.hasControl()
    override val isActive: Boolean get() = hasControl && effect.enabled

    init {
        // Android can still deliver a callback that was queued before release().
        effect.setControlStatusListener { _, _ -> if (!released) onControlChanged() }
        effect.setEnableStatusListener { _, _ -> if (!released) onControlChanged() }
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

    override fun release() {
        released = true
        effect.release()
    }
}
