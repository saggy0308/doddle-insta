package com.doodle.core.common

import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Deterministic randomness source for the motion humanizer. Seeding it makes the
 * "natural" jitter and speed variation reproducible in unit tests while still
 * looking organic at runtime (seed from the wall clock there).
 */
class SeededRandom(seed: Long) {
    private val random = Random(seed)

    fun nextFloat(): Float = random.nextFloat()

    /** Uniform float in [min, max]. */
    fun range(min: Float, max: Float): Float = min + (max - min) * random.nextFloat()

    /** Approximately standard-normal sample via the Box–Muller transform. */
    fun gaussian(): Float {
        var u1 = random.nextDouble()
        if (u1 <= 1e-12) u1 = 1e-12
        val u2 = random.nextDouble()
        val z = sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
        return z.toFloat()
    }

    /** Gaussian scaled by [stdDev], centered at 0. Useful for positional jitter. */
    fun jitter(stdDev: Float): Float = gaussian() * stdDev
}
