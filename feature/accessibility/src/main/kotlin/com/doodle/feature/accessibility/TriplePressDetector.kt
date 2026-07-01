package com.doodle.feature.accessibility

/**
 * Detects N presses within a sliding time window. Pure and clock-injectable so
 * it can be unit-tested deterministically (the service supplies a monotonic
 * clock at runtime).
 */
class TriplePressDetector(
    private val requiredCount: Int = 3,
    initialWindowMs: Long = 1200L,
    private val now: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    @Volatile
    var windowMs: Long = initialWindowMs

    private val timestamps = ArrayDeque<Long>()

    /** Record a press; returns true exactly when it completes the pattern. */
    @Synchronized
    fun onPress(): Boolean {
        val t = now()
        timestamps.addLast(t)
        while (timestamps.isNotEmpty() && t - timestamps.first() > windowMs) {
            timestamps.removeFirst()
        }
        return if (timestamps.size >= requiredCount) {
            timestamps.clear()
            true
        } else {
            false
        }
    }

    @Synchronized
    fun reset() = timestamps.clear()
}
