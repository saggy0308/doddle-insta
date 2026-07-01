package com.doodle.feature.gesture

import com.doodle.core.common.DoodleResult

/**
 * Replays humanized strokes as real touch gestures. Implemented by the
 * accessibility service (the only component that can dispatch gestures) and
 * consumed by the session orchestrator via [GestureExecutorHolder] — this
 * interface lives in :feature:gesture so neither module has to depend on the
 * other directly.
 */
interface GestureExecutor {
    val isAvailable: Boolean

    /**
     * Draw every stroke sequentially, reporting fractional progress in [0, 1].
     * Never throws; returns a structured failure instead.
     */
    suspend fun execute(
        strokes: List<HumanizedStroke>,
        onProgress: (Float) -> Unit = {},
    ): DoodleResult<Unit>

    /** Request cancellation of an in-flight replay (best effort). */
    fun cancel()
}

/**
 * Shared handoff point. The accessibility service registers itself here when
 * connected; the session layer reads [executor] when it needs to draw.
 * Provided as a Hilt @Singleton.
 */
class GestureExecutorHolder {
    @Volatile
    var executor: GestureExecutor? = null

    val isReady: Boolean get() = executor?.isAvailable == true
}
