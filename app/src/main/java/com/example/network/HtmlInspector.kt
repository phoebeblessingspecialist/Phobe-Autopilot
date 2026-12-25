package com.example.network

import com.example.core.DomainAllowlist
import java.net.URI

data class ParsedPageData(
    val title: String,
    val metaDescription: String,
    val headings: List<String>,
    val internalLinks: List<String>,
)

object HtmlInspector {
    private val TITLE_REGEX = Regex("(?is)<title[^>]*>(.*?)</title>")
    private val META_DESC_1 = Regex(
        """(?is)<meta[^>]*name=["']description["'][^>]*content=["']([^"']*)["'][^>]*>""",
    )
    private val META_DESC_2 = Regex(
        """(?is)<meta[^>]*content=["']([^"']*)["'][^>]*name=["']description["'][^>]*>""",
    )
    private val HEADING_REGEX = Regex("(?is)<(h[1-3])[^>]*>(.*?)</\\1>")
    private val HREF_REGEX = Regex("""(?is)<a[^>]*href=["']([^"'#]+)["'][^>]*>""")
    private val TAG_STRIP_REGEX = Regex("<[^>]+>")
    private val SPACE_REGEX = Regex("\\s+")

    fun parse(html: String, baseUrl: String, verifiedHost: String): ParsedPageData {
        val title = TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let(::cleanText).orEmpty()

        val metaDesc = META_DESC_1.find(html)?.groupValues?.getOrNull(1)
            ?: META_DESC_2.find(html)?.groupValues?.getOrNull(1)
            ?: ""

        val headings = HEADING_REGEX.findAll(html)
            .mapNotNull { match ->
                val tag = match.groupValues[1].uppercase()
                val text = cleanText(match.groupValues[2])
                if (text.isNotEmpty()) "$tag: $text" else null
            }
            .take(20)
            .toList()

        val baseUri = try {
            URI(baseUrl)
        } catch (_: Exception) {
            null
        }

        val links = HREF_REGEX.findAll(html)
            .mapNotNull { match ->
                val raw = match.groupValues[1].trim()
                if (raw.startsWith("mailto:") || raw.startsWith("tel:") || raw.startsWith("javascript:")) {
                    null
                } else {
                    try {
                        val resolved = baseUri?.resolve(raw) ?: URI(raw)
                        val str = resolved.toString()
                        if (DomainAllowlist.isAllowedUrl(str, verifiedHost)) str else null
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            .distinct()
            .take(25)
            .toList()

        return ParsedPageData(
            title = title,
            metaDescription = cleanText(metaDesc),
            headings = headings,
            internalLinks = links,
        )
    }

    private fun cleanText(raw: String): String {
        return raw
            .replace(TAG_STRIP_REGEX, " ")
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(SPACE_REGEX, " ")
            .trim()
    }
}
