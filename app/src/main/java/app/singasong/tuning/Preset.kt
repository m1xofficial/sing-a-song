package app.singasong.tuning

import androidx.annotation.StringRes
import app.singasong.R

/** Ready-made sounds to start a profile from. They stay within the boost that doesn't turn the rest down. */
enum class Preset(@param:StringRes val label: Int, @param:StringRes val about: Int, val tuning: Tuning) {
    BASS_BOOST(R.string.preset_bass, R.string.preset_bass_about, Tuning(tone = Tone(bass = 4f))),
    PARTY(R.string.preset_party, R.string.preset_party_about, Tuning(tone = Tone(bass = 4f, treble = 3f))),
    CLEAR_VOCALS(
        R.string.preset_vocals, R.string.preset_vocals_about,
        Tuning(listOf(0f, 0f, -1f, -2f, 0f, 0f, 0f, 0f, 0f, 0f), Tone(vocals = 3.5f)),
    ),
    PODCAST(
        R.string.preset_podcast, R.string.preset_podcast_about,
        Tuning(listOf(-8f, -6f, -3f, -1f, 0f, 0f, 0f, 0f, 0f, 0f), Tone(vocals = 3f, treble = -2f)),
    ),
    BRIGHT(R.string.preset_bright, R.string.preset_bright_about, Tuning(tone = Tone(treble = 3.5f))),
    NIGHT(R.string.preset_night, R.string.preset_night_about, Tuning(tone = Tone(bass = -6f, vocals = 1.5f, treble = -2f))),
}
