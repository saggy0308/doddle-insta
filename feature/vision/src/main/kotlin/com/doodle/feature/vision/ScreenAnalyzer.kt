package com.doodle.feature.vision

import android.graphics.Bitmap
import com.doodle.core.common.Log
import com.doodle.core.model.ScreenAnalysis

/**
 * Analyzes a captured frame into a small, non-sensitive [ScreenAnalysis]: canvas
 * dimensions, a best-guess "last message" target region, and a short OCR
 * snippet. The raw bitmap never leaves this call.
 */
class ScreenAnalyzer(
    private val ocr: OcrAnalyzer,
) {

    suspend fun analyze(bitmap: Bitmap): ScreenAnalysis {
        val width = bitmap.width
        val height = bitmap.height

        val blocks = ocr.recognize(bitmap)
        val target = LastMessageHeuristic.pick(blocks, width, height)

        Log.d(TAG, "Analysis: ${blocks.size} text blocks; target=${target?.box}")

        return ScreenAnalysis(
            canvasWidthPx = width,
            canvasHeightPx = height,
            targetRegion = target?.box,
            lastMessageText = target?.text?.trim()?.take(160),
        )
    }

    private companion object {
        const val TAG = "ScreenAnalyzer"
    }
}
