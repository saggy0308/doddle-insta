package com.doodle.feature.vision

import com.doodle.core.common.Log
import org.opencv.android.OpenCVLoader

/**
 * Lazily loads the bundled OpenCV native libraries on first use (not at app
 * startup) so startup time and idle memory stay low. Thread-safe and idempotent.
 */
object OpenCvInitializer {

    @Volatile private var initialized = false

    @Synchronized
    fun ensureInitialized(): Boolean {
        if (initialized) return true
        initialized = try {
            OpenCVLoader.initLocal().also {
                if (!it) Log.e(TAG, "OpenCVLoader.initLocal() returned false")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "OpenCV failed to load", t)
            false
        }
        return initialized
    }

    private const val TAG = "OpenCvInitializer"
}
