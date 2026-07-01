package com.doodle.feature.capture

import android.graphics.Bitmap

/**
 * A single captured screen frame. The [bitmap] is held in memory only for the
 * duration of analysis and is never written to disk or transmitted. Call
 * [recycle] once analysis is done.
 */
data class CaptureFrame(
    val bitmap: Bitmap,
    val widthPx: Int,
    val heightPx: Int,
) {
    fun recycle() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

/** Physical display parameters needed to mirror the screen. */
data class DisplayMetricsInfo(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
)
