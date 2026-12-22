package app.singasong.audio

import app.singasong.tuning.Tuning
import app.singasong.tuning.curve
import app.singasong.tuning.preampDb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TuningStatus {
    data object SpeakerNotConnected : TuningStatus
    data object WaitingForPlayer : TuningStatus
    data object SoundElsewhere : TuningStatus
    data class Active(val players: Set<String>) : TuningStatus
    data class Blocked(val player: String) : TuningStatus
}

/** Applies the current tuning to every announced player. Use from the main thread only. */
class SessionManager(private val createEffect: (Int) -> SessionEffect) {
    private class Session(val player: String, var effect: SessionEffect? = null)

    private val sessions = linkedMapOf<Int, Session>()
    private var tuning: Tuning? = null // null while the speaker is not connected
    private var soundElsewhere = false
    private val state = MutableStateFlow<TuningStatus>(TuningStatus.SpeakerNotConnected)
    val status: StateFlow<TuningStatus> = state.asStateFlow()

    fun start(tuning: Tuning) = update(tuning, evenIfStopped = true)

    fun update(tuning: Tuning) = update(tuning, evenIfStopped = false)

    private fun update(next: Tuning, evenIfStopped: Boolean) {
        if (tuning == null && !evenIfStopped) return
        tuning = next
        sessions.forEach { (id, session) -> tune(id, session) }
        refreshStatus()
    }

    /** Pauses tuning while sound goes to something other than the speaker, such as headphones. */
    fun setSoundElsewhere(elsewhere: Boolean) {
        if (elsewhere == soundElsewhere) return
        soundElsewhere = elsewhere
        sessions.forEach { (id, session) ->
            if (elsewhere) {
                session.effect?.release()
                session.effect = null
            } else {
                tune(id, session)
            }
        }
        refreshStatus()
    }

    fun open(sessionId: Int, player: String) {
        if (sessionId <= 0) return // session 0 is the whole phone's output
        close(sessionId)
        val session = Session(player)
        sessions[sessionId] = session
        tune(sessionId, session)
        refreshStatus()
    }

    /** Tries again with players that could not be tuned before. */
    fun retry() {
        sessions.forEach { (id, session) -> if (session.effect == null) tune(id, session) }
        refreshStatus()
    }

    fun close(sessionId: Int) {
        sessions.remove(sessionId)?.effect?.release()
        refreshStatus()
    }

    fun stop() {
        // Remember the players: one left open won't announce itself again when the speaker returns.
        sessions.values.forEach {
            it.effect?.release()
            it.effect = null
        }
        tuning = null
        soundElsewhere = false
        refreshStatus()
    }

    /** Phones without support, and players that have gone away, fail with runtime exceptions. */
    private fun tune(id: Int, session: Session) {
        if (soundElsewhere) return
        val curve = tuning?.curve() ?: return
        try {
            val effect = session.effect ?: createEffect(id).also { created ->
                session.effect = created
                created.onControlChanged = { onControlChanged(id, session) }
            }
            // Without control, keep the effect: it reports when control comes back.
            if (effect.hasControl) effect.apply(curve, preampDb(curve))
        } catch (_: RuntimeException) {
            session.effect?.release()
            session.effect = null
        }
    }

    private fun onControlChanged(id: Int, session: Session) {
        if (sessions[id] !== session) return
        // Another app may have changed the sound while it was in control.
        if (session.effect?.hasControl == true) tune(id, session)
        refreshStatus()
    }

    private fun refreshStatus() {
        val tuned = sessions.values.filter { it.effect?.isActive == true }.map { it.player }.toSet()
        state.value = when {
            tuning == null -> TuningStatus.SpeakerNotConnected
            soundElsewhere -> TuningStatus.SoundElsewhere
            tuned.isNotEmpty() -> TuningStatus.Active(tuned)
            sessions.isNotEmpty() -> TuningStatus.Blocked(sessions.values.last().player)
            else -> TuningStatus.WaitingForPlayer
        }
    }
}
