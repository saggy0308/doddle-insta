package com.doodle.feature.vision

import android.graphics.Bitmap
import com.doodle.core.common.Log
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.Stroke
import com.doodle.core.model.StrokePoint
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * OpenCV-based edge→contour→polyline vectorizer. Converts a reference image into
 * a clean set of normalized strokes entirely on-device.
 *
 * This is an OPTIONAL utility. The default generation path is the cloud provider
 * (per project config); this exists for a fast, offline reference-image path and
 * as a demonstration of the on-device OpenCV pipeline described in the plan.
 */
class LocalVectorizer {

    /**
     * @return a [DoodlePlan] of the strongest [maxStrokes] contours, or null if
     *   OpenCV is unavailable or nothing was detected.
     */
    fun vectorize(
        bitmap: Bitmap,
        maxStrokes: Int = 14,
        simplifyEpsilonFraction: Double = 0.01,
    ): DoodlePlan? {
        if (!OpenCvInitializer.ensureInitialized()) return null

        val src = Mat()
        val gray = Mat()
        val edges = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()
        try {
            Utils.bitmapToMat(bitmap, src)
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, gray, Size(5.0, 5.0), 0.0)
            Imgproc.Canny(gray, edges, 60.0, 160.0)
            Imgproc.findContours(
                edges,
                contours,
                hierarchy,
                Imgproc.RETR_EXTERNAL,
                Imgproc.CHAIN_APPROX_SIMPLE,
            )

            val w = bitmap.width.toFloat().coerceAtLeast(1f)
            val h = bitmap.height.toFloat().coerceAtLeast(1f)

            val strokes = contours
                .sortedByDescending { Imgproc.contourArea(it) }
                .take(maxStrokes)
                .mapNotNull { contour -> contourToStroke(contour, w, h, simplifyEpsilonFraction) }

            return if (strokes.isEmpty()) {
                null
            } else {
                DoodlePlan(canvasAspect = w / h, strokes = strokes)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Vectorization failed", t)
            return null
        } finally {
            src.release(); gray.release(); edges.release(); hierarchy.release()
            contours.forEach { it.release() }
        }
    }

    private fun contourToStroke(
        contour: MatOfPoint,
        w: Float,
        h: Float,
        epsilonFraction: Double,
    ): Stroke? {
        val curve = MatOfPoint2f(*contour.toArray())
        val approx = MatOfPoint2f()
        try {
            val perimeter = Imgproc.arcLength(curve, true)
            Imgproc.approxPolyDP(curve, approx, epsilonFraction * perimeter, true)
            val points = approx.toArray().map { StrokePoint((it.x / w).toFloat(), (it.y / h).toFloat()) }
            return if (points.size >= 2) Stroke(points = points, width = 0.012f) else null
        } finally {
            curve.release(); approx.release()
        }
    }

    private companion object {
        const val TAG = "LocalVectorizer"
    }
}
