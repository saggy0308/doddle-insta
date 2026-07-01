package com.doodle.feature.vision

import android.graphics.Bitmap
import com.doodle.core.common.Log
import com.doodle.core.model.RectPx
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** One recognized text block with its bounding box in device pixels. */
data class OcrBlock(val box: RectPx, val text: String)

/**
 * Thin wrapper over ML Kit on-device Latin text recognition. Runs entirely on
 * the device; nothing is uploaded. Failures degrade gracefully to an empty list.
 */
class OcrAnalyzer {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognize(bitmap: Bitmap): List<OcrBlock> = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { text ->
                val blocks = text.textBlocks.mapNotNull { block ->
                    block.boundingBox?.let { r ->
                        OcrBlock(RectPx(r.left, r.top, r.right, r.bottom), block.text)
                    }
                }
                if (cont.isActive) cont.resume(blocks)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "OCR failed", e)
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    private companion object {
        const val TAG = "OcrAnalyzer"
    }
}
