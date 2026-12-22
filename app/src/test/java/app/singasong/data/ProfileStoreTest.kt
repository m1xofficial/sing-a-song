package app.singasong.data

import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val ADDRESS = "00:11:22:33:44:55"

class ProfileStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var file: File
    private lateinit var store: ProfileStore
    private val speaker get() = store.data.value.speakers.single()

    @Before fun setUp() {
        file = File(folder.root, "speakers.json")
        store = ProfileStore(file)
    }

    @Test fun newSpeakerHasActiveEveryday() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        val profile = speaker.profiles.single()
        assertEquals("Everyday", profile.name)
        assertEquals(profile.id, speaker.activeId)
        assertEquals(ADDRESS, store.data.value.selected)
    }

    @Test fun survivesReload() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        store.addProfile(ADDRESS, "Outdoors", Tuning(tone = Tone(bass = 3f)))
        assertEquals(store.data.value, ProfileStore(file).data.value)
        assertEquals(2, ProfileStore(file).data.value.speakers.single().profiles.size)
    }

    @Test fun addingSpeakerTwiceKeepsProfiles() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        store.addProfile(ADDRESS, "Outdoors", Tuning())
        val before = speaker.profiles
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        assertEquals(before, speaker.profiles)
    }

    @Test fun addedProfileBecomesActive() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        val id = store.addProfile(ADDRESS, "Outdoors", Tuning())
        assertEquals(id, speaker.activeId)
    }

    @Test fun updateChangesOnlyThatProfile() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        val everyday = speaker.activeId
        val outdoors = store.addProfile(ADDRESS, "Outdoors", Tuning())
        val louderBass = Tuning(tone = Tone(bass = 5f))
        store.updateTuning(ADDRESS, outdoors, louderBass)
        assertEquals(Tuning(), speaker.profiles.single { it.id == everyday }.tuning)
        assertEquals(louderBass, speaker.profiles.single { it.id == outdoors }.tuning)
    }

    @Test fun activatingUnknownProfileIsIgnored() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        val before = speaker.activeId
        store.activate(ADDRESS, "missing")
        assertEquals(before, speaker.activeId)
    }

    @Test fun deletingActiveActivatesAnother() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        val everyday = speaker.activeId
        val outdoors = store.addProfile(ADDRESS, "Outdoors", Tuning())
        assertTrue(store.deleteProfile(ADDRESS, outdoors))
        assertEquals(everyday, speaker.activeId)
    }

    @Test fun lastProfileCannotBeDeleted() {
        store.addSpeaker(Product.XTREME_3, ADDRESS)
        assertFalse(store.deleteProfile(ADDRESS, speaker.activeId))
        assertEquals(1, speaker.profiles.size)
    }

    @Test fun damagedFileStartsFresh() {
        file.writeText("{ not json")
        assertEquals(AppData(), ProfileStore(file).data.value)
        assertEquals("{ not json", File("${file.path}.damaged").readText())
    }
}
