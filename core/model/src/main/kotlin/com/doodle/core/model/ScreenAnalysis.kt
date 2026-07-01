package com.doodle.core.model

/** An axis-aligned rectangle in device pixels. */
data class RectPx(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2

    fun isValid(): Boolean = width > 0 && height > 0
}

/**
 * Result of on-device analysis of a captured screen frame. Deliberately small:
 * it carries only derived, non-sensitive data (dimensions, a target region,
 * and an optional short text snippet), never the raw screenshot.
 *
 * @param targetRegion best-guess bounding box of "the last message" (or null if
 *   none could be identified — the doodle then targets the full canvas).
 * @param lastMessageText short OCR snippet of the last message, used only to
 *   give the AI spatial/semantic context. May be null.
 */
data class ScreenAnalysis(
    val canvasWidthPx: Int,
    val canvasHeightPx: Int,
    val targetRegion: RectPx?,
    val lastMessageText: String?,
) {
    val canvasAspect: Float
        get() = if (canvasHeightPx == 0) 1f else canvasWidthPx.toFloat() / canvasHeightPx

    /** The region a doodle should be laid out over: the target box or the whole canvas. */
    fun effectiveRegion(): RectPx =
        targetRegion?.takeIf { it.isValid() }
            ?: RectPx(0, 0, canvasWidthPx, canvasHeightPx)
}
