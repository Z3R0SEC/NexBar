package com.example.tools.redirects

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class RedirectHop(
    val step: Int,
    val requestUrl: String,
    val statusCode: Int,
    val statusMessage: String,
    val locationHeader: String?,
    val resolvedNextUrl: String?,
    val durationMs: Long,
    val protocolDowngrade: Boolean = false
)

data class RedirectTraceResult(
    val initialUrl: String,
    val finalUrl: String,
    val hops: List<RedirectHop>,
    val redirectCount: Int,
    val loopDetected: Boolean,
    val excessiveRedirects: Boolean,
    val followRedirectsEnabled: Boolean,
    val totalDurationMs: Long,
    val errorMessage: String? = null
)

object RedirectInspectorEngine {

    private const val MAX_HOPS = 15

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun inspect(
        urlInput: String,
        followRedirects: Boolean = true,
        userAgent: String = "NEXBAR/1.0 (Android; Mobile Security Toolkit)"
    ): RedirectTraceResult = withContext(Dispatchers.IO) {
        val trimmed = urlInput.trim()
        val normalized = when {
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.isNotEmpty() -> "https://$trimmed"
            else -> ""
        }

        val initialParsed = normalized.toHttpUrlOrNull()
        if (initialParsed == null) {
            return@withContext RedirectTraceResult(
                initialUrl = urlInput,
                finalUrl = urlInput,
                hops = emptyList(),
                redirectCount = 0,
                loopDetected = false,
                excessiveRedirects = false,
                followRedirectsEnabled = followRedirects,
                totalDurationMs = 0L,
                errorMessage = "Invalid URL. Provide a valid http:// or https:// URL."
            )
        }
        var currentUrl: okhttp3.HttpUrl = initialParsed

        val visited = mutableSetOf<String>()
        val hops = mutableListOf<RedirectHop>()
        var loopDetected = false
        var excessive = false
        var errorMessage: String? = null
        val totalStartNs = System.nanoTime()

        for (step in 1..MAX_HOPS) {
            val activeUrl = currentUrl
            val urlString = activeUrl.toString()
            visited.add(urlString)

            val request = Request.Builder()
                .url(activeUrl)
                .header("User-Agent", userAgent)
                .get()
                .build()

            val hopStartNs = System.nanoTime()
            var nextHopUrl: okhttp3.HttpUrl? = null
            var shouldBreak = false
            try {
                client.newCall(request).execute().use { response ->
                    val hopMs = ((System.nanoTime() - hopStartNs) / 1_000_000L).coerceAtLeast(1L)
                    val code = response.code
                    val location = response.header("Location")
                    val isRedirect = code in setOf(301, 302, 303, 307, 308) && !location.isNullOrBlank()
                    val resolvedNext = if (isRedirect) activeUrl.resolve(location!!) else null
                    val downgrade = resolvedNext != null &&
                        activeUrl.isHttps &&
                        resolvedNext.scheme.equals("http", ignoreCase = true)

                    hops.add(
                        RedirectHop(
                            step = step,
                            requestUrl = urlString,
                            statusCode = code,
                            statusMessage = response.message.ifBlank { "HTTP $code" },
                            locationHeader = location,
                            resolvedNextUrl = resolvedNext?.toString(),
                            durationMs = hopMs,
                            protocolDowngrade = downgrade
                        )
                    )

                    if (!followRedirects || !isRedirect) {
                        shouldBreak = true
                    } else if (resolvedNext == null) {
                        errorMessage = "Redirect Location header '$location' could not be resolved."
                        shouldBreak = true
                    } else if (resolvedNext.toString() in visited) {
                        loopDetected = true
                        errorMessage = "Redirect loop detected returning to ${resolvedNext}."
                        shouldBreak = true
                    } else if (step == MAX_HOPS) {
                        excessive = true
                        errorMessage = "Exceeded maximum hop limit ($MAX_HOPS redirects)."
                        shouldBreak = true
                    } else {
                        nextHopUrl = resolvedNext
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Network error during hop $step"
                break
            }
            val resolved = nextHopUrl
            if (shouldBreak || resolved == null) break
            currentUrl = resolved
        }

        val totalMs = ((System.nanoTime() - totalStartNs) / 1_000_000L).coerceAtLeast(0L)
        val redirectCount = hops.count { it.statusCode in setOf(301, 302, 303, 307, 308) }
        val finalDestination = hops.lastOrNull()?.let { last ->
            if (!followRedirects) last.requestUrl else (last.resolvedNextUrl ?: last.requestUrl)
        } ?: currentUrl.toString()

        RedirectTraceResult(
            initialUrl = normalized,
            finalUrl = finalDestination,
            hops = hops,
            redirectCount = redirectCount,
            loopDetected = loopDetected,
            excessiveRedirects = excessive,
            followRedirectsEnabled = followRedirects,
            totalDurationMs = totalMs,
            errorMessage = errorMessage
        )
    }
}
