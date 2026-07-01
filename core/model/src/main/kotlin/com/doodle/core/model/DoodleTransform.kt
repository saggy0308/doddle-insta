package com.doodle.core.model

import kotlinx.serialization.Serializable

/**
 * User-adjustable transform applied to a [DoodlePlan] in the overlay preview
 * before it is drawn. Kept separate from the plan so regenerating the plan does
 * not reset the user's size/position/rotation tweaks.
 *
 * @param offsetXFraction horizontal shift as a fraction of the target region
 *   width (positive = right). Applied after scaling/rotation.
 * @param offsetYFraction vertical shift as a fraction of the target region
 *   height (positive = down).
 * @param scale uniform scale about the doodle centroid (1.0 = fit target region).
 * @param rotationDegrees clockwise rotation about the centroid, in degrees.
 * @param strokeWidthMultiplier multiplies each stroke's normalized width.
 * @param speedMultiplier multiplies the base drawing speed (higher = faster).
 */
@Serializable
data class DoodleTransform(
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val strokeWidthMultiplier: Float = 1f,
    val speedMultiplier: Float = 1f,
) {
    companion object {
        val DEFAULT = DoodleTransform()

        // Sensible clamp ranges for the overlay sliders.
        val SCALE_RANGE = 0.2f..3f
        val ROTATION_RANGE = -180f..180f
        val STROKE_WIDTH_RANGE = 0.3f..4f
        val SPEED_RANGE = 0.3f..3f
        val OFFSET_RANGE = -1f..1f
    }
}
