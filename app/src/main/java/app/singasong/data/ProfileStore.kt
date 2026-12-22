package app.singasong.data

import android.util.Log
import app.singasong.tuning.Tuning
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps speakers and profiles in one small JSON file, written after every change. */
class ProfileStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    fun addSpeaker(product: Product, address: String) = change { data ->
        if (data.speakers.any { it.address == address }) {
            data.copy(selected = address)
        } else {
            val everyday = newProfile("Everyday", Tuning())
            val speaker = Speaker(product, address, listOf(everyday), everyday.id)
            data.copy(speakers = data.speakers + speaker, selected = address)
        }
    }

    fun selectSpeaker(address: String) = change { data ->
        if (data.speakers.any { it.address == address }) data.copy(selected = address) else data
    }

    fun addProfile(address: String, name: String, tuning: Tuning): String {
        val profile = newProfile(name, tuning)
        changeSpeaker(address) { it.copy(profiles = it.profiles + profile, activeId = profile.id) }
        return profile.id
    }

    fun updateTuning(address: String, id: String, tuning: Tuning) = changeSpeaker(address) { speaker ->
        speaker.copy(profiles = speaker.profiles.map { if (it.id == id) it.copy(tuning = tuning) else it })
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
            json.decodeFromString(file.readText())
        } catch (e: SerializationException) {
            Files.move(file.toPath(), File("${file.path}.damaged").toPath(), REPLACE_EXISTING)
            AppData()
        }
    }
}
