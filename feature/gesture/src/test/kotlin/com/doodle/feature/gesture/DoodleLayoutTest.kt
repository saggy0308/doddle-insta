package com.doodle.feature.gesture

import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.RectPx
import com.doodle.core.model.Stroke
import com.doodle.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DoodleLayoutTest {

    private val squarePlan = DoodlePlan(
        canvasAspect = 1f,
        strokes = listOf(
            Stroke(
                points = listOf(
                    StrokePoint(0f, 0f),
                    StrokePoint(1f, 0f),
                    StrokePoint(1f, 1f),
                    StrokePoint(0f, 1f),
                ),
            ),
        ),
    )
    private val region = RectPx(0, 0, 1000, 1000)

    @Test
    fun `default transform centers doodle in region`() {
        val mapped = DoodleLayout.map(squarePlan, DoodleTransform.DEFAULT, region).first()
        // FILL_FRACTION 0.9 -> 900x900 box centered, so (0,0) -> (50,50).
        assertEquals(50f, mapped[0].x, 1f)
        assertEquals(50f, mapped[0].y, 1f)
        assertEquals(950f, mapped[2].x, 1f)
        assertEquals(950f, mapped[2].y, 1f)
    }

    @Test
    fun `all mapped points stay within the region for scale 1`() {
        val mapped = DoodleLayout.map(squarePlan, DoodleTransform.DEFAULT, region).flatten()
        assertTrue(mapped.all { it.x in 0f..1000f && it.y in 0f..1000f })
    }

    @Test
    fun `offset shifts the doodle`() {
        val shifted = DoodleLayout.map(
            squarePlan,
            DoodleTransform(offsetXFraction = 0.1f),
            region,
        ).first()
        // +0.1 * regionWidth(1000) = +100px.
        assertEquals(150f, shifted[0].x, 1f)
    }

    @Test
    fun `scale grows the doodle about the centroid`() {
        val scaled = DoodleLayout.map(squarePlan, DoodleTransform(scale = 2f), region).first()
        // Centroid is (500,500); (50,50) scaled by 2 about centroid -> (-400,-400).
        assertEquals(-400f, scaled[0].x, 1f)
        assertEquals(-400f, scaled[0].y, 1f)
    }

    @Test
    fun `empty plan yields no strokes`() {
        val mapped = DoodleLayout.map(DoodlePlan(strokes = emptyList()), DoodleTransform.DEFAULT, region)
        assertTrue(mapped.isEmpty())
    }
}
