package com.doodle.feature.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.doodle.core.common.Log
import com.doodle.core.model.SessionState
import com.doodle.feature.session.DoodleSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Owns the system overlay window that shows the doodle preview + controls over
 * Instagram. Observes [DoodleSessionManager.state] and:
 *  - adds the window whenever a session is active, removes it when Idle;
 *  - makes the window pass-through (not focusable/touchable) while *drawing* so
 *    the injected gestures land on Instagram, and interactive otherwise.
 *
 * Provided as a Hilt @Singleton and attached for the process lifetime by the
 * Application.
 */
class OverlayHost(
    private val context: Context,
    private val sessionManager: DoodleSessionManager,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }

    private var composeView: ComposeView? = null
    private var added = false
    private var drawingMode = false

    fun attach(scope: CoroutineScope) {
        // All WindowManager / ComposeView operations must run on the main thread.
        scope.launch(Dispatchers.Main.immediate) {
            sessionManager.state.collect { state -> render(state) }
        }
    }

    private fun render(state: SessionState) {
        if (state is SessionState.Idle) {
            remove()
            return
        }
        ensureAdded()
        applyInteractionMode(isDrawing = state is SessionState.Drawing)
    }

    private fun ensureAdded() {
        if (added) return
        if (!canDrawOverlay()) {
            Log.w(TAG, "Overlay permission missing; cannot show preview")
            return
        }
        val view = composeView ?: createComposeView().also { composeView = it }
        lifecycleOwner.onResume()
        runCatching {
            windowManager.addView(view, buildParams(isDrawing = false))
            added = true
            drawingMode = false
        }.onFailure { Log.e(TAG, "addView failed", it) }
    }

    private fun remove() {
        if (!added) return
        composeView?.let { runCatching { windowManager.removeView(it) } }
        lifecycleOwner.onPause()
        added = false
    }

    private fun applyInteractionMode(isDrawing: Boolean) {
        if (!added || isDrawing == drawingMode) return
        val view = composeView ?: return
        runCatching {
            windowManager.updateViewLayout(view, buildParams(isDrawing))
            drawingMode = isDrawing
        }
    }

    private fun createComposeView(): ComposeView = ComposeView(context).apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setContent { OverlayRoot(sessionManager) }
    }

    private fun buildParams(isDrawing: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (isDrawing) {
            // Let injected strokes reach Instagram beneath us.
            flags = flags or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        )
    }

    private fun canDrawOverlay(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(context)
        } else {
            true
        }

    private companion object {
        const val TAG = "OverlayHost"
    }
}
