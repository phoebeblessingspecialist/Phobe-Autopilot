package com.example.core

import java.net.URI
import java.util.Locale

sealed class UrlValidationResult {
    data class Valid(
        val normalizedUrl: String,
        val host: String,
        val origin: String,
    ) : UrlValidationResult()

    data class Invalid(val reason: UrlError) : UrlValidationResult()
}

enum class UrlError {
    EMPTY,
    INVALID_SCHEME,
    INVALID_HOST,
    PRIVATE_HOST,
}

object UrlValidator {
    private val HOST_REGEX = Regex(
        "^(?=.{1,253}$)(?!-)[a-z0-9-]+(\\.[a-z0-9-]+)*\\.[a-z]{2,63}$",
    )

    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

    fun validate(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid(UrlError.EMPTY)
        }

        val withScheme = if (!trimmed.contains("://")) {
            "https://$trimmed"
        } else {
            trimmed
        }

        val uri = try {
            URI(withScheme)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid(UrlError.INVALID_HOST)
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return UrlValidationResult.Invalid(UrlError.INVALID_SCHEME)
        if (scheme != "https" && scheme != "http") {
            return UrlValidationResult.Invalid(UrlError.INVALID_SCHEME)
        }

        val rawHost = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
            ?: return UrlValidationResult.Invalid(UrlError.INVALID_HOST)

        if (isPrivateOrLocalHost(rawHost)) {
            return UrlValidationResult.Invalid(UrlError.PRIVATE_HOST)
        }

        if (!HOST_REGEX.matches(rawHost)) {
            return UrlValidationResult.Invalid(UrlError.INVALID_HOST)
        }

        val portPart = when {
            uri.port == -1 -> ""
            scheme == "https" && uri.port == 443 -> ""
            scheme == "http" && uri.port == 80 -> ""
            else -> ":${uri.port}"
        }

        val path = uri.rawPath.orEmpty().ifEmpty { "/" }
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        val origin = "$scheme://$rawHost$portPart"
        val normalized = "$origin$path$query"

        return UrlValidationResult.Valid(
            normalizedUrl = normalized,
            host = rawHost,
            origin = origin,
        )
    }

    fun isPrivateOrLocalHost(host: String): Boolean {
        val lower = host.lowercase(Locale.ROOT)
        if (lower == "localhost" || lower.endsWith(".localhost") || lower.endsWith(".local")) {
            return true
        }
        val ipMatch = IPV4_REGEX.matchEntire(lower)
        if (ipMatch != null) {
            val octets = ipMatch.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
            if (octets.size == 4) {
                val (a, b) = octets
                if (a == 127 || a == 10 || a == 0) return true
                if (a == 192 && b == 168) return true
                if (a == 172 && b in 16..31) return true
                if (a == 169 && b == 254) return true
            }
        }
        return lower == "::1" || lower.startsWith("fe80:") || lower.startsWith("fc") || lower.startsWith("fd")
    }
}

object DomainAllowlist {
    /**
     * Allows exact match on the verified host or any of its direct/nested subdomains.
     * Prevents look-alike domain bypasses (e.g., evil-example.com when example.com is verified).
     */
    fun isAllowedDomain(candidateHost: String?, verifiedHost: String): Boolean {
        if (candidateHost.isNullOrBlank() || verifiedHost.isBlank()) return false
        val normalizedCandidate = candidateHost.trim().lowercase(Locale.ROOT).trimEnd('.')
        val normalizedVerified = verifiedHost.trim().lowercase(Locale.ROOT).trimEnd('.')
            .removePrefix("www.")
        val candidateWithoutWww = normalizedCandidate.removePrefix("www.")
        if (candidateWithoutWww.isEmpty() || normalizedVerified.isEmpty()) return false
        if (candidateWithoutWww == normalizedVerified) return true
        return candidateWithoutWww.endsWith(".$normalizedVerified")
    }

    fun isAllowedUrl(urlString: String?, verifiedHost: String): Boolean {
        if (urlString.isNullOrBlank()) return false
        val uri = try {
            URI(urlString)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "https" && scheme != "http") return false
        return isAllowedDomain(uri.host, verifiedHost)
    }
}
