# Doodle Assistant — AI-powered Instagram doodle helper

An Android app that helps you place an AI-generated, **hand-drawn-looking doodle** inside Instagram's
chat drawing mode — **without modifying Instagram**. You open a chat, enter Instagram's drawing mode,
then press **Volume Up three times**. The app captures the current screen, analyzes it on-device,
takes a natural-language prompt (e.g. *"draw a tiny dragon around the last message"*), asks an AI
model for **vector stroke commands**, shows an editable **overlay preview**, and — once you approve —
replays the doodle by simulating realistic touch gestures through an `AccessibilityService`.

---

## ⚠️ Read this first — legal, policy & ethics

This is a **personal / educational / sideload-only** project. Before using it:

1. **Instagram / Meta Terms of Service prohibit automated interaction.** Using this could get your
   account **rate-limited or banned**. You are solely responsible.
2. **It cannot be published on Google Play.** Google Play policy restricts `AccessibilityService` to
   genuine accessibility use; automating another app violates that policy. This app is for
   **sideloading only**.
3. **Screen capture is minimized.** A single frame is captured on trigger, processed in memory, and
   **never stored or uploaded**. Only minimal derived data (canvas size, a target bounding box, and a
   short OCR snippet) is sent to the AI — never the screenshot.
4. **"Natural hand motion" is a doodle-realism feature** (making the drawing look hand-drawn), not an
   anti-detection mechanism.

Every permission is opt-in and revocable from the app's setup screen.

---

## How it works

```
Volume-Up ×3  ──►  Capture one frame  ──►  On-device analysis      ──►  Prompt / image
(AccessibilityService)  (MediaProjection)     (OpenCV + ML Kit OCR)        (overlay input)
                                                                              │
                                                                              ▼
   Draw via dispatchGesture  ◄──  Approve in overlay  ◄──  AI vector strokes  (AiDoodleProvider)
   (humanized Bézier paths)       (edit size/pos/rot/…)      (Claude, structured output)
```

The doodle is a **resolution-independent vector** (`DoodlePlan` = normalized stroke polylines), so the
same result can be scaled/positioned onto any screen and replayed as smooth, slightly-imperfect finger
strokes.

---

## Architecture

MVVM + unidirectional state (`StateFlow`), Kotlin Coroutines/Flow, Hilt DI, Room + DataStore, clean
multi-module layering. Because the core UX runs **outside an Activity** (accessibility service, capture
foreground service, overlay window), a singleton `DoodleSessionManager` orchestrates everything and
exposes a `SessionState` flow that the overlay renders.

```
:app                    Application, MainActivity (setup/settings), Hilt wiring (AppModule)
:core:common            DoodleResult/DoodleError, DispatcherProvider, Geometry, SeededRandom, logging
:core:model             DoodlePlan, Stroke, DoodleTransform, ScreenAnalysis, GenerationRequest, SessionState, Settings
:core:database          Room: cache + history
:core:datastore         Settings (DataStore) + encrypted API-key store
:core:designsystem      Compose Material3 theme + shared components
:feature:ai             AiDoodleProvider, AnthropicProvider (Messages API), FakeAiDoodleProvider, cache-aware repository, prompt/schema
:feature:capture        ScreenCaptureService (foreground, mediaProjection) + CaptureController (single-frame)
:feature:vision         OpenCV init, ML Kit OCR, ScreenAnalyzer (last-message heuristic), optional LocalVectorizer
:feature:gesture        DoodleLayout (normalized→screen), MotionHumanizer, GesturePathFactory, GestureExecutor(+Holder)
:feature:accessibility  DoodleAccessibilityService (Volume-Up trigger + gesture replay), TriplePressDetector
:feature:overlay        OverlayHost (WindowManager + Compose) + preview canvas + edit controls
:feature:session        DoodleSessionManager (state machine orchestrator)
```

Dependency direction is one-way: features depend on `core`; `:accessibility` and `:overlay` depend on
`:session`; `:session` depends on the capability features. `GestureExecutor` lives in `:gesture` so the
accessibility service and session don't have to depend on each other.

See `docs/MANUAL_TESTING.md` for the end-to-end test checklist.

---

## Tech stack

Kotlin 2.0, Jetpack Compose (Material3), Hilt, Room, DataStore + Jetpack Security, Coroutines/Flow,
kotlinx.serialization, OkHttp (thin Messages-API client), ML Kit text recognition, OpenCV, Timber.
`minSdk 30` (Android 11), `compileSdk`/`targetSdk 35`.

---

## Build & run

### Prerequisites
- **Android Studio** (Ladybug or newer) with the Android SDK (API 35) installed.
- **JDK 17**.
- A physical device or emulator running **Android 11+ (API 30+)**.

