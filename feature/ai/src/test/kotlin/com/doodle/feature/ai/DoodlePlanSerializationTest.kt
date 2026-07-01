package com.doodle.feature.ai

import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.Stroke
import com.doodle.core.model.StrokePoint
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DoodlePlanSerializationTest {

    @Test
    fun `round trips through json`() {
        val plan = DoodlePlan(
            canvasAspect = 0.75f,
            strokes = listOf(
                Stroke(points = listOf(StrokePoint(0.1f, 0.2f), StrokePoint(0.3f, 0.4f)), width = 0.02f),
            ),
        )
        val json = DoodleJson.encodeToString(plan)
        val decoded = DoodleJson.decodeFromString<DoodlePlan>(json)
        assertEquals(plan, decoded)
    }

    @Test
    fun `parses model-style json with extra unknown fields`() {
        val raw = """
            {
              "canvasAspect": 1.0,
              "strokes": [
                { "width": 0.012, "points": [ {"x":0.1,"y":0.1}, {"x":0.9,"y":0.9} ], "note": "ignored" }
              ],
              "meta": "ignored too"
            }
        """.trimIndent()
        val plan = DoodleJson.decodeFromString<DoodlePlan>(raw)
        assertTrue(plan.isDrawable)
        assertEquals(1, plan.strokes.size)
        assertEquals(2, plan.strokes.first().points.size)
    }

    @Test
    fun `empty strokes is not drawable`() {
        val plan = DoodleJson.decodeFromString<DoodlePlan>("""{"canvasAspect":1.0,"strokes":[]}""")
        assertTrue(!plan.isDrawable)
    }
}
