# sing-a-song Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app that tunes music playing through a JBL Xtreme 3, by hand or by an "A or B?" listening test.

**Architecture:** Pure Kotlin tuning logic sits apart from Android code. A foreground service runs while the linked speaker is connected, listens for players announcing audio sessions, and attaches a 10-band effect to each. Compose screens edit profiles; the service reacts to profile changes.

**Tech Stack:** Kotlin, Jetpack Compose, `DynamicsProcessing`, kotlinx.serialization, JUnit, Robolectric. One Gradle module, `app`.

**Spec:** `docs/superpowers/specs/2026-12-21-sing-a-song-design.md`

## Global Constraints

- App name is exactly `sing-a-song`; application id and package `app.singasong`.
- Android only; minSdk 28 (first version with `DynamicsProcessing`).
- No accounts, analytics or `INTERNET` permission.
- No JBL logos. Setup shows: `Unofficial app. Not made or endorsed by JBL.`
- Never show tuning as active unless an effect is enabled and has control.
- Never attach to audio session 0 (the whole phone's output).
- Test sounds are generated in code.
- No emulator is available here: automated tests run on the JVM. Real sound is checked by the owner on their phone and Xtreme 3, and is reported as unverified until then.

## Review Focus

1. Another equalizer app takes control: status changes from active to a plain explanation (Task 3).
2. Bluetooth permission is refused: the app explains and offers a retry; no crash (Task 5).
3. The saved file is damaged: the app starts with defaults and keeps the damaged file as a backup (Task 2).
4. Two players announce sessions, then one closes: the other stays tuned (Task 3).
5. The active profile is deleted: another becomes active; the last profile cannot be deleted (Task 2).

## Files

All under `app/src/main/java/app/singasong/`, with tests mirrored in `app/src/test/java/app/singasong/`.

- `tuning/Tuning.kt`: bands, tone sliders, level protection
- `tuning/ListeningTest.kt`: A/B rounds
- `data/Models.kt`, `data/ProfileStore.kt`: products, profiles, saving
- `audio/SessionEffect.kt`, `audio/SessionManager.kt`: effects on players
- `audio/SongClip.kt`, `audio/ClipPlayer.kt`: generated clip
- `speaker/SpeakerReceiver.kt`, `speaker/TuningService.kt`: connection handling
- `ui/SetupScreen.kt`, `ui/TuneScreen.kt`, `ui/SingScreen.kt`, `ui/Theme.kt`, `MainActivity.kt`

---

### Task 1: Project and tuning math

**Files:** Create Gradle wrapper and build files, `.gitignore`, manifest, minimal `MainActivity.kt`, `tuning/Tuning.kt`; test `tuning/TuningTest.kt`.

**Interfaces — Produces:**
- `val BAND_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)`; `const val MAX_GAIN_DB = 10f`
- `@Serializable data class Tone(val bass: Float = 0f, val vocals: Float = 0f, val treble: Float = 0f)`
- `@Serializable data class Tuning(val bands: List<Float> = List(10) { 0f }, val tone: Tone = Tone())`
- `fun Tuning.curve(): List<Float>`; `fun preampDb(curve: List<Float>): Float`

Weights: bass `31:1, 62:1, 125:.8, 250:.3`; vocals `500:.3, 1000:.8, 2000:1, 4000:.6`; treble `4000:.3, 8000:1, 16000:1`. Curve = band + weighted tone, clamped to ±10.

- [ ] **Step 1:** Install the Android SDK command-line tools, platform and build tools outside the repo. Scaffold the project with the wrapper and mutually compatible stable versions. Run `./gradlew assembleDebug`; expect BUILD SUCCESSFUL.
- [ ] **Step 2:** Write failing tests (float tolerance 0.001):

```kotlin
flatByDefault:        Tuning().curve() == List(10) { 0f }
bassShapesLowBands:   Tuning(tone = Tone(bass = 4f)).curve().take(5) == listOf(4f, 4f, 3.2f, 1.2f, 0f)
curveIsClamped:       Tuning(bands = List(10) { 10f }, tone = Tone(bass = 10f)).curve().max() == 10f
boostLowersLevel:     preampDb(listOf(6f, -3f)) == -6f
cutsKeepLevel:        preampDb(listOf(-6f, -3f)) == 0f
```

- [ ] **Step 3:** Run `./gradlew testDebugUnitTest`; expect failure on missing names.
- [ ] **Step 4:** Implement `Tuning.kt`; rerun; expect PASS.
- [ ] **Step 5:** Commit `Add Android project and tuning math`.

### Task 2: Products and saved profiles

**Files:** Create `data/Models.kt`, `data/ProfileStore.kt`; test `data/ProfileStoreTest.kt`.

**Interfaces — Consumes:** `Tuning`. **Produces:**
- `enum class Product(val label: String) { XTREME_3("JBL Xtreme 3"), OTHER("Another JBL product") }`
- `@Serializable data class Profile(val id: String, val name: String, val tuning: Tuning)`
- `@Serializable data class Speaker(val product: Product, val address: String, val profiles: List<Profile>, val activeId: String)`
- `@Serializable data class AppData(val speakers: List<Speaker> = emptyList(), val selected: String? = null)`
- `class ProfileStore(file: File)` with `val data: StateFlow<AppData>`, `addSpeaker(product, address)`, `selectSpeaker(address)`, `addProfile(address, name, tuning): String`, `updateTuning(address, id, tuning)`, `activate(address, id)`, `deleteProfile(address, id): Boolean`

A new speaker gets one active flat profile named `Everyday`. Write to a temporary file, then rename. A damaged file is renamed with the suffix `.damaged`.

- [ ] **Step 1:** Write failing tests:

```kotlin
newSpeakerHasActiveEveryday:  profiles.single().name == "Everyday" && activeId == profiles.single().id
survivesReload:               ProfileStore(file).data.value == original.data.value
addingSpeakerTwiceKeepsProfiles: second addSpeaker(same address) leaves profiles unchanged
deletingActiveActivatesAnother:  deleteProfile(...) == true && activeId == remaining.id
lastProfileCannotBeDeleted:      deleteProfile(...) == false && profiles.size == 1
damagedFileStartsFresh:          data.value == AppData() && File("$path.damaged").exists()
```

- [ ] **Step 2:** Run the tests; expect failure. Implement; rerun; expect PASS.
- [ ] **Step 3:** Commit `Save speakers and profiles`.

### Task 3: Tuning music players

**Files:** Create `audio/SessionEffect.kt`, `audio/SessionManager.kt`; test `audio/SessionManagerTest.kt`.

**Interfaces — Consumes:** `Tuning.curve()`, `preampDb`. **Produces:**
- `interface SessionEffect { fun apply(curve: List<Float>, preampDb: Float); val hasControl: Boolean; var onControlChanged: () -> Unit; fun release() }`
- `class DynamicsEffect(sessionId: Int) : SessionEffect`
- `sealed interface TuningStatus { data object SpeakerNotConnected; data object WaitingForPlayer; data class Active(val players: Set<String>); data class Blocked(val player: String) }`
- `class SessionManager(createEffect: (Int) -> SessionEffect)` with `val status: StateFlow<TuningStatus>`, `start(tuning)`, `update(tuning)`, `open(sessionId, player)`, `close(sessionId)`, `stop()`

`DynamicsEffect` uses only the pre-EQ stage, 10 bands, with cutoffs at the geometric mean of neighbouring centres and 20000 Hz for the last; preamp is input gain. Creation errors yield `Blocked`. If any player is tuned, status is `Active` with only the tuned players.

- [ ] **Step 1:** Write failing tests with a fake effect:

```kotlin
startsWaiting:            start(t); status == WaitingForPlayer
opensAndTunes:            open(7, "music"); status == Active(setOf("music")); fake.curve == t.curve()
ignoresSessionZero:       open(0, "music"); created.isEmpty()
otherPlayerStaysTuned:    open(7, "a"); open(8, "b"); close(7); status == Active(setOf("b"))
reopeningReleasesOld:     open(7, "a"); open(7, "a"); first.released
lostControlIsReported:    fake.loseControl(); status == Blocked("music")
creationFailureIsReported: factory throws; status == Blocked("music")
updateReachesAll:         update(t2); every effect has t2.curve()
stopReleasesAll:          stop(); all released; status == SpeakerNotConnected
```

- [ ] **Step 2:** Run the tests; expect failure. Implement; rerun; expect PASS.
- [ ] **Step 3:** Commit `Tune announced player sessions`.

### Task 4: Follow the speaker connection

**Files:** Create `speaker/SpeakerReceiver.kt`, `speaker/TuningService.kt`, `SingApp.kt` (`Application` holding the single `ProfileStore` and `SessionManager`); modify the manifest; test `speaker/SpeakerTest.kt` (Robolectric).

**Interfaces — Consumes:** `ProfileStore`, `SessionManager`. **Produces:** `TuningService.start(context: Context, address: String)`; `SingApp.store`, `SingApp.sessions`.

Decisions: the receiver handles `ACTION_ACL_CONNECTED` and starts the service only for a saved address. The service is a `connectedDevice` foreground service with a quiet notification `Tuning JBL Xtreme 3`. It confirms the audio connection through the A2DP profile before calling `start`, and stops on A2DP disconnect. It registers for the `AudioEffect` open and close session broadcasts at runtime, and collects store changes so the active profile applies at once. If the audio connection has not appeared after 30 seconds, it stops.

- [ ] **Step 1:** Write failing tests:

```kotlin
savedSpeakerStartsService:     broadcast connect for saved address; nextStartedService is TuningService
unknownDeviceDoesNothing:      nextStartedService == null
missingPermissionDoesNothing:  no BLUETOOTH_CONNECT; no crash; nextStartedService == null
profileChangeReachesSessions:  activate(other); fake effect has the other profile's curve
disconnectStops:               A2DP disconnected; status == SpeakerNotConnected
```

- [ ] **Step 2:** Run the tests; expect failure. Implement; rerun; expect PASS.
- [ ] **Step 3:** Commit `Apply profiles when the speaker connects`.

### Task 5: Setup and tuning screens

**Files:** Create `ui/Theme.kt`, `ui/SetupScreen.kt`, `ui/TuneScreen.kt`; modify `MainActivity.kt`; tests `ui/SetupScreenTest.kt`, `ui/TuneScreenTest.kt` (Compose on Robolectric).

**Interfaces — Consumes:** `SingApp`, `Product`, `TuningStatus`. **Produces:** stateless `SetupScreen` and `TuneScreen` taking state and callbacks. `TuneScreen` has `onSing: () -> Unit`.

Use the frontend-design skill for the look. Setup: choose product, then choose the paired device, with names containing `Xtreme 3` first. Tune: status line, profile picker (add, delete), three tone sliders, ten band sliders (0.5 dB steps), reset, and `Sing a song`. If the speaker is already connected when the app opens, start the service.

Status copy:
- not connected: `Connect your speaker to start tuning.`
- waiting: `Speaker connected. Play or restart a song. If nothing changes, that player may not allow tuning.`
- active: `Tuning <player names>`
- blocked: `Can't tune <player>. Another equalizer or this phone may be blocking it.`

- [ ] **Step 1:** Write failing tests:

```kotlin
xtremeIsListedFirst;  unofficialNoticeIsShown
refusedPermissionOffersRetry:  "Allow Bluetooth" is shown and clickable
noPairedDevicesExplains:       "Pair your speaker in Android's Bluetooth settings first." is shown
eachStatusShowsItsCopy:        all four strings above
bassSliderReportsChange:       callback receives the new Tone.bass
lastProfileHidesDelete
slidersHaveSpokenLabels:       each of the 13 sliders has a content description
```

- [ ] **Step 2:** Run the tests; expect failure. Implement; rerun; expect PASS.
- [ ] **Step 3:** Render both screens to images on the JVM and inspect them at normal and 200% text size, light and dark.
- [ ] **Step 4:** Commit `Add setup and tuning screens`.

### Task 6: "Sing a song" and installable app

**Files:** Create `tuning/ListeningTest.kt`, `audio/SongClip.kt`, `audio/ClipPlayer.kt`, `ui/SingScreen.kt`; modify `MainActivity.kt`, `README.md`; tests `tuning/ListeningTestTest.kt`, `audio/SongClipTest.kt`, `ui/SingScreenTest.kt`.

**Interfaces — Consumes:** `Tone`, `preampDb`, `DynamicsEffect`, `ProfileStore.addProfile`. **Produces:**
- `enum class Pick { A, B, SAME }`
- `class ListeningTest(random: Random)` with `val round: Int`, `val total = 6`, `val a: Tone`, `val b: Tone`, `val result: Tone?`, `fun pick(p: Pick)`
- `fun songClip(sampleRate: Int = 44100): ShortArray`

Rounds: bass 4, vocals 3, treble 4, bass 2, vocals 1.5, treble 2 dB. One option adds the step to the current tone and the other subtracts it, in random order; `SAME` keeps the current tone. The clip is six seconds of a synthesized traditional melody with bass, a voice-like lead and hi-hat. Both options play at the lower of their two preamp levels, so loudness does not bias the choice. The clip uses its own audio session.

- [ ] **Step 1:** Write failing tests:

```kotlin
alwaysPickingMoreBass:  bass picks upward, SAME elsewhere; result == Tone(bass = 6f)
allSameStaysFlat:       result == Tone()
resultOnlyAfterSix:     null after 5 picks, non-null after 6
extraPickIsIgnored:     seventh pick leaves result unchanged
clipIsSixSecondsUnclipped: size == 264600 && peak in 10000..32000
finishingSavesProfile:  Save adds and activates a profile named "My song"
leavingStopsClip:       the player is released when the screen closes
```

- [ ] **Step 2:** Run the tests; expect failure. Implement; rerun; expect PASS.
- [ ] **Step 3:** Render and inspect the screen as in Task 5.
- [ ] **Step 4:** Write the README: what the app does, its limits, build steps, and this real-speaker checklist: link the Xtreme 3, hear a bass change in a player, switch profiles, disconnect and reconnect, finish "Sing a song".
- [ ] **Step 5:** Run `./gradlew testDebugUnitTest lintDebug assembleDebug`; expect BUILD SUCCESSFUL. Commit `Add sing-a-song listening test`, push, and send the owner the debug APK with the checklist.