### One-time: generate the Gradle wrapper JAR
This repo ships the wrapper scripts and config but **not** the binary `gradle-wrapper.jar`. Generate it
once, either by:
- **Opening the project in Android Studio** (it creates/repairs the wrapper on import), or
- Running, with a system Gradle available: `gradle wrapper --gradle-version 8.10.2`

Also create `local.properties` in the project root pointing at your SDK (Android Studio does this
automatically):
```
sdk.dir=/Users/you/Library/Android/sdk
```

### Build & test
```bash
./gradlew assembleDebug          # build the debug APK
./gradlew testDebugUnitTest      # run all JVM unit tests
./gradlew installDebug           # install on a connected device
```

### First run (setup screen)
Open the app and complete the setup checklist:
1. **Draw over other apps** (overlay permission).
2. **Accessibility service** — enable "Doodle Assistant" in Accessibility settings.
3. **Notifications** (Android 13+) — for the capture foreground-service notification.
4. **Screen capture** — grant the one-time MediaProjection consent (kept alive while enabled).
5. **API key** — paste your Anthropic API key (stored encrypted). Or switch the provider to
   **Offline demo** to try the whole flow with no network/key.

### Use it
1. Open an Instagram chat and enter its drawing mode.
2. Press **Volume Up three times** quickly.
3. Type what to doodle (e.g. *"a tiny dragon around the last message"*).
4. In the preview: **Regenerate** for alternatives, drag to reposition, adjust size/rotation/thickness/
   speed, then tap **Draw it**.

---

## Offline demo mode

Set the provider to **Offline demo** in settings (or `AiProviderType.FAKE`). `FakeAiDoodleProvider`
returns deterministic procedural doodles (smiley / star / heart / spiral) so you can exercise
trigger → capture → analyze → preview → draw with no API key or network. This is also what the
full-flow tests use.

---

## Configuration & extension

- **Settings** (persisted): provider, Anthropic model (Opus 4.8 / Haiku 4.5), cache on/off, trigger
  window, default speed & thickness.
- **Add a new AI provider**: implement `AiDoodleProvider` in `:feature:ai`, register it in the
  provider map in `app/di/AppModule.kt`, and add it to `AiProviderType`. The official Anthropic Java
  SDK can be swapped in for `AnthropicProvider` behind the same interface.
- **Tune motion**: `GestureConfig` (speed, jitter, resample spacing, segment size, seed).

---

## Security & privacy

- API key stored only in `EncryptedSharedPreferences` (Android Keystore-backed); never logged.
- Raw screenshots are never persisted or transmitted; only minimal derived text/geometry is sent.
- HTTPS only (`usesCleartextTraffic=false`); no analytics/telemetry.
- Release builds run R8 (minify + resource shrink) with keep rules for serialization/Room/OpenCV.
- The accessibility service does not harvest window content; it only observes the Volume-Up trigger and
  dispatches approved gestures.

---

## Testing

JVM unit tests cover the pure logic that matters most:
- `TriplePressDetector` (sliding window, fake clock)
- `MotionHumanizer` (deterministic, contiguous segments, duration bounds)
- `DoodleLayout` (normalized→screen mapping, scale/offset)
- `Geometry` + `SeededRandom`
- `DoodlePlan` JSON round-trip and cache-signature stability
- `AiDoodleRepository` cache read-through behavior (mocked DAO)
- `LastMessageHeuristic`

Run with `./gradlew testDebugUnitTest`. Instrumented tests (Room DAO, overlay Compose UI, gesture
dispatch) are a natural next addition — see the roadmap.

---

## Known limitations / notes

- Requires screen-capture consent to be re-granted if the capture service is stopped or the process is
  killed (Android intentionally does not let apps silently reuse a projection token).
- The "last message" bounding box is a heuristic and will be refined against real Instagram screens.
- Reference-image → doodle (uploading an image) is wired through the model (`GenerationRequest`) and the
  provider; the overlay's image picker is a Phase 2 item (text prompts work today).
- IME text entry happens in a focusable overlay window; on some OEM skins overlay IME behavior varies.

---

## Roadmap (post-MVP)

- Overlay reference-image picker + `LocalVectorizer` fast path.
- Richer OpenCV screen analysis (bubble detection) to improve targeting.
- Instrumented + Compose UI tests; screenshot tests for the preview.
- History screen (Room `HistoryDao` already present).
- Per-stroke speed-curve tuning and pressure-like width variation in preview.

---

## License

No license granted for redistribution. Personal/educational use only. You are responsible for
complying with the terms of any third-party service you interact with.
