package com.doodle.feature.session

import com.doodle.core.common.DispatcherProvider
import com.doodle.core.common.DoodleResult
import com.doodle.core.common.Log
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.GenerationRequest
import com.doodle.core.model.ScreenAnalysis
import com.doodle.core.model.SessionState
import com.doodle.feature.ai.AiDoodleRepository
import com.doodle.feature.ai.AiRuntimeConfig
import com.doodle.feature.capture.CaptureController
import com.doodle.feature.gesture.DoodleGestureBuilder
import com.doodle.feature.gesture.GestureConfig
import com.doodle.feature.gesture.GestureExecutorHolder
import com.doodle.feature.vision.ScreenAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Orchestrates a single doodle session end to end and exposes it as a
 * [SessionState] flow. Runs outside any Activity (driven by the accessibility
 * service and observed by the overlay), so it owns an application-scoped
 * coroutine scope and serializes work through one cancellable [job].
 */
class DoodleSessionManager(
    private val captureController: CaptureController,
    private val screenAnalyzer: ScreenAnalyzer,
    private val aiRepository: AiDoodleRepository,
    private val gestureBuilder: DoodleGestureBuilder,
    private val executorHolder: GestureExecutorHolder,
    private val settingsRepository: com.doodle.core.datastore.SettingsRepository,
    private val dispatchers: DispatcherProvider,
    private val appScope: CoroutineScope,
) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private var job: Job? = null

    // Retained inputs for regeneration / retry.
    private var analysis: ScreenAnalysis? = null
    private var prompt: String = ""
    private var reference: ReferenceImage? = null
    private var seedCounter: Int = 0

    /** Entry point from the accessibility trigger. Ignored if a session is active. */
    fun onTriggerPressed() {
        when (_state.value) {
            SessionState.Idle, SessionState.Done, is SessionState.Error -> Unit
            else -> {
                Log.d(TAG, "Trigger ignored: session already active (${_state.value})")
                return
            }
        }
        startPipeline {
            reset()
            captureThenAnalyze()
        }
    }

    /** Called by the overlay once the user enters a prompt / picks an image. */
    fun submitInput(prompt: String, reference: ReferenceImage?) {
        this.prompt = prompt
        this.reference = reference
        this.seedCounter = 0
        startPipeline { generate(seed = null) }
    }

    /** Produce a fresh alternative for the same prompt. */
    fun regenerate() {
        if (analysis == null) return
        seedCounter += 1
        startPipeline { generate(seed = seedCounter) }
    }

    /** Live edit from the overlay sliders. Only meaningful in Preview. */
    fun updateTransform(transform: DoodleTransform) {
        val current = _state.value
        if (current is SessionState.Preview) {
            _state.value = current.copy(transform = transform)
        }
    }

    /** Approve the current preview and replay it inside the target app. */
    fun approve() {
        val preview = _state.value as? SessionState.Preview ?: return
        startPipeline { draw(preview) }
    }

    /** Abort the session and hide the overlay. */
    fun cancel() {
        executorHolder.executor?.cancel()
        job?.cancel()
        _state.value = SessionState.Idle
    }

    /** Retry the phase that just failed. */
    fun retry() {
        val error = _state.value as? SessionState.Error ?: return
        when (error.phase) {
            SessionState.Error.Phase.CAPTURE,
            SessionState.Error.Phase.ANALYSIS,
            SessionState.Error.Phase.PERMISSION,
            -> onTriggerPressed()

            SessionState.Error.Phase.GENERATION -> startPipeline { generate(seed = seedCounter) }
            SessionState.Error.Phase.DRAWING -> {
                // Fall back to preview so the user can re-approve.
                val a = analysis ?: return
                _state.value = SessionState.AwaitingInput(a)
            }
        }
    }

    private fun startPipeline(block: suspend () -> Unit) {
        job?.cancel()
        job = appScope.launch {
            try {
                block()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e(TAG, "Pipeline error", t)
                _state.value = SessionState.Error(
                    SessionState.Error.Phase.GENERATION,
                    t.message ?: "Something went wrong.",
                )
            }
        }
    }

    private fun reset() {
        analysis = null
        prompt = ""
        reference = null
        seedCounter = 0
    }

    private suspend fun captureThenAnalyze() {
        if (!captureController.isReady) {
            _state.value = SessionState.Error(
                SessionState.Error.Phase.PERMISSION,
                "Screen capture isn't enabled. Open the app and turn it on.",
                retryable = false,
            )
            return
        }

        _state.value = SessionState.Capturing
        val frameResult = captureController.capture()
        val frame = when (frameResult) {
            is DoodleResult.Success -> frameResult.value
            is DoodleResult.Failure -> {
                _state.value = SessionState.Error(SessionState.Error.Phase.CAPTURE, frameResult.error.message)
                return
            }
        }

        _state.value = SessionState.Analyzing
        val result = try {
            screenAnalyzer.analyze(frame.bitmap)
        } finally {
            frame.recycle()
        }
        analysis = result
        _state.value = SessionState.AwaitingInput(result)
    }

    private suspend fun generate(seed: Int?) {
        val currentAnalysis = analysis ?: return
        _state.value = SessionState.Generating(currentAnalysis, attempt = (seed ?: 0) + 1)

        val settings = settingsRepository.settings.first()
        val config = AiRuntimeConfig(
            providerType = settings.providerType,
            modelLabel = if (settings.providerType == AiProviderType.ANTHROPIC) settings.anthropicModel.id else "fake",
            cacheEnabled = settings.cacheEnabled,
        )

        val request = GenerationRequest(
            prompt = prompt,
            canvasWidthPx = currentAnalysis.canvasWidthPx,
            canvasHeightPx = currentAnalysis.canvasHeightPx,
            targetRegion = currentAnalysis.targetRegion,
            lastMessageText = currentAnalysis.lastMessageText,
            referenceImageBase64 = reference?.base64,
            referenceImageMediaType = reference?.mediaType,
            seed = seed,
        )

        when (val result = aiRepository.generate(request, config)) {
            is DoodleResult.Success -> {
                _state.value = SessionState.Preview(
                    analysis = currentAnalysis,
                    plan = result.value,
                    transform = DoodleTransform(
                        strokeWidthMultiplier = settings.defaultStrokeWidthMultiplier,
                        speedMultiplier = settings.defaultSpeedMultiplier,
                    ),
                )
            }

            is DoodleResult.Failure -> {
                _state.value = SessionState.Error(SessionState.Error.Phase.GENERATION, result.error.message)
            }
        }
    }

    private suspend fun draw(preview: SessionState.Preview) {
        val executor = executorHolder.executor
        if (executor == null || !executor.isAvailable) {
            _state.value = SessionState.Error(
                SessionState.Error.Phase.DRAWING,
                "Accessibility service isn't enabled. Turn it on in the app.",
                retryable = false,
            )
            return
        }

        _state.value = SessionState.Drawing(0f)

        val region = preview.analysis.effectiveRegion()
        val gestureConfig = GestureConfig(
            speedMultiplier = preview.transform.speedMultiplier,
            seed = System.nanoTime(),
        )
        val strokes = withContext(dispatchers.default) {
            gestureBuilder.build(preview.plan, preview.transform, region, gestureConfig)
        }

        if (strokes.isEmpty()) {
            _state.value = SessionState.Error(SessionState.Error.Phase.DRAWING, "Nothing to draw.")
            return
        }

        val result = executor.execute(strokes) { progress ->
            _state.value = SessionState.Drawing(progress)
        }

        when (result) {
            is DoodleResult.Success -> {
                _state.value = SessionState.Done
                delay(DONE_LINGER_MS)
                if (_state.value is SessionState.Done) _state.value = SessionState.Idle
            }

            is DoodleResult.Failure -> {
                _state.value = SessionState.Error(SessionState.Error.Phase.DRAWING, result.error.message)
            }
        }
    }

    private companion object {
        const val TAG = "DoodleSession"
        const val DONE_LINGER_MS = 1200L
    }
}
