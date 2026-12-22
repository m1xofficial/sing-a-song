package app.singasong.audio

import app.singasong.tuning.Tone
import app.singasong.tuning.Tuning
import app.singasong.tuning.curve
import app.singasong.tuning.preampDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeEffect : SessionEffect {
    var curve: List<Float>? = null
    var preamp: Float? = null
    var released = false
    override var hasControl = true
    override val isActive get() = hasControl && curve != null
    override var onControlChanged: () -> Unit = {}
    override fun apply(curve: List<Float>, preampDb: Float) {
        if (!hasControl) throw UnsupportedOperationException() // as Android does
        this.curve = curve
        preamp = preampDb
    }
    override fun release() { released = true }
    fun setControl(value: Boolean) {
        hasControl = value
        onControlChanged()
    }
}

class SessionManagerTest {
    private val tuning = Tuning(tone = Tone(bass = 4f))
    private val created = mutableListOf<FakeEffect>()
    private val manager = SessionManager { FakeEffect().also(created::add) }
    private val status get() = manager.status.value

    @Test fun startsWaiting() {
        assertEquals(TuningStatus.SpeakerNotConnected, status)
        manager.start(tuning)
        assertEquals(TuningStatus.WaitingForPlayer, status)
    }

    @Test fun opensAndTunes() {
        manager.start(tuning)
        manager.open(7, "music")
        assertEquals(TuningStatus.Active(setOf("music")), status)
        assertEquals(tuning.curve(), created.single().curve)
        assertEquals(preampDb(tuning.curve()), created.single().preamp)
    }

    @Test fun ignoresSessionZero() {
        manager.start(tuning)
        manager.open(0, "music")
        assertTrue(created.isEmpty())
        assertEquals(TuningStatus.WaitingForPlayer, status)
    }

    @Test fun playerOpenedBeforeSpeakerIsTunedOnStart() {
        manager.open(7, "music")
        assertTrue(created.isEmpty())
        manager.start(tuning)
        assertEquals(TuningStatus.Active(setOf("music")), status)
    }

    @Test fun otherPlayerStaysTuned() {
        manager.start(tuning)
        manager.open(7, "a")
        manager.open(8, "b")
        manager.close(7)
        assertTrue(created[0].released)
        assertEquals(TuningStatus.Active(setOf("b")), status)
    }

    @Test fun reopeningReleasesOld() {
        manager.start(tuning)
        manager.open(7, "a")
        manager.open(7, "a")
        assertTrue(created[0].released)
        assertEquals(false, created[1].released)
    }

    @Test fun lostControlIsReportedAndRecovers() {
        manager.start(tuning)
        manager.open(7, "music")
        created.single().setControl(false)
        assertEquals(TuningStatus.Blocked("music"), status)
        created.single().curve = null
        created.single().setControl(true)
        assertEquals(TuningStatus.Active(setOf("music")), status)
        assertEquals(tuning.curve(), created.single().curve)
    }

    @Test fun changingTuningWhileBlockedStillRecovers() {
        val next = Tuning(tone = Tone(treble = 3f))
        manager.start(tuning)
        manager.open(7, "music")
        created.single().setControl(false)
        manager.update(next)
        assertEquals(TuningStatus.Blocked("music"), status)
        created.single().setControl(true)
        assertEquals(TuningStatus.Active(setOf("music")), status)
        assertEquals(next.curve(), created.single().curve)
    }

    @Test fun retryTunesAPlayerThatFailedBefore() {
        var allowed = false
        val manager = SessionManager { if (allowed) FakeEffect() else throw UnsupportedOperationException() }
        manager.start(tuning)
        manager.open(7, "music")
        allowed = true
        manager.retry()
        assertEquals(TuningStatus.Active(setOf("music")), manager.status.value)
    }

    @Test fun creationFailureIsReported() {
        val failing = SessionManager { throw UnsupportedOperationException() }
        failing.start(tuning)
        failing.open(7, "music")
        assertEquals(TuningStatus.Blocked("music"), failing.status.value)
    }

    @Test fun updateReachesAll() {
        val next = Tuning(tone = Tone(treble = 3f))
        manager.start(tuning)
        manager.open(7, "a")
        manager.open(8, "b")
        manager.update(next)
        created.forEach { assertEquals(next.curve(), it.curve) }
    }

    @Test fun soundGoingElsewherePausesTuningAndResumes() {
        val next = Tuning(tone = Tone(treble = 3f))
        manager.start(tuning)
        manager.open(7, "music")
        manager.setSoundElsewhere(true)
        assertTrue(created.single().released)
        assertEquals(TuningStatus.SoundElsewhere, status)
        manager.update(next)
        manager.open(8, "other")
        assertEquals(1, created.size)
        manager.setSoundElsewhere(false)
        assertEquals(TuningStatus.Active(setOf("music", "other")), status)
        assertEquals(next.curve(), created[1].curve)
    }

    @Test fun stopReleasesAll() {
        manager.start(tuning)
        manager.open(7, "a")
        manager.open(8, "b")
        manager.stop()
        assertTrue(created.all { it.released })
        assertEquals(TuningStatus.SpeakerNotConnected, status)
    }
}
