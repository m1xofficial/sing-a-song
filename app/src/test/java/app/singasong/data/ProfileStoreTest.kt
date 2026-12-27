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
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val profile = speaker.profiles.single()
        assertEquals("Everyday", profile.name)
        assertEquals(profile.id, speaker.activeId)
        assertEquals(ADDRESS, store.data.value.selected)
    }

    @Test fun survivesReload() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        store.addProfile(ADDRESS, "Outdoors", Tuning(tone = Tone(bass = 3f)))
        assertEquals(store.data.value, ProfileStore(file).data.value)
        assertEquals(2, ProfileStore(file).data.value.speakers.single().profiles.size)
    }

    @Test fun addingSpeakerTwiceKeepsProfiles() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        store.addProfile(ADDRESS, "Outdoors", Tuning())
        val before = speaker.profiles
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        assertEquals(before, speaker.profiles)
    }

    @Test fun addedProfileBecomesActive() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val id = store.addProfile(ADDRESS, "Outdoors", Tuning())
        assertEquals(id, speaker.activeId)
    }

    @Test fun updateChangesOnlyThatProfile() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val everyday = speaker.activeId
        val outdoors = store.addProfile(ADDRESS, "Outdoors", Tuning())
        val louderBass = Tuning(tone = Tone(bass = 5f))
        store.updateTuning(ADDRESS, outdoors) { louderBass }
        assertEquals(Tuning(), speaker.profiles.single { it.id == everyday }.tuning)
        assertEquals(louderBass, speaker.profiles.single { it.id == outdoors }.tuning)
    }

    @Test fun activatingUnknownProfileIsIgnored() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val before = speaker.activeId
        store.activate(ADDRESS, "missing")
        assertEquals(before, speaker.activeId)
    }

    @Test fun deletingActiveActivatesAnother() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val everyday = speaker.activeId
        val outdoors = store.addProfile(ADDRESS, "Outdoors", Tuning())
        assertTrue(store.deleteProfile(ADDRESS, outdoors))
        assertEquals(everyday, speaker.activeId)
    }

    @Test fun lastProfileCannotBeDeleted() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        assertFalse(store.deleteProfile(ADDRESS, speaker.activeId))
        assertEquals(1, speaker.profiles.size)
    }

    @Test fun relinkingUpdatesTheName() {
        store.addSpeaker("Headphones", ADDRESS)
        val profiles = speaker.profiles
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        assertEquals("JBL Xtreme 3", speaker.name)
        assertEquals(profiles, speaker.profiles)
    }

    @Test fun profilesSavedByOlderVersionsCarryOver() {
        fun old(product: String, address: String) =
            """{"product":"$product","address":"$address","profiles":[{"id":"1","name":"Everyday",
            "tuning":{"tone":{"vocals":2.0}}}],"activeId":"1"}"""
        file.writeText("""{"speakers":[${old("XTREME_3", ADDRESS)},${old("OTHER", "b")}],"selected":"$ADDRESS"}""")
        val data = ProfileStore(file).data.value
        assertEquals(listOf("JBL Xtreme 3", "JBL product"), data.speakers.map { it.name })
        assertEquals(2f, data.speakers.first().activeProfile.tuning.tone.vocals, 0f)
        assertEquals(ADDRESS, data.selected)
    }

    @Test fun removingSelectedSpeakerSelectsAnother() {
        store.addSpeaker("Headphones", "other")
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        store.removeSpeaker(ADDRESS)
        assertEquals("other", store.data.value.selected)
        store.removeSpeaker("other")
        assertEquals(AppData(), store.data.value)
    }

    @Test fun inconsistentFileStartsFresh() {
        store.addSpeaker("JBL Xtreme 3", ADDRESS)
        val good = file.readText()
        val unknownActive = good.replace("\"activeId\":\"", "\"activeId\":\"x")
        val missingBand = good.replaceFirst("\"tuning\":{}", "\"tuning\":{\"bands\":[1.0]}")
        for (bad in listOf(unknownActive, missingBand)) {
            assertTrue(bad != good)
            file.writeText(bad)
            assertEquals(AppData(), ProfileStore(file).data.value)
            assertEquals(bad, File("${file.path}.damaged").readText())
        }
    }

    @Test fun unreadableFileStartsFresh() {
        val folderInTheWay = folder.newFolder("in-the-way.json")
        assertEquals(AppData(), ProfileStore(folderInTheWay).data.value)
    }

    @Test fun damagedFileStartsFresh() {
        file.writeText("{ not json")
        assertEquals(AppData(), ProfileStore(file).data.value)
        assertEquals("{ not json", File("${file.path}.damaged").readText())
    }
}
