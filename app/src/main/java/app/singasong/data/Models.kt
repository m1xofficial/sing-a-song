package app.singasong.data

import app.singasong.tuning.Tuning
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

data class PairedDevice(val name: String, val address: String)

@Serializable
data class Profile(val id: String, val name: String, val tuning: Tuning)

/** A paired audio device of any brand, identified by its Bluetooth address, with its own profiles. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Speaker(
    @JsonNames("product") val name: String, // "product" until version 0.7
    val address: String,
    val profiles: List<Profile>,
    val activeId: String,
) {
    val activeProfile: Profile get() = profiles.first { it.id == activeId }
}

@Serializable
data class AppData(val speakers: List<Speaker> = emptyList(), val selected: String? = null)
