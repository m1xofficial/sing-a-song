package app.singasong.tuning

import kotlinx.serialization.Serializable

val BAND_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
const val MAX_GAIN_DB = 10f

/** Boosts up to this are really louder. Beyond it, the rest is turned down instead. */
private const val FREE_BOOST_DB = 4f

private val BASS = listOf(1f, 1f, .8f, .3f, 0f, 0f, 0f, 0f, 0f, 0f)
private val VOCALS = listOf(0f, 0f, 0f, 0f, .3f, .8f, 1f, .6f, 0f, 0f)
private val TREBLE = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, .3f, 1f, 1f)

@Serializable
data class Tone(val bass: Float = 0f, val vocals: Float = 0f, val treble: Float = 0f)

@Serializable
data class Tuning(val bands: List<Float> = List(BAND_HZ.size) { 0f }, val tone: Tone = Tone())

/** The gain in dB actually applied to each band: its own setting plus the tone sliders. */
fun Tuning.curve(): List<Float> = bands.mapIndexed { i, gain ->
    (gain + tone.bass * BASS[i] + tone.vocals * VOCALS[i] + tone.treble * TREBLE[i])
        .coerceIn(-MAX_GAIN_DB, MAX_GAIN_DB)
}

/** Lowers the overall level by the part of the largest boost that the limiter should not have to absorb. */
fun preampDb(curve: List<Float>): Float = -((curve.maxOrNull() ?: 0f) - FREE_BOOST_DB).coerceAtLeast(0f)
