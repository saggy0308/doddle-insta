# Manual end-to-end testing checklist

Because the core flow spans a screen-capture service, an accessibility service, and a system overlay,
some verification must be done on a real device/emulator (API 30+). Use **Offline demo** mode first to
validate everything except the network call.

## 0. Build
- [ ] `./gradlew testDebugUnitTest` passes.
- [ ] `./gradlew installDebug` installs on the device.

## 1. Permissions (setup screen)
- [ ] "Draw over other apps" → grants and shows **Enabled** after returning.
- [ ] "Accessibility service" → enabling "Doodle Assistant" shows **Enabled**.
- [ ] "Notifications" (Android 13+) → allow; shows **Enabled**.
- [ ] "Screen capture" → consent dialog appears; after granting, an ongoing capture notification shows
      and the row reads **Enabled**. "Turn off screen capture" removes it.

## 2. Offline demo flow (no key/network)
- [ ] Settings → Provider = **Offline demo**.
- [ ] Open any app with a drawable surface (a notes/drawing app) as a stand-in.
- [ ] Press **Volume Up ×3** → overlay input panel appears (volume still changes normally).
- [ ] Enter a prompt → a doodle preview renders.
- [ ] **Regenerate** produces different shapes; sliders change size/rotation/thickness live; dragging
      moves the doodle.
- [ ] **Draw it** → the overlay becomes pass-through and strokes are drawn onto the app beneath, with a
      visible progress bar; ends and the overlay disappears.
- [ ] **Cancel** at any stage dismisses the overlay and returns to idle.

## 3. Live flow (Anthropic)
- [ ] Enter a valid API key; Provider = **Claude (cloud)**; pick a model.
- [ ] Trigger over an Instagram chat in drawing mode; enter a prompt; confirm a plausible vector doodle
      is generated, previewed, and drawn.
- [ ] Trigger the same prompt again → served from cache (fast, no spinner delay) when caching is on.

## 4. Error handling
- [ ] Wrong/empty API key → generation shows an auth error with **Dismiss**.
- [ ] Airplane mode → generation shows a network error; **Retry** works after reconnecting.
- [ ] Trigger with screen capture disabled → clear "enable screen capture" error.
- [ ] Trigger with accessibility disabled → approve shows "enable accessibility" error.

## 5. Regressions to watch
- [ ] Volume buttons still adjust volume normally (trigger is non-consuming).
- [ ] Injected strokes land on Instagram, not the overlay, during drawing (pass-through works).
- [ ] No screenshot is written to storage; logs contain no raw OCR text or API key.
