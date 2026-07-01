package com.doodle.feature.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.RectPx
import com.doodle.feature.gesture.DoodleLayout

/**
 * Draws the transformed doodle exactly where it will be replayed, using the same
 * [DoodleLayout] the gesture engine uses — so the preview matches the result.
 * Dragging moves the doodle (reported as a fractional offset delta).
 */
@Composable
fun PreviewCanvas(
    plan: DoodlePlan,
    transform: DoodleTransform,
    region: RectPx,
    strokeColor: Color,
    onOffsetDelta: (dxFraction: Float, dyFraction: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(plan, region) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val w = region.width.coerceAtLeast(1)
                    val h = region.height.coerceAtLeast(1)
                    onOffsetDelta(dragAmount.x / w, dragAmount.y / h)
                }
            },
    ) {
        val strokes = DoodleLayout.map(plan, transform, region)
        val baseWidth = (minOf(region.width, region.height) * 0.012f * transform.strokeWidthMultiplier)
            .coerceAtLeast(2f)
        strokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(width = baseWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}
