package com.doodle.feature.vision

import com.doodle.core.model.RectPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastMessageHeuristicTest {

    private fun block(top: Int, bottom: Int, text: String) =
        OcrBlock(RectPx(100, top, 600, bottom), text)

    @Test
    fun `picks the lowest block within the safe band`() {
        val blocks = listOf(
            block(300, 340, "hi"),
            block(700, 760, "last message"),
            block(500, 540, "middle"),
        )
        val picked = LastMessageHeuristic.pick(blocks, screenWidth = 1000, screenHeight = 2000)
        assertEquals("last message", picked?.text)
    }

    @Test
    fun `ignores blocks in the top header band`() {
        val blocks = listOf(block(50, 90, "header")) // top < 10% of 2000
        assertNull(LastMessageHeuristic.pick(blocks, 1000, 2000))
    }

    @Test
    fun `ignores blocks in the bottom toolbar band`() {
        val blocks = listOf(block(1900, 1980, "toolbar")) // bottom > 85% of 2000
        assertNull(LastMessageHeuristic.pick(blocks, 1000, 2000))
    }

    @Test
    fun `returns null for empty input`() {
        assertNull(LastMessageHeuristic.pick(emptyList(), 1000, 2000))
    }
}
