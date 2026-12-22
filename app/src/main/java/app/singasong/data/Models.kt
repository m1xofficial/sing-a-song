package app.singasong.data

import app.singasong.tuning.Tuning
import kotlinx.serialization.Serializable

enum class Product(val label: String) {
    XTREME_3("JBL Xtreme 3"),
    OTHER("Another JBL product"),
}

@Serializable
data class Profile(val id: String, val name: String, val tuning: Tuning)

/** A paired JBL product, identified by its Bluetooth address, with its own profiles. */
@Serializable
data class Speaker(
    val product: Product,
    val address: String,
    val profiles: List<Profile>,
    val activeId: String,
) {
    val activeProfile: Profile get() = profiles.first { it.id == activeId }
}

@Serializable
data class AppData(val speakers: List<Speaker> = emptyList(), val selected: String? = null)
