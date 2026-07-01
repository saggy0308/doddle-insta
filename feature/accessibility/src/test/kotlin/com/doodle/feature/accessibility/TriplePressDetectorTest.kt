package com.doodle.feature.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriplePressDetectorTest {

    private class FakeClock(var t: Long = 0L) {
        fun now(): Long = t
    }

    @Test
    fun `three presses within window trigger`() {
        val clock = FakeClock()
        val detector = TriplePressDetector(requiredCount = 3, initialWindowMs = 1000, now = clock::now)

        clock.t = 0; assertFalse(detector.onPress())
        clock.t = 200; assertFalse(detector.onPress())
        clock.t = 400; assertTrue(detector.onPress())
    }

    @Test
    fun `presses spread beyond window do not trigger`() {
        val clock = FakeClock()
        val detector = TriplePressDetector(requiredCount = 3, initialWindowMs = 1000, now = clock::now)

        clock.t = 0; assertFalse(detector.onPress())
        clock.t = 1500; assertFalse(detector.onPress()) // first fell out of window
        clock.t = 2400; assertFalse(detector.onPress()) // only 2 within window
    }

    @Test
    fun `detector resets after a successful trigger`() {
        val clock = FakeClock()
        val detector = TriplePressDetector(requiredCount = 3, initialWindowMs = 1000, now = clock::now)

        clock.t = 0; detector.onPress()
        clock.t = 100; detector.onPress()
        clock.t = 200; assertTrue(detector.onPress())
        // Next single press should not immediately re-trigger.
        clock.t = 300; assertFalse(detector.onPress())
    }

    @Test
    fun `window is a sliding window`() {
        val clock = FakeClock()
        val detector = TriplePressDetector(requiredCount = 3, initialWindowMs = 500, now = clock::now)

        clock.t = 0; assertFalse(detector.onPress())
        clock.t = 600; assertFalse(detector.onPress()) // first evicted
        clock.t = 700; assertFalse(detector.onPress()) // 2 in window
        clock.t = 800; assertTrue(detector.onPress())  // 3 in window (600,700,800)
    }
}
