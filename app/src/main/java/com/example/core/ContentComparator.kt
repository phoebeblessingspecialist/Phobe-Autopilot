package com.example.core

import java.security.MessageDigest
import kotlin.math.abs

data class ContentDiffResult(
    val currentHash: String,
    val changed: Boolean,
    val summary: String,
    val similarityPercent: Int,
)

object ContentComparator {
    private val SCRIPT_STYLE_REGEX = Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>")
    private val COMMENT_REGEX = Regex("(?s)<!--.*?-->")
    private val TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeHtmlToText(html: String): String {
        return html
            .replace(COMMENT_REGEX, " ")
            .replace(SCRIPT_STYLE_REGEX, " ")
            .replace(TAG_REGEX, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    fun computeHash(normalizedText: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(normalizedText.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun compare(
        previousHash: String?,
        previousText: String?,
        currentHtmlOrText: String,
        isRawHtml: Boolean = true,
    ): ContentDiffResult {
        val currentText = if (isRawHtml) normalizeHtmlToText(currentHtmlOrText) else currentHtmlOrText.replace(WHITESPACE_REGEX, " ").trim()
        val currentHash = computeHash(currentText)

        if (previousHash.isNullOrBlank()) {
            return ContentDiffResult(
                currentHash = currentHash,
                changed = false,
                summary = "Baseline snapshot recorded (${currentText.length} chars).",
                similarityPercent = 100,
            )
        }

        if (previousHash == currentHash) {
            return ContentDiffResult(
                currentHash = currentHash,
                changed = false,
                summary = "No content changes detected.",
                similarityPercent = 100,
            )
        }

        val similarity = if (!previousText.isNullOrBlank()) {
            tokenSimilarityPercent(previousText, currentText)
        } else {
            0
        }

        val charDelta = previousText?.let { currentText.length - it.length }
        val deltaText = when {
            charDelta == null -> "Snapshot hash updated"
            charDelta > 0 -> "+$charDelta chars"
            charDelta < 0 -> "${charDelta} chars"
            else -> "Text modified (${abs(100 - similarity)}% different)"
        }

        return ContentDiffResult(
            currentHash = currentHash,
            changed = true,
            summary = "Content changed: $deltaText · ${similarity}% match",
            similarityPercent = similarity,
        )
    }

    private fun tokenSimilarityPercent(a: String, b: String): Int {
        val setA = a.lowercase().split(" ").filter { it.length > 2 }.toSet()
        val setB = b.lowercase().split(" ").filter { it.length > 2 }.toSet()
        if (setA.isEmpty() && setB.isEmpty()) return 100
        val union = setA.union(setB).size
        if (union == 0) return 100
        val intersection = setA.intersect(setB).size
        return ((intersection * 100.0) / union).toInt().coerceIn(0, 100)
    }

    fun classifyStatus(statusCode: Int, responseTimeMs: Long, slowThresholdMs: Long = 2000L): MonitorStatus {
        return when {
            statusCode !in 200..399 -> MonitorStatus.FAILED
            responseTimeMs >= slowThresholdMs -> MonitorStatus.SLOW
            else -> MonitorStatus.HEALTHY
        }
    }
}
