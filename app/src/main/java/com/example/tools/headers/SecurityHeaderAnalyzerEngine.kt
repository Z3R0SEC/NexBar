package com.example.tools.headers

import com.example.tools.http.HttpClientEngine
import com.example.tools.http.HttpExecutionOutcome
import com.example.tools.http.HttpMethod
import com.example.tools.http.HttpRequestConfig

enum class HeaderFindingLevel(val label: String) {
    CONFIGURED("Configured"),
    ADVISORY("Advisory"),
    RECOMMENDED("Recommended"),
    INFO("Informational")
}

data class SecurityHeaderCheck(
    val headerName: String,
    val present: Boolean,
    val value: String?,
    val level: HeaderFindingLevel,
    val purpose: String,
    val observation: String,
    val suggestion: String
)

data class SecurityHeadersReport(
    val targetUrl: String,
    val finalUrl: String,
    val statusCode: Int,
    val durationMs: Long,
    val checks: List<SecurityHeaderCheck>,
    val allResponseHeaders: List<Pair<String, String>>
)

sealed class SecurityHeadersOutcome {
    data class Success(val report: SecurityHeadersReport) : SecurityHeadersOutcome()
    data class Failure(val title: String, val message: String) : SecurityHeadersOutcome()
}

object SecurityHeaderAnalyzerEngine {

    suspend fun analyzeUrl(urlInput: String, userAgent: String): SecurityHeadersOutcome {
        val normalized = normalizeUrl(urlInput)
        val config = HttpRequestConfig(
            method = HttpMethod.GET,
            url = normalized,
            userAgent = userAgent,
            timeoutSeconds = 15,
            followRedirects = true
        )
        return when (val result = HttpClientEngine.executeRequest(config)) {
            is HttpExecutionOutcome.Failure -> SecurityHeadersOutcome.Failure(result.errorTitle, result.errorMessage)
            is HttpExecutionOutcome.Success -> {
                val resp = result.response
                val checks = evaluateHeaders(resp.headers, resp.finalUrl.startsWith("https://", ignoreCase = true))
                SecurityHeadersOutcome.Success(
                    SecurityHeadersReport(
                        targetUrl = normalized,
                        finalUrl = resp.finalUrl,
                        statusCode = resp.statusCode,
                        durationMs = resp.durationMs,
                        checks = checks,
                        allResponseHeaders = resp.headers
                    )
                )
            }
        }
    }

