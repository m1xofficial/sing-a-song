package app.singasong.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import app.singasong.data.Product
import app.singasong.data.Profile
import app.singasong.data.Speaker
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
    private var speaker by mutableStateOf(Speaker(Product.XTREME_3, "a", listOf(everyday, outdoors), "1"))
    private var added: String? = null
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
            onAdd = { added = it },
            onDelete = { deleted = it },
            onChangeSpeaker = {},
            onRemoveSpeaker = { removed++ },
        )
    }

    private fun setSlider(label: String, value: Float) =
        compose.onNodeWithContentDescription(label).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(value) }

    @Test fun eachStatusShowsItsCopy() {
        show()
        mapOf(
            TuningStatus.SpeakerNotConnected to "Connect your speaker to start tuning.",
            TuningStatus.WaitingForPlayer to
                "Speaker connected. Now open your music app and play a song. If it was already open, " +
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
        setSlider("Bass", 4.2f)
        assertEquals(4f, tuning.tone.bass, 0.001f)
    }

    @Test fun bandReportsChangeInHalfSteps() {
        show()
        setSlider("62 hertz", -3.4f)
        assertEquals(-3.5f, tuning.bands[1], 0.001f)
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
        compose.onNodeWithText("2000 Hz at +5.5 dB").assertExists()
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
        compose.onNodeWithText("1000 Hz at 0 dB").assertExists()
    }

    @Test fun draggingABandUpBoostsIt() {
        show()
        compose.onNodeWithContentDescription("1000 hertz").performScrollTo().performTouchInput {
            swipe(center, topCenter)
        }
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

    @Test fun choosingAProfileActivatesIt() {
        show()
        compose.onNodeWithText("Outdoors").performClick()
        assertEquals("2", speaker.activeId)
    }

    @Test fun addingAProfileNeedsAName() {
        show()
        compose.onNodeWithText("New profile").performScrollTo().performClick()
        compose.onNodeWithText("Create").assertIsNotEnabled()
        compose.onNodeWithText("Name").performTextInput(" Party ")
        compose.onNodeWithText("Create").performClick()
        assertEquals("Party", added)
    }

    @Test fun deletingAsksFirst() {
        show()
        compose.onNodeWithText("Delete profile").performScrollTo().performClick()
        assertEquals(null, deleted)
        compose.onNodeWithText("Delete Everyday").performClick()
        assertEquals("1", deleted)
    }

    @Test fun removingASpeakerAsksFirst() {
        show()
        compose.onNodeWithText("Remove speaker").performScrollTo().performClick()
        assertEquals(0, removed)
        compose.onNodeWithText("Remove JBL Xtreme 3").performClick()
        assertEquals(1, removed)
    }

    @Test fun lastProfileHidesDelete() {
        speaker = speaker.copy(profiles = listOf(everyday))
        show()
        compose.onAllNodesWithText("Delete profile").assertCountEquals(0)
    }

    @Test fun resetMakesTheProfileFlat() {
        speaker = speaker.copy(activeId = "2")
        show()
        compose.onNodeWithText("Reset to flat").performScrollTo().performClick()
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
