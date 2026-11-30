package com.example

import com.example.tools.cookies.CookieInspectorEngine
import com.example.tools.curl.CurlParserEngine
import com.example.tools.encoding.EncodingEngine
import com.example.tools.encoding.EncodingOperation
import com.example.tools.hash.HashAlgorithm
import com.example.tools.hash.HashingEngine
import com.example.tools.headers.SecurityHeaderAnalyzerEngine
import com.example.tools.http.HttpClientEngine
import com.example.tools.http.HttpMethod
import com.example.tools.http.HttpRequestConfig
import com.example.tools.http.HttpValidationResult
import com.example.tools.http.KeyValueItem
import com.example.tools.ip.IpDomainInfoEngine
import com.example.tools.json.StructuredViewerEngine
import com.example.tools.jwt.JwtInspectionResult
import com.example.tools.jwt.JwtInspectorEngine
import com.example.tools.regex.RegexEngine
import com.example.tools.regex.RegexFlags
import com.example.tools.url.ParsedQueryParam
import com.example.tools.url.UrlToolkitEngine
import com.example.utils.SensitiveDataSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexbarToolEnginesTest {

    @Test
    fun `url parsing and rebuilding handles components and query parameters`() {
        val parsed = UrlToolkitEngine.parseUrl(
            "https://api.example.com:8443/v1/items?q=hello%20world&tag=sec#section1"
        ).getOrThrow()

        assertEquals("https", parsed.scheme)
        assertEquals("api.example.com", parsed.host)
        assertEquals("8443", parsed.explicitPort)
        assertEquals(8443, parsed.effectivePort)
        assertEquals("/v1/items", parsed.path)
        assertEquals("section1", parsed.fragment)
        assertEquals(2, parsed.queryParams.size)
        assertEquals("hello world", parsed.queryParams[0].value)

        val rebuilt = UrlToolkitEngine.rebuildUrl(
            scheme = "https",
            host = "api.example.com",
            port = "",
            path = "/v1/items",
            queryParams = listOf(ParsedQueryParam(key = "q", value = "a b")),
            fragment = "top"
        ).getOrThrow()
        assertEquals("https://api.example.com/v1/items?q=a%20b#top", rebuilt)
    }

    @Test
    fun `url parsing rejects empty and schemeless urls`() {
        assertTrue(UrlToolkitEngine.parseUrl("").isFailure)
        assertTrue(UrlToolkitEngine.parseUrl("example.com/test").isFailure)
        assertTrue(UrlToolkitEngine.rebuildUrl("https", "example.com", "99999", "/", emptyList(), "").isFailure)
    }

    @Test
    fun `encoding base64 hex unicode html binary ascii roundtrips and handles malformed inputs`() {
        val sample = "NEXBAR<>&\""
        val b64 = EncodingEngine.transform(EncodingOperation.BASE64_ENCODE, sample).getOrThrow()
        assertEquals(sample, EncodingEngine.transform(EncodingOperation.BASE64_DECODE, b64).getOrThrow())
        assertTrue(EncodingEngine.transform(EncodingOperation.BASE64_DECODE, "a").isFailure)

        val hex = EncodingEngine.transform(EncodingOperation.HEX_ENCODE, "ABC").getOrThrow()
        assertEquals("414243", hex)
        assertEquals("ABC", EncodingEngine.transform(EncodingOperation.HEX_DECODE, "41 42 43").getOrThrow())
        assertTrue(EncodingEngine.transform(EncodingOperation.HEX_DECODE, "414").isFailure)
        assertTrue(EncodingEngine.transform(EncodingOperation.HEX_DECODE, "ZZZZ").isFailure)

        val htmlEnc = EncodingEngine.transform(EncodingOperation.HTML_ENCODE, "<script>").getOrThrow()
        assertEquals("&lt;script&gt;", htmlEnc)
        assertEquals("<script>", EncodingEngine.transform(EncodingOperation.HTML_DECODE, htmlEnc).getOrThrow())

        val uni = EncodingEngine.transform(EncodingOperation.UNICODE_ENCODE, "A").getOrThrow()
        assertEquals("\\u0041", uni)
        assertEquals("A", EncodingEngine.transform(EncodingOperation.UNICODE_DECODE, uni).getOrThrow())
        assertTrue(EncodingEngine.transform(EncodingOperation.UNICODE_DECODE, "\\uZZZZ").isFailure)

        val bin = EncodingEngine.transform(EncodingOperation.BINARY_ENCODE, "A").getOrThrow()
        assertEquals("01000001", bin)
        assertEquals("A", EncodingEngine.transform(EncodingOperation.BINARY_DECODE, bin).getOrThrow())
        assertTrue(EncodingEngine.transform(EncodingOperation.BINARY_DECODE, "0102").isFailure)

        val ascii = EncodingEngine.transform(EncodingOperation.ASCII_ENCODE, "AZ").getOrThrow()
        assertEquals("65 90", ascii)
        assertEquals("AZ", EncodingEngine.transform(EncodingOperation.ASCII_DECODE, ascii).getOrThrow())
    }

    @Test
    fun `hashing produces standard cryptographic digests for text and streams`() {
        val textHashes = HashingEngine.hashText("abc")
        val md5 = textHashes.first { it.algorithm == HashAlgorithm.MD5 }.hexLower
        val sha1 = textHashes.first { it.algorithm == HashAlgorithm.SHA1 }.hexLower
        val sha256 = textHashes.first { it.algorithm == HashAlgorithm.SHA256 }.hexLower

        assertEquals("900150983cd24fb0d6963f7d28e17f72", md5)
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", sha1)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256)

        val streamHashes = HashingEngine.hashStream(ByteArrayInputStream("abc".toByteArray()))
        assertEquals(sha256, streamHashes.first { it.algorithm == HashAlgorithm.SHA256 }.hexLower)
    }

    @Test
    fun `jwt inspector decodes header claims timestamps and includes unverified warning`() {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"user42","iss":"nexbar-auth","aud":"mobile","iat":1700000000,"exp":1700003600}""".toByteArray())
        val token = "$header.$payload.fakesig"

        val result = JwtInspectorEngine.inspect(token).getOrThrow()
        assertEquals("HS256", result.algorithm)
        assertEquals("user42", result.subject)
        assertEquals("nexbar-auth", result.issuer)
        assertEquals("mobile", result.audience)
        assertNotNull(result.issuedAtReadable)
        assertNotNull(result.expirationReadable)
        assertEquals(JwtInspectionResult.WARNING_UNVERIFIED, result.securityWarning)
        assertTrue(JwtInspectorEngine.inspect("not.a.valid.jwt.token").isFailure)
        assertTrue(JwtInspectorEngine.inspect("").isFailure)
    }

    @Test
    fun `structured viewer formats and validates json xml and html`() {
        val jsonOk = StructuredViewerEngine.formatJson("""{"b":2,"a":1}""")
        assertTrue(jsonOk.isValid)
        assertTrue(jsonOk.formattedText.contains("\n"))

        val jsonMin = StructuredViewerEngine.minifyJson("{\n  \"a\": 1\n}")
        assertTrue(jsonMin.isValid)
        assertEquals("""{"a":1}""", jsonMin.formattedText)

        assertFalse(StructuredViewerEngine.formatJson("{bad json").isValid)

        val xmlOk = StructuredViewerEngine.formatAndValidateXml("<root><item id=\"1\">ok</item></root>")
        assertTrue(xmlOk.isValid)
        assertFalse(StructuredViewerEngine.formatAndValidateXml("<root><unclosed></root>").isValid)
        // XXE DOCTYPE must be rejected
        assertFalse(StructuredViewerEngine.formatAndValidateXml("<!DOCTYPE foo><root/>").isValid)

        val htmlOk = StructuredViewerEngine.formatHtml("<div><p>Hello</p></div>")
        assertTrue(htmlOk.isValid)
    }

    @Test
    fun `regex lab matches groups flags replace mode and handles invalid syntax`() {
        val eval = RegexEngine.evaluate(
            pattern = """(\w+)@(\w+\.\w+)""",
            inputText = "Mail ALICE@EXAMPLE.COM now",
            flags = RegexFlags(caseInsensitive = true),
            replacement = "$1[at]$2"
        )
        assertTrue(eval.isValidPattern)
        assertEquals(1, eval.matches.size)
        assertEquals("ALICE", eval.matches[0].groups[0].second)
        assertEquals("EXAMPLE.COM", eval.matches[0].groups[1].second)
        assertEquals("Mail ALICE[at]EXAMPLE.COM now", eval.replacedText)

        val bad = RegexEngine.evaluate("[unclosed", "test")
        assertFalse(bad.isValidPattern)
        assertNotNull(bad.errorMessage)
    }

    @Test
    fun `curl parser parses flags headers body and emits warnings for unsupported flags`() {
        val cmd = """
            curl -k -X POST https://api.example.com/login \
              -H 'Content-Type: application/json' \
              -b 'session=abc' \
              -L -d '{"user":"alice"}'
        """.trimIndent()

        val parsed = CurlParserEngine.parse(cmd)
        assertEquals(null, parsed.errorMessage)
        assertEquals(HttpMethod.POST, parsed.config.method)
        assertEquals("https://api.example.com/login", parsed.config.url)
        assertTrue(parsed.config.followRedirects)
        assertEquals("""{"user":"alice"}""", parsed.config.bodyContent)
        assertTrue(parsed.config.headers.any { it.key == "Cookie" && it.value == "session=abc" })
        assertTrue(parsed.warnings.any { it.contains("-k") })
        assertNotNull(CurlParserEngine.parse("").errorMessage)
    }

    @Test
    fun `http request validation and sensitive data sanitizer behave safely`() {
        val invalid = HttpClientEngine.validateRequest(HttpRequestConfig(url = "ftp://example.com"))
        assertTrue(invalid is HttpValidationResult.Invalid)

        val valid = HttpClientEngine.validateRequest(
            HttpRequestConfig(
                method = HttpMethod.GET,
                url = "https://example.com/api",
                queryParams = listOf(KeyValueItem(key = "page", value = "2"))
            )
        )
        assertTrue(valid is HttpValidationResult.Valid)
        assertEquals("https://example.com/api?page=2", (valid as HttpValidationResult.Valid).finalUrl.toString())

        val redactedHeaders = SensitiveDataSanitizer.redactHeaders(
            listOf("Authorization" to "Bearer secret123", "Accept" to "application/json")
        )
        assertEquals("[REDACTED]", redactedHeaders[0].second)
        assertEquals("application/json", redactedHeaders[1].second)

        val redactedBody = SensitiveDataSanitizer.redactBody("""{"password":"mypassword","user":"bob"}""")
        assertTrue(redactedBody.contains("\"[REDACTED]\""))
        assertFalse(redactedBody.contains("mypassword"))
    }

    @Test
    fun `cookie inspector ip classifier and security header analyzer detect attributes accurately`() {
        val cookies = CookieInspectorEngine.parseCookies(
            "Set-Cookie: sid=xyz; Path=/; HttpOnly; SameSite=None"
        )
        assertEquals(1, cookies.size)
        assertTrue(cookies[0].httpOnly)
        assertFalse(cookies[0].secure)
        assertTrue(cookies[0].securityNotes.any { it.contains("Secure") })

        val loopback = IpDomainInfoEngine.classifyIp("127.0.0.1")
        assertTrue(loopback.isValid)
        assertFalse(loopback.isPublicRoutable)

        val privateNet = IpDomainInfoEngine.classifyIp("192.168.1.50")
        assertTrue(privateNet.isValid)
        assertFalse(privateNet.isPublicRoutable)

        val publicIp = IpDomainInfoEngine.classifyIp("1.1.1.1")
        assertTrue(publicIp.isValid)
        assertTrue(publicIp.isPublicRoutable)

        assertFalse(IpDomainInfoEngine.classifyIp("999.999.1.1").isValid)

        val headerChecks = SecurityHeaderAnalyzerEngine.evaluateHeaders(
            listOf("X-Content-Type-Options" to "nosniff", "Strict-Transport-Security" to "max-age=31536000"),
            isHttps = true
        )
        assertTrue(headerChecks.first { it.headerName == "X-Content-Type-Options" }.present)
        assertFalse(headerChecks.first { it.headerName == "Content-Security-Policy" }.present)
    }
}