    fun evaluateHeaders(headers: List<Pair<String, String>>, isHttps: Boolean): List<SecurityHeaderCheck> {
        fun findHeader(name: String): String? {
            val matches = headers.filter { it.first.equals(name, ignoreCase = true) }.map { it.second }
            return if (matches.isEmpty()) null else matches.joinToString("; ")
        }

        val checks = mutableListOf<SecurityHeaderCheck>()

        // 1. Content-Security-Policy
        val csp = findHeader("Content-Security-Policy")
        checks += if (csp == null) {
            SecurityHeaderCheck(
                headerName = "Content-Security-Policy",
                present = false,
                value = null,
                level = HeaderFindingLevel.RECOMMENDED,
                purpose = "Restricts which scripts, styles, frames, and external origins a browser may load or execute.",
                observation = "Header was not returned in this response. Impact depends on whether this endpoint serves HTML documents.",
                suggestion = "For HTML pages, consider defining a baseline CSP (e.g., default-src 'self'; object-src 'none')."
            )
        } else {
            val concerns = mutableListOf<String>()
            if (csp.contains("unsafe-inline", ignoreCase = true)) concerns.add("allows 'unsafe-inline'")
            if (csp.contains("unsafe-eval", ignoreCase = true)) concerns.add("allows 'unsafe-eval'")
            if (csp.contains("*")) concerns.add("contains wildcard source '*'")
            SecurityHeaderCheck(
                headerName = "Content-Security-Policy",
                present = true,
                value = csp,
                level = if (concerns.isEmpty()) HeaderFindingLevel.CONFIGURED else HeaderFindingLevel.ADVISORY,
                purpose = "Restricts which scripts, styles, frames, and external origins a browser may load or execute.",
                observation = if (concerns.isEmpty()) "Policy is present with no obvious permissive directives detected." else "Policy present, though it ${concerns.joinToString(", ")}.",
                suggestion = if (concerns.isEmpty()) "Review directives periodically against application asset requirements." else "Replace permissive directives with nonces/hashes or explicit trusted origins where feasible."
            )
        }

        // 2. Strict-Transport-Security
        val hsts = findHeader("Strict-Transport-Security")
        checks += if (hsts == null) {
            SecurityHeaderCheck(
                headerName = "Strict-Transport-Security",
                present = false,
                value = null,
                level = if (isHttps) HeaderFindingLevel.RECOMMENDED else HeaderFindingLevel.INFO,
                purpose = "Instructs browsers to automatically upgrade future connections to HTTPS for a specified duration.",
                observation = if (isHttps) "HSTS header not present on this HTTPS response." else "Endpoint responded over HTTP; browsers ignore HSTS on non-HTTPS responses.",
                suggestion = "On HTTPS production endpoints, consider Strict-Transport-Security: max-age=31536000; includeSubDomains."
            )
        } else {
            val maxAge = Regex("max-age=(\\d+)", RegexOption.IGNORE_CASE).find(hsts)?.groupValues?.get(1)?.toLongOrNull()
            val shortMaxAge = maxAge != null && maxAge < 15552000L
            SecurityHeaderCheck(
                headerName = "Strict-Transport-Security",
                present = true,
                value = hsts,
                level = if (shortMaxAge) HeaderFindingLevel.ADVISORY else HeaderFindingLevel.CONFIGURED,
                purpose = "Instructs browsers to automatically upgrade future connections to HTTPS for a specified duration.",
                observation = if (shortMaxAge) "HSTS is enabled, but max-age ($maxAge s) is shorter than 180 days." else "HSTS policy is configured.",
                suggestion = if (shortMaxAge) "Once HTTPS stability is verified, increase max-age to at least 15552000 or 31536000 seconds." else "Maintain valid TLS certificates across all covered subdomains."
            )
        }

        // 3. X-Content-Type-Options
        val xcto = findHeader("X-Content-Type-Options")
        checks += if (xcto == null) {
            SecurityHeaderCheck(
                headerName = "X-Content-Type-Options",
                present = false,
                value = null,
                level = HeaderFindingLevel.RECOMMENDED,
                purpose = "Prevents browsers from MIME-sniffing a response away from the declared Content-Type.",
                observation = "Header not detected.",
                suggestion = "Add 'X-Content-Type-Options: nosniff' alongside accurate Content-Type headers."
            )
        } else {
            val isNosniff = xcto.equals("nosniff", ignoreCase = true)
            SecurityHeaderCheck(
                headerName = "X-Content-Type-Options",
                present = true,
                value = xcto,
                level = if (isNosniff) HeaderFindingLevel.CONFIGURED else HeaderFindingLevel.ADVISORY,
                purpose = "Prevents browsers from MIME-sniffing a response away from the declared Content-Type.",
                observation = if (isNosniff) "Properly set to 'nosniff'." else "Unexpected value '$xcto'; standard value is 'nosniff'.",
                suggestion = if (isNosniff) "No change needed." else "Set value explicitly to 'nosniff'."
            )
        }

        // 4. X-Frame-Options
        val xfo = findHeader("X-Frame-Options")
        val hasFrameAncestors = csp?.contains("frame-ancestors", ignoreCase = true) == true
        checks += if (xfo == null) {
            SecurityHeaderCheck(
                headerName = "X-Frame-Options",
                present = false,
                value = null,
                level = if (hasFrameAncestors) HeaderFindingLevel.INFO else HeaderFindingLevel.ADVISORY,
                purpose = "Controls whether the response may be embedded inside <iframe>, <frame>, or <object> elements.",
                observation = if (hasFrameAncestors) "X-Frame-Options is absent, though CSP 'frame-ancestors' is present." else "Header not detected; framing relies on default browser behavior.",
                suggestion = "Set 'X-Frame-Options: DENY' or 'SAMEORIGIN' (and/or CSP frame-ancestors) on interactive web pages."
            )
        } else {
            SecurityHeaderCheck(
                headerName = "X-Frame-Options",
                present = true,
                value = xfo,
                level = HeaderFindingLevel.CONFIGURED,
                purpose = "Controls whether the response may be embedded inside <iframe>, <frame>, or <object> elements.",
                observation = "Header present ($xfo).",
                suggestion = "Consider pairing with CSP 'frame-ancestors' for modern granular control."
            )
        }

        // 5. Referrer-Policy
        val rp = findHeader("Referrer-Policy")
        checks += if (rp == null) {
            SecurityHeaderCheck(
                headerName = "Referrer-Policy",
                present = false,
                value = null,
                level = HeaderFindingLevel.ADVISORY,
                purpose = "Controls how much URL referrer information is included when navigating away from the origin.",
                observation = "Header not set; browsers apply their default policy (typically strict-origin-when-cross-origin).",
                suggestion = "Explicitly declare 'Referrer-Policy: strict-origin-when-cross-origin' or 'no-referrer'."
            )
        } else {
            val permissive = rp.equals("unsafe-url", ignoreCase = true)
            SecurityHeaderCheck(
                headerName = "Referrer-Policy",
                present = true,
                value = rp,
                level = if (permissive) HeaderFindingLevel.ADVISORY else HeaderFindingLevel.CONFIGURED,
                purpose = "Controls how much URL referrer information is included when navigating away from the origin.",
                observation = if (permissive) "'unsafe-url' sends full URLs including query parameters to third-party origins." else "Policy explicitly set.",
                suggestion = if (permissive) "Prefer 'strict-origin-when-cross-origin' or 'same-origin'." else "No change needed."
            )
        }

        // 6. Permissions-Policy
        val pp = findHeader("Permissions-Policy")
        checks += if (pp == null) {
            SecurityHeaderCheck(
                headerName = "Permissions-Policy",
                present = false,
                value = null,
                level = HeaderFindingLevel.INFO,
                purpose = "Allows origins to selectively disable browser features such as camera, microphone, or geolocation.",
                observation = "Header not detected.",
                suggestion = "If serving web pages, restrict unused sensitive browser APIs (e.g., geolocation=(), camera=())."
            )
        } else {
            SecurityHeaderCheck(
                headerName = "Permissions-Policy",
                present = true,
                value = pp,
                level = HeaderFindingLevel.CONFIGURED,
                purpose = "Allows origins to selectively disable browser features such as camera, microphone, or geolocation.",
                observation = "Permissions-Policy header is present.",
                suggestion = "Keep allowed origins minimal for any enabled hardware APIs."
            )
        }

        // 7. Cross-Origin-Opener-Policy
        val coop = findHeader("Cross-Origin-Opener-Policy")
        checks += if (coop == null) {
            SecurityHeaderCheck(
                headerName = "Cross-Origin-Opener-Policy",
                present = false,
                value = null,
                level = HeaderFindingLevel.INFO,
                purpose = "Isolates top-level browsing contexts from cross-origin windows opened via window.open.",
                observation = "Header not detected.",
                suggestion = "For web apps that do not need cross-origin window scripting, consider 'same-origin'."
            )
        } else {
            SecurityHeaderCheck(
                headerName = "Cross-Origin-Opener-Policy",
                present = true,
                value = coop,
                level = HeaderFindingLevel.CONFIGURED,
                purpose = "Isolates top-level browsing contexts from cross-origin windows opened via window.open.",
                observation = "COOP policy configured ($coop).",
                suggestion = "Verify compatibility with any OAuth popup flows if using 'same-origin'."
            )
        }

        return checks
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else if (trimmed.isNotEmpty()) {
            "https://$trimmed"
        } else {
            ""
        }
    }
}
