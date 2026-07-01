package com.doodle.core.common

import timber.log.Timber

/**
 * Thin logging facade over Timber with helpers that make it hard to
 * accidentally log sensitive data. Screen frames, API keys, and full OCR text
 * must never reach the log; use [redact] for anything user-derived.
 */
object Log {
    fun d(tag: String, message: String) = Timber.tag(tag).d(message)
    fun i(tag: String, message: String) = Timber.tag(tag).i(message)
    fun w(tag: String, message: String, t: Throwable? = null) = Timber.tag(tag).w(t, message)
    fun e(tag: String, message: String, t: Throwable? = null) = Timber.tag(tag).e(t, message)

    /**
     * Reduces free text to a safe fingerprint for logs: length + first few
     * characters only. Never log full OCR output or prompts verbatim in release.
     */
    fun redact(text: String?): String {
        if (text.isNullOrEmpty()) return "<empty>"
        val head = text.take(6).replace(Regex("\\s+"), " ")
        return "len=${text.length}, head=\"$head…\""
    }
}
