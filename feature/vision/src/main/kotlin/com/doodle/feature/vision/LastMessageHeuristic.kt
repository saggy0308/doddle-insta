package com.doodle.feature.vision

/**
 * Pure heuristic for picking the "last message" bounding box from OCR blocks.
 * Extracted from [ScreenAnalyzer] so it can be unit-tested without Android/ML Kit.
 *
 * Strategy: ignore blocks in the top header band and the bottom toolbar band,
 * then choose the block that sits lowest on screen (largest bottom edge) — that
 * is typically the most recent message just above Instagram's drawing toolbar.
 */
object LastMessageHeuristic {

    private const val TOP_BAND_FRACTION = 0.10f
    private const val BOTTOM_BAND_FRACTION = 0.85f

    fun pick(blocks: List<OcrBlock>, screenWidth: Int, screenHeight: Int): OcrBlock? {
        if (blocks.isEmpty() || screenHeight <= 0) return null
        val topLimit = screenHeight * TOP_BAND_FRACTION
        val bottomLimit = screenHeight * BOTTOM_BAND_FRACTION
        return blocks
            .filter { it.box.isValid() && it.box.top > topLimit && it.box.bottom < bottomLimit }
            .maxByOrNull { it.box.bottom }
    }
}
