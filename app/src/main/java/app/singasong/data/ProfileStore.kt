package app.singasong.data

import android.util.Log
import app.singasong.tuning.BAND_HZ
import app.singasong.tuning.Tuning
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** What versions up to 0.7 saved instead of a name. */
private val OLD_PRODUCTS = mapOf("XTREME_3" to "JBL Xtreme 3", "OTHER" to "JBL product")

/** Keeps speakers and profiles in one small JSON file, written after every change. */
class ProfileStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    fun addSpeaker(name: String, address: String) = change { data ->
        if (data.speakers.any { it.address == address }) {
            data.copy(
                speakers = data.speakers.map { if (it.address == address) it.copy(name = name) else it },
                selected = address,
            )
        } else {
            val everyday = newProfile("Everyday", Tuning())
            val speaker = Speaker(name, address, listOf(everyday), everyday.id)
            data.copy(speakers = data.speakers + speaker, selected = address)
        }
    }

    fun removeSpeaker(address: String) = change { data ->
        val remaining = data.speakers.filter { it.address != address }
        data.copy(
            speakers = remaining,
            selected = if (data.selected == address) remaining.firstOrNull()?.address else data.selected,
        )
    }

    fun selectSpeaker(address: String) = change { data ->
        if (data.speakers.any { it.address == address }) data.copy(selected = address) else data
    }

    fun addProfile(address: String, name: String, tuning: Tuning): String {
        val profile = newProfile(name, tuning)
        changeSpeaker(address) { it.copy(profiles = it.profiles + profile, activeId = profile.id) }
        return profile.id
    }

    /** [edit] gets the newest tuning, so that two sliders moved at once don't undo each other. */
    fun updateTuning(address: String, id: String, edit: (Tuning) -> Tuning) = changeSpeaker(address) { speaker ->
        speaker.copy(profiles = speaker.profiles.map { if (it.id == id) it.copy(tuning = edit(it.tuning)) else it })
    }

    fun activate(address: String, id: String) = changeSpeaker(address) { speaker ->
        if (speaker.profiles.any { it.id == id }) speaker.copy(activeId = id) else speaker
    }

    /** Returns false when [id] is unknown or is the speaker's last profile. */
    fun deleteProfile(address: String, id: String): Boolean {
        val profiles = state.value.speakers.find { it.address == address }?.profiles.orEmpty()
        if (profiles.size < 2 || profiles.none { it.id == id }) return false
        changeSpeaker(address) { speaker ->
            val remaining = speaker.profiles.filter { it.id != id }
            speaker.copy(
                profiles = remaining,
                activeId = if (speaker.activeId == id) remaining.first().id else speaker.activeId,
            )
        }
        return true
    }

    private fun newProfile(name: String, tuning: Tuning) = Profile(UUID.randomUUID().toString(), name, tuning)

    private fun changeSpeaker(address: String, edit: (Speaker) -> Speaker) = change { data ->
        data.copy(speakers = data.speakers.map { if (it.address == address) edit(it) else it })
    }

    @Synchronized
    private fun change(edit: (AppData) -> AppData) {
        val next = edit(state.value)
        if (next == state.value) return
        state.value = next
        try {
            val temporary = File("${file.path}.tmp")
            temporary.writeText(json.encodeToString(next))
            Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING)
        } catch (e: IOException) {
            Log.w("ProfileStore", "Could not save profiles", e)
        }
    }

    private fun load(): AppData {
        if (!file.exists()) return AppData()
        return try {
            json.decodeFromString<AppData>(file.readText()).also(::check).let(::renameOldProducts)
        } catch (_: IllegalArgumentException) { // includes malformed JSON
            setAside()
        } catch (_: IOException) {
            setAside()
        }
    }

    private fun renameOldProducts(data: AppData) =
        data.copy(speakers = data.speakers.map { it.copy(name = OLD_PRODUCTS[it.name] ?: it.name) })

    private fun check(data: AppData) = data.speakers.forEach { speaker ->
        require(speaker.profiles.any { it.id == speaker.activeId })
        require(speaker.profiles.all { it.tuning.bands.size == BAND_HZ.size })
    }

    private fun setAside(): AppData {
        try {
            Files.move(file.toPath(), File("${file.path}.damaged").toPath(), REPLACE_EXISTING)
        } catch (e: IOException) {
            Log.w("ProfileStore", "Could not keep the damaged file", e)
        }
        return AppData()
    }
}
