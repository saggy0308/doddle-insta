package com.doodle.feature.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.doodle.core.common.DoodleError
import com.doodle.core.common.DoodleResult
import com.doodle.core.common.Log
import com.doodle.core.datastore.SettingsRepository
import com.doodle.feature.gesture.GestureExecutor
import com.doodle.feature.gesture.GestureExecutorHolder
import com.doodle.feature.gesture.HumanizedStroke
import com.doodle.feature.session.DoodleSessionManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * The one component that can both (a) observe the Volume-Up triple-press trigger
 * (via [onKeyEvent], non-consuming) and (b) replay a doodle as real touch
 * gestures (via [dispatchGesture]). It registers itself as the shared
 * [GestureExecutor] so the session orchestrator can drive it.
 */
@AndroidEntryPoint
class DoodleAccessibilityService : AccessibilityService(), GestureExecutor {

    @Inject lateinit var sessionManager: DoodleSessionManager
    @Inject lateinit var executorHolder: GestureExecutorHolder
    @Inject lateinit var settingsRepository: SettingsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val detector = TriplePressDetector(now = { SystemClock.uptimeMillis() })

    @Volatile private var cancelled = false
    @Volatile private var connected = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        executorHolder.executor = this
        // Keep the trigger window in sync with settings.
        scope.launch {
            settingsRepository.settings.collectLatest { detector.windowMs = it.triggerWindowMs }
        }
        Log.i(TAG, "Accessibility service connected")
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP &&
            event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0
        ) {
            if (detector.onPress()) {
                Log.i(TAG, "Triple Volume-Up detected → starting session")
                scope.launch { sessionManager.onTriggerPressed() }
            }
        }
        // Never consume — normal volume behavior must continue to work.
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* not used */ }

    override fun onInterrupt() { cancel() }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        connected = false
        if (executorHolder.executor === this) executorHolder.executor = null
        scope.cancel()
    }

    // --- GestureExecutor ---

    override val isAvailable: Boolean get() = connected

    override fun cancel() {
        cancelled = true
    }

    override suspend fun execute(
        strokes: List<HumanizedStroke>,
        onProgress: (Float) -> Unit,
    ): DoodleResult<Unit> {
        if (!connected) return DoodleResult.failure(DoodleError.Permission("Accessibility service is not connected."))
        if (strokes.isEmpty()) return DoodleResult.success(Unit)

        cancelled = false
        var completed = 0
        for (stroke in strokes) {
            if (cancelled) return DoodleResult.failure(DoodleError.Unknown("Drawing cancelled."))
            val ok = drawStroke(stroke)
            if (!ok) {
                return DoodleResult.failure(DoodleError.Unknown("A gesture was cancelled by the system."))
            }
            completed++
            onProgress(completed.toFloat() / strokes.size)
            // Brief, slightly-varying lift between separate strokes.
            delay(INTER_STROKE_PAUSE_MS)
        }
        return DoodleResult.success(Unit)
    }

    /** Draw one continuous stroke by chaining its segments with continueStroke. */
    private suspend fun drawStroke(segments: HumanizedStroke): Boolean {
        var previous: GestureDescription.StrokeDescription? = null
        for ((index, segment) in segments.withIndex()) {
            if (cancelled) return false
            val willContinue = index < segments.lastIndex
            val duration = segment.durationMs.coerceAtLeast(1L)
            val stroke = previous?.continueStroke(segment.path, 0, duration, willContinue)
                ?: GestureDescription.StrokeDescription(segment.path, 0, duration, willContinue)

            val description = GestureDescription.Builder().addStroke(stroke).build()
            if (!dispatchOne(description)) return false
            previous = stroke
        }
        return true
    }

    private suspend fun dispatchOne(description: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val callback = object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            }
            val started = dispatchGesture(description, callback, null)
            if (!started && cont.isActive) cont.resume(false)
        }

    private companion object {
        const val TAG = "DoodleA11yService"
        const val INTER_STROKE_PAUSE_MS = 90L
    }
}
