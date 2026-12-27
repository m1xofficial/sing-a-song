package app.singasong.tuning

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class TuningTest {
    private fun assertCurve(expected: List<Float>, actual: List<Float>) =
        assertArrayEquals(expected.toFloatArray(), actual.toFloatArray(), 0.001f)

    @Test fun flatByDefault() = assertCurve(List(10) { 0f }, Tuning().curve())

    @Test fun bassShapesLowBands() =
        assertCurve(listOf(4f, 4f, 3.2f, 1.2f, 0f), Tuning(tone = Tone(bass = 4f)).curve().take(5))

    @Test fun vocalsShapeMiddleBands() =
        assertCurve(
            listOf(0f, 0f, 0f, 0f, 1.5f, 4f, 5f, 3f, 0f, 0f),
            Tuning(tone = Tone(vocals = 5f)).curve(),
        )

    @Test fun trebleShapesHighBands() =
        assertCurve(listOf(-1.5f, -5f, -5f), Tuning(tone = Tone(treble = -5f)).curve().drop(7))

    @Test fun curveIsClamped() =
        assertEquals(10f, Tuning(List(10) { 10f }, Tone(bass = 10f)).curve().max(), 0.001f)

    @Test fun moderateBoostKeepsTheRestAsLoud() = assertEquals(0f, preampDb(listOf(4f, -3f)), 0.001f)

    @Test fun onlyTheBoostAboveFourLowersLevel() = assertEquals(-6f, preampDb(listOf(10f, -3f)), 0.001f)

    @Test fun noPresetTurnsTheMusicDown() = Preset.entries.forEach {
        assertEquals(it.name, 0f, preampDb(it.tuning.curve()), 0.001f)
    }

    @Test fun everyPresetSoundsDifferent() =
        assertEquals(Preset.entries.size + 1, (Preset.entries.map { it.tuning.curve() } + listOf(Tuning().curve())).toSet().size)

    @Test fun cutsKeepLevel() = assertEquals(0f, preampDb(listOf(-6f, -3f)), 0.001f)
}
