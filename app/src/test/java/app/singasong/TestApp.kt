package app.singasong

import app.singasong.audio.FakeEffect
import app.singasong.audio.SessionManager

/** The real app, with sound effects replaced by recordings of what was asked of them. */
class TestApp : SingApp() {
    val effects = mutableListOf<FakeEffect>()
    override val sessions by lazy { SessionManager { FakeEffect().also(effects::add) } }
}
