package com.example

import com.example.core.ContentComparator
import com.example.core.DomainAllowlist
import com.example.core.MonitorStatus
import com.example.core.UrlError
import com.example.core.UrlValidationResult
import com.example.core.UrlValidator
import com.example.network.DomainVerifier
import com.example.network.HtmlInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhobeCoreUnitTest {

    // ---- URL Validation ----

    @Test
    fun `url validator accepts https domain and normalizes trailing slash`() {
        val result = UrlValidator.validate("https://Example.COM")
        assertTrue(result is UrlValidationResult.Valid)
        val valid = result as UrlValidationResult.Valid
        assertEquals("example.com", valid.host)
        assertEquals("https://example.com", valid.origin)
        assertEquals("https://example.com/", valid.normalizedUrl)
    }

    @Test
    fun `url validator prepends https when scheme omitted`() {
        val result = UrlValidator.validate("blog.example.org/posts?p=1")
        assertTrue(result is UrlValidationResult.Valid)
        val valid = result as UrlValidationResult.Valid
        assertEquals("blog.example.org", valid.host)
        assertEquals("https://blog.example.org/posts?p=1", valid.normalizedUrl)
    }

    @Test
    fun `url validator rejects empty, non-http schemes, invalid hosts, and private addresses`() {
        assertEquals(UrlError.EMPTY, (UrlValidator.validate("   ") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.INVALID_SCHEME, (UrlValidator.validate("ftp://example.com") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.INVALID_SCHEME, (UrlValidator.validate("file:///etc/passwd") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.PRIVATE_HOST, (UrlValidator.validate("http://localhost:8080") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.PRIVATE_HOST, (UrlValidator.validate("http://127.0.0.1") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.PRIVATE_HOST, (UrlValidator.validate("http://192.168.1.10") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.PRIVATE_HOST, (UrlValidator.validate("http://10.0.0.5") as UrlValidationResult.Invalid).reason)
        assertEquals(UrlError.INVALID_HOST, (UrlValidator.validate("not-a-domain") as UrlValidationResult.Invalid).reason)
    }

    // ---- Domain Allowlisting ----

    @Test
    fun `domain allowlist allows exact host, www, and subdomains`() {
        assertTrue(DomainAllowlist.isAllowedDomain("example.com", "example.com"))
        assertTrue(DomainAllowlist.isAllowedDomain("www.example.com", "example.com"))
        assertTrue(DomainAllowlist.isAllowedDomain("docs.example.com", "example.com"))
        assertTrue(DomainAllowlist.isAllowedDomain("a.b.example.com", "www.example.com"))
        assertTrue(DomainAllowlist.isAllowedUrl("https://shop.example.com/pricing", "example.com"))
    }

    @Test
    fun `domain allowlist blocks lookalike and external domains`() {
        assertFalse(DomainAllowlist.isAllowedDomain("evil-example.com", "example.com"))
        assertFalse(DomainAllowlist.isAllowedDomain("example.com.attacker.net", "example.com"))
        assertFalse(DomainAllowlist.isAllowedDomain("google.com", "example.com"))
        assertFalse(DomainAllowlist.isAllowedDomain(null, "example.com"))
        assertFalse(DomainAllowlist.isAllowedUrl("javascript:alert(1)", "example.com"))
        assertFalse(DomainAllowlist.isAllowedUrl("https://other.org/", "example.com"))
    }

    // ---- Content Comparison ----

    @Test
    fun `content comparator strips scripts and styles before hashing`() {
        val htmlA = "<html><head><style>body{color:red}</style></head><body><h1>Hello</h1><script>var x=1;</script></body></html>"
        val htmlB = "<html><head><style>body{color:blue}</style></head><body><h1>Hello</h1><script>var x=2;</script></body></html>"
        val baseline = ContentComparator.compare(null, null, htmlA, isRawHtml = true)
        assertFalse(baseline.changed)

        val next = ContentComparator.compare(baseline.currentHash, "Hello", htmlB, isRawHtml = true)
        assertFalse(next.changed)
        assertEquals(100, next.similarityPercent)
    }

    @Test
    fun `content comparator detects meaningful text changes`() {
        val before = "<html><body><h1>Welcome to Phobe</h1><p>Initial launch copy.</p></body></html>"
        val after = "<html><body><h1>Welcome to Phobe</h1><p>Updated pricing announcement for Q2.</p></body></html>"
        val baseText = ContentComparator.normalizeHtmlToText(before)
        val base = ContentComparator.compare(null, null, before, isRawHtml = true)

        val diff = ContentComparator.compare(base.currentHash, baseText, after, isRawHtml = true)
        assertTrue(diff.changed)
        assertTrue(diff.summary.contains("Content changed"))
    }

    @Test
    fun `status classification returns healthy slow or failed accurately`() {
        assertEquals(MonitorStatus.HEALTHY, ContentComparator.classifyStatus(200, 420L))
        assertEquals(MonitorStatus.SLOW, ContentComparator.classifyStatus(200, 2400L))
        assertEquals(MonitorStatus.FAILED, ContentComparator.classifyStatus(500, 200L))
        assertEquals(MonitorStatus.FAILED, ContentComparator.classifyStatus(0, 100L))
    }

    // ---- Meta tag verification & HTML inspector ----

    @Test
    fun `domain verifier detects meta tag regardless of attribute order`() {
        val token = "phobe-verify-abc123"
        val html1 = "<meta name=\"phobe-autopilot-verification\" content=\"$token\">"
        val html2 = "<meta content='$token' name='phobe-autopilot-verification' />"
        val wrong = "<meta name=\"phobe-autopilot-verification\" content=\"phobe-verify-other\">"
        assertTrue(DomainVerifier.matchesMetaTag(html1, token))
        assertTrue(DomainVerifier.matchesMetaTag(html2, token))
        assertFalse(DomainVerifier.matchesMetaTag(wrong, token))
    }

    @Test
    fun `html inspector extracts title, meta, headings, and only allowlisted internal links`() {
        val html = """
            <html>
              <head>
                <title>Docs &amp; Guides</title>
                <meta name="description" content="Official monitoring documentation">
              </head>
              <body>
                <h1>Getting Started</h1>
                <h2>Verification</h2>
                <a href="/about">About</a>
                <a href="https://sub.example.com/api">API</a>
                <a href="https://external.org/ad">External</a>
                <a href="mailto:test@example.com">Mail</a>
              </body>
            </html>
        """.trimIndent()
        val parsed = HtmlInspector.parse(html, "https://example.com/", "example.com")
        assertEquals("Docs & Guides", parsed.title)
        assertEquals("Official monitoring documentation", parsed.metaDescription)
        assertEquals(listOf("H1: Getting Started", "H2: Verification"), parsed.headings)
        assertEquals(listOf("https://example.com/about", "https://sub.example.com/api"), parsed.internalLinks)
    }
}
