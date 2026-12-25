package com.example.network

import com.example.core.DomainAllowlist
import com.example.core.VerificationMethod
import com.example.data.db.NetworkConnectionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.URI
import java.security.SecureRandom

data class DomainVerificationOutcome(
    val verified: Boolean,
    val checkedUrl: String,
    val message: String,
)

object DomainVerifier {
    const val WELL_KNOWN_PATH = "/.well-known/phobe-autopilot-verification.txt"
    const val META_TAG_NAME = "phobe-autopilot-verification"

    fun generateToken(): String {
        val random = SecureRandom()
        val bytes = ByteArray(12)
        random.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "phobe-verify-$hex"
    }

    fun fileUrlForOrigin(origin: String): String =
        origin.trimEnd('/') + WELL_KNOWN_PATH

    fun metaTagSnippet(token: String): String =
        "<meta name=\"$META_TAG_NAME\" content=\"$token\">"

    suspend fun verify(
        origin: String,
        verifiedHost: String,
        token: String,
        method: VerificationMethod,
        connection: NetworkConnectionEntity?,
    ): DomainVerificationOutcome = withContext(Dispatchers.IO) {
        val client = OkHttpClientFactory.create(connection, timeoutSeconds = 15L)
        val targetUrl = when (method) {
            VerificationMethod.FILE -> fileUrlForOrigin(origin)
            VerificationMethod.META_TAG -> origin.trimEnd('/') + "/"
        }

        if (!DomainAllowlist.isAllowedUrl(targetUrl, verifiedHost)) {
            return@withContext DomainVerificationOutcome(
                verified = false,
                checkedUrl = targetUrl,
                message = "Target URL does not match domain $verifiedHost.",
            )
        }

        try {
            val request = Request.Builder().url(targetUrl).get().build()
            client.newCall(request).execute().use { response ->
                val finalHost = response.request.url.host
                if (!DomainAllowlist.isAllowedDomain(finalHost, verifiedHost)) {
                    return@withContext DomainVerificationOutcome(
                        verified = false,
                        checkedUrl = targetUrl,
                        message = "Redirected to disallowed external domain ($finalHost).",
                    )
                }

                if (!response.isSuccessful) {
                    return@withContext DomainVerificationOutcome(
                        verified = false,
                        checkedUrl = targetUrl,
                        message = "HTTP ${response.code} received when checking $targetUrl.",
                    )
                }

                val body = response.body?.string().orEmpty()
                val found = when (method) {
                    VerificationMethod.FILE -> body.contains(token)
                    VerificationMethod.META_TAG -> matchesMetaTag(body, token)
                }

                if (found) {
                    DomainVerificationOutcome(
                        verified = true,
                        checkedUrl = targetUrl,
                        message = "Ownership verified via ${method.label.lowercase()}.",
                    )
                } else {
                    DomainVerificationOutcome(
                        verified = false,
                        checkedUrl = targetUrl,
                        message = "Verification token not found at $targetUrl.",
                    )
                }
            }
        } catch (e: Exception) {
            DomainVerificationOutcome(
                verified = false,
                checkedUrl = targetUrl,
                message = e.message ?: "Network error during verification.",
            )
        }
    }

    fun matchesMetaTag(html: String, token: String): Boolean {
        val pattern1 = Regex(
            """<meta[^>]*name=["']$META_TAG_NAME["'][^>]*content=["']${Regex.escape(token)}["'][^>]*/?>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        val pattern2 = Regex(
            """<meta[^>]*content=["']${Regex.escape(token)}["'][^>]*name=["']$META_TAG_NAME["'][^>]*/?>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        return pattern1.containsMatchIn(html) || pattern2.containsMatchIn(html)
    }

    fun extractOrigin(url: String): String {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme ?: "https"
            val host = uri.host ?: return url
            val port = when {
                uri.port == -1 -> ""
                scheme == "https" && uri.port == 443 -> ""
                scheme == "http" && uri.port == 80 -> ""
                else -> ":${uri.port}"
            }
            "$scheme://$host$port"
        } catch (_: Exception) {
            url
        }
    }
}
