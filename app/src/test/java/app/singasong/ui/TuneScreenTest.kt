package app.singasong.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.singasong.audio.TuningStatus
import app.singasong.data.Profile
import app.singasong.data.Speaker
import app.singasong.tuning.Preset
import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TuneScreenTest {
    @get:Rule val compose = createComposeRule()
    private val everyday = Profile("1", "Everyday", Tuning())
    private val outdoors = Profile("2", "Outdoors", Tuning(tone = Tone(bass = 3f)))
    private var status by mutableStateOf<TuningStatus>(TuningStatus.WaitingForPlayer)
    private var speaker by mutableStateOf(Speaker("JBL Xtreme 3", "a", listOf(everyday, outdoors), "1"))
    private var added: Pair<String, Tuning>? = null
    private var removed = 0
    private var deleted: String? = null
    private val tuning get() = speaker.activeProfile.tuning

    private fun show() = compose.setContent {
        TuneScreen(
            speaker = speaker,
            status = status,
            onTuning = { edit ->
                speaker = speaker.copy(
                    profiles = speaker.profiles.map { if (it.id == speaker.activeId) it.copy(tuning = edit(it.tuning)) else it },
                )
            },
            onActivate = { speaker = speaker.copy(activeId = it) },
            onAdd = { name, tuning -> added = name to tuning },
            onDelete = { deleted = it },
            onChangeSpeaker = {},
            onRemoveSpeaker = { removed++ },
        )
    }

    private fun choose(item: String) {
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun setSlider(label: String, value: Float) =
        compose.onNodeWithContentDescription(label).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(value) }

    @Test fun eachStatusShowsItsCopy() {
        show()
        mapOf(
            TuningStatus.SpeakerNotConnected to "Connect your device to start tuning.",
            TuningStatus.WaitingForPlayer to
                "Connected. Now open your music app and play a song. If it was already open, " +
                "close it completely and open it again. Some music apps can't be tuned.",
            TuningStatus.SoundElsewhere to "Sound is going to another device, so tuning is paused.",
            TuningStatus.Active(setOf("Spotify", "VLC")) to "Tuning Spotify, VLC",
            TuningStatus.Blocked("Spotify") to
                "Can't tune Spotify. Another equalizer or this phone may be blocking it.",
        ).forEach { (next, copy) ->
            status = next
            compose.waitForIdle()
            compose.onNodeWithText(copy).assertIsDisplayed()
        }
    }

    @Test fun bassSliderReportsChange() {
        show()
        setSlider("Bass", 4.23f)
        assertEquals(4.2f, tuning.tone.bass, 0.001f)
    }

    @Test fun bandReportsChangeInTenths() {
        show()
        setSlider("62 hertz", -3.44f)
        assertEquals(-3.4f, tuning.bands[1], 0.001f)
        assertEquals(0f, tuning.bands[0], 0.001f)
    }

    private fun barAt(label: String) = compose.onNodeWithContentDescription(label)
        .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    @Test fun barSitsAtTheEndOfTheYellowWhenVocalsAreRaised() {
        show()
        setSlider("2000 hertz", 3.5f)
        setSlider("Vocals", 2f)
        compose.waitForIdle()
        assertEquals(5.5f, barAt("2000 hertz"), 0.001f)
        assertEquals(1.6f, barAt("1000 hertz"), 0.001f)
        compose.onNode(hasText("2000 Hz") and hasText("+5.5 dB")).assertExists()
    }

    @Test fun barGoesWhereItIsPutWhateverTheVocals() {
        show()
        setSlider("Vocals", 8f)
        setSlider("2000 hertz", -10f)
        compose.waitForIdle()
        assertEquals(-10f, barAt("2000 hertz"), 0.001f)
        assertEquals(8f, tuning.tone.vocals, 0.001f)
        setSlider("1000 hertz", 0f)
        compose.waitForIdle()
        compose.onNode(hasText("1000 Hz") and hasText("0 dB")).assertExists()
    }

    @Test fun draggingABandUpBoostsIt() {
        show()
        val fader = compose.onNodeWithContentDescription("1000 hertz").performScrollTo()
        // At 0 dB the handle is halfway up the whole fader, part of which is below this small screen.
        val handle = fader.fetchSemanticsNode().size.height / 2f
        fader.performTouchInput { swipe(Offset(centerX, handle), topCenter) }
        compose.waitForIdle()
        assertTrue("was ${tuning.bands[5]}", tuning.bands[5] > 3f)
    }

    @Test fun swipingAwayFromTheBarLeavesTheBandAlone() {
        show()
        compose.onNodeWithContentDescription("1000 hertz").performScrollTo().performTouchInput {
            swipe(bottomCenter, center)
        }
        compose.waitForIdle()
        assertEquals(0f, tuning.bands[5], 0.001f)
    }

    @Test fun controlsStartAndEndAProfileChangeInTheRightPlace() {
        show()
        compose.onNodeWithText("Everyday").assertIsSelected()
        compose.onNodeWithText("Outdoors").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Outdoors").assertIsSelected()
        assertEquals(3f, barAt("Bass"), 0.001f)
        assertEquals(3f, barAt("31 hertz"), 0.001f)
    }

    @Test fun choosingAProfileActivatesIt() {
        show()
        compose.onNodeWithText("Outdoors").performClick()
        assertEquals("2", speaker.activeId)
    }

    @Test fun addingAProfileNeedsAName() {
        show()
        compose.onNodeWithText("New").performClick()
        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithText("Name").performTextInput(" Party ")
        compose.onNodeWithText("Create").performClick()
        assertEquals("Party" to everyday.tuning, added)
    }

    @Test fun presetFillsInItsNameAndSound() {
        show()
        compose.onNodeWithText("New").performClick()
        compose.onNodeWithText("Bass boost").performScrollTo().performClick()
        compose.onNodeWithText("Night").performScrollTo().performClick()
        compose.onNodeWithText("Create").performClick()
        assertEquals("Night" to Preset.NIGHT.tuning, added)
    }

    @Test fun typedNameIsKeptWhenChoosingAPreset() {
        show()
        compose.onNodeWithText("New").performClick()
        compose.onNodeWithText("Name").performScrollTo().performTextInput("Garden")
        compose.onNodeWithText("Bright").performScrollTo().performClick()
        compose.onNodeWithText("Create").performClick()
        assertEquals("Garden" to Preset.BRIGHT.tuning, added)
    }

    @Test fun goingBackToTheCurrentSoundCopiesIt() {
        show()
        compose.onNodeWithText("New").performClick()
        compose.onNodeWithText("Podcast").performScrollTo().performClick()
        compose.onNodeWithText("Current sound").performScrollTo().performClick()
        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithText("Name").performScrollTo().performTextInput("Copy")
        compose.onNodeWithText("Create").performClick()
        assertEquals("Copy" to everyday.tuning, added)
    }

    @Test fun deletingAsksFirst() {
        show()
        choose("Delete profile")
        assertEquals(null, deleted)
        compose.onNodeWithText("Delete Everyday").performClick()
        assertEquals("1", deleted)
    }

    @Test fun removingASpeakerAsksFirst() {
        show()
        choose("Remove device")
        assertEquals(0, removed)
        compose.onNodeWithText("Remove JBL Xtreme 3").performClick()
        assertEquals(1, removed)
    }

    @Test fun lastProfileHidesDelete() {
        speaker = speaker.copy(profiles = listOf(everyday))
        show()
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Reset to flat").assertIsDisplayed()
        compose.onAllNodesWithText("Delete profile").assertCountEquals(0)
    }

    @Test fun resetMakesTheProfileFlat() {
        speaker = speaker.copy(activeId = "2")
        show()
        choose("Reset to flat")
        assertEquals(Tuning(), tuning)
    }

    @Test fun slidersHaveSpokenLabels() {
        show()
        compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
                .and(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)),
        ).assertCountEquals(13)
    }
}
