package com.doodle.core.model

/**
 * Finite-state description of a single doodle session, from trigger to
 * completion. Owned by the session orchestrator and observed by the overlay UI.
 */
sealed interface SessionState {

    /** No session in progress. */
    data object Idle : SessionState

    /** Grabbing a single screen frame via MediaProjection. */
    data object Capturing : SessionState

    /** Running OpenCV + OCR analysis on the captured frame. */
    data object Analyzing : SessionState

    /** Waiting for the user to enter a prompt or pick a reference image. */
    data class AwaitingInput(val analysis: ScreenAnalysis) : SessionState

    /** Calling the AI provider (or reading cache). [attempt] is 1-based. */
    data class Generating(val analysis: ScreenAnalysis, val attempt: Int = 1) : SessionState

    /** Showing the editable preview overlay. */
    data class Preview(
        val analysis: ScreenAnalysis,
        val plan: DoodlePlan,
        val transform: DoodleTransform,
        val fromCache: Boolean = false,
    ) : SessionState

    /** Replaying the approved doodle via the accessibility gesture engine. */
    data class Drawing(val progress: Float) : SessionState

    /** Terminal success. */
    data object Done : SessionState

    /** Recoverable error; [retryable] controls whether the UI offers a retry. */
    data class Error(
        val phase: Phase,
        val message: String,
        val retryable: Boolean = true,
    ) : SessionState {
        enum class Phase { CAPTURE, ANALYSIS, GENERATION, DRAWING, PERMISSION }
    }
}
