package com.doodle.feature.session

/**
 * A user-supplied reference image, already decoded to base64. The app layer is
 * responsible for reading the picked Uri and encoding it (keeping content
 * resolvers and I/O out of the session core).
 */
data class ReferenceImage(
    val base64: String,
    val mediaType: String,
)
