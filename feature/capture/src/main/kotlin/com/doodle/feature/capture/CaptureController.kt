package com.doodle.feature.capture

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.HandlerThread
import com.doodle.core.common.DoodleError
import com.doodle.core.common.DoodleResult
import com.doodle.core.common.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Holds the live [MediaProjection] (obtained and legitimized by
 * [ScreenCaptureService]) and grabs a single frame on demand. The projection is
 * kept alive while the service runs so the trigger never re-prompts for consent;
 * each capture spins up a one-shot [VirtualDisplay] + [ImageReader] and tears it
 * down immediately to keep battery/memory low.
 *
 * Provided as a Hilt @Singleton by the app so both the service and the session
 * layer share one instance.
 */
class CaptureController {

    @Volatile private var projection: MediaProjection? = null
    @Volatile private var metrics: DisplayMetricsInfo? = null

    val isReady: Boolean get() = projection != null && metrics != null

    /** Called by the service once the projection has been obtained. */
    fun onProjectionReady(projection: MediaProjection, metrics: DisplayMetricsInfo) {
        this.projection = projection
        this.metrics = metrics
        Log.i(TAG, "Projection ready (${metrics.widthPx}x${metrics.heightPx}@${metrics.densityDpi})")
    }

    /** Called by the service when the projection stops (user revoked / service killed). */
    fun onProjectionStopped() {
        projection = null
        metrics = null
        Log.i(TAG, "Projection stopped")
    }

    /** Grabs one frame, or a [DoodleError.Capture] failure. Never throws. */
    suspend fun capture(timeoutMs: Long = DEFAULT_TIMEOUT_MS): DoodleResult<CaptureFrame> {
        val proj = projection
        val info = metrics
        if (proj == null || info == null) {
            return DoodleResult.failure(
                DoodleError.Capture("Screen capture isn't active. Enable it in the app first."),
            )
        }
        return withTimeoutOrNull(timeoutMs) { captureOnce(proj, info) }
            ?: DoodleResult.failure(DoodleError.Capture("Screen capture timed out."))
    }

    private suspend fun captureOnce(
        proj: MediaProjection,
        info: DisplayMetricsInfo,
    ): DoodleResult<CaptureFrame> = suspendCancellableCoroutine { cont ->
        val thread = HandlerThread("doodle-capture").apply { start() }
        val handler = Handler(thread.looper)
        val reader = ImageReader.newInstance(info.widthPx, info.heightPx, PixelFormat.RGBA_8888, 2)
        var virtualDisplay: VirtualDisplay? = null
        var settled = false

        fun cleanup() {
            runCatching { virtualDisplay?.release() }
            runCatching { reader.close() }
            thread.quitSafely()
        }

        reader.setOnImageAvailableListener({ r ->
            if (settled) return@setOnImageAvailableListener
            val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val frame = imageToFrame(image, info.widthPx, info.heightPx)
                settled = true
                cont.resume(DoodleResult.success(frame))
            } catch (e: Exception) {
                settled = true
                cont.resume(DoodleResult.failure(DoodleError.Capture("Failed to read frame.", e)))
            } finally {
                runCatching { image.close() }
                cleanup()
            }
        }, handler)

        try {
            virtualDisplay = proj.createVirtualDisplay(
                "doodle-capture",
                info.widthPx,
                info.heightPx,
                info.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler,
            )
        } catch (e: Exception) {
            settled = true
            cleanup()
            cont.resume(DoodleResult.failure(DoodleError.Capture("Could not start screen capture.", e)))
            return@suspendCancellableCoroutine
        }

        cont.invokeOnCancellation { if (!settled) cleanup() }
    }

    private fun imageToFrame(image: Image, width: Int, height: Int): CaptureFrame {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val bufferWidth = width + rowPadding / pixelStride

        val padded = Bitmap.createBitmap(bufferWidth, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)

        val bitmap = if (bufferWidth != width) {
            Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
        } else {
            padded
        }
        return CaptureFrame(bitmap, width, height)
    }

    private companion object {
        const val TAG = "CaptureController"
        const val DEFAULT_TIMEOUT_MS = 3000L
    }
}
