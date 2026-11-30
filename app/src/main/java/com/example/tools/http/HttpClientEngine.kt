package com.example.tools.http

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume

enum class HttpMethod(val supportsBody: Boolean) {
    GET(false),
    POST(true),
    PUT(true),
    PATCH(true),
    DELETE(true),
    HEAD(false),
    OPTIONS(false)
}

enum class RequestBodyType(val label: String, val defaultContentType: String) {
    RAW("Raw Text", "text/plain; charset=utf-8"),
    JSON("JSON", "application/json; charset=utf-8"),
    FORM_URL_ENCODED("Form URL Encoded", "application/x-www-form-urlencoded")
}

data class KeyValueItem(
    val id: Long = System.nanoTime(),
    val key: String = "",
    val value: String = "",
    val enabled: Boolean = true
)

data class HttpRequestConfig(
    val method: HttpMethod = HttpMethod.GET,
    val url: String = "",
    val queryParams: List<KeyValueItem> = emptyList(),
    val headers: List<KeyValueItem> = emptyList(),
    val bodyType: RequestBodyType = RequestBodyType.RAW,
    val bodyContent: String = "",
    val contentTypeOverride: String = "",
    val userAgent: String = "NEXBAR/1.0 (Android; Mobile Security Toolkit)",
    val timeoutSeconds: Int = 15,
    val followRedirects: Boolean = true
)

data class HttpResponseResult(
    val statusCode: Int,
    val statusMessage: String,
    val protocol: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val headers: List<Pair<String, String>>,
    val bodyText: String,
    val contentType: String,
    val finalUrl: String,
    val isJson: Boolean,
    val prettyJson: String?,
    val tlsProtocol: String?,
    val tlsCipherSuite: String?,
    val redirectCount: Int
)

sealed class HttpValidationResult {
    data class Valid(val finalUrl: HttpUrl) : HttpValidationResult()
    data class Invalid(val message: String) : HttpValidationResult()
}

sealed class HttpExecutionOutcome {
    data class Success(val response: HttpResponseResult) : HttpExecutionOutcome()
    data class Failure(val errorTitle: String, val errorMessage: String, val durationMs: Long) : HttpExecutionOutcome()
}

object HttpClientEngine {

    private val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .build()
    }

    fun validateRequest(config: HttpRequestConfig): HttpValidationResult {
        val rawUrl = config.url.trim()
        if (rawUrl.isEmpty()) {
            return HttpValidationResult.Invalid("Target URL cannot be empty.")
        }
        val normalized = if (!rawUrl.startsWith("http://", ignoreCase = true) &&
            !rawUrl.startsWith("https://", ignoreCase = true)
        ) {
            return HttpValidationResult.Invalid("URL must explicitly start with http:// or https://.")
        } else {
            rawUrl
        }

        val parsed = normalized.toHttpUrlOrNull()
            ?: return HttpValidationResult.Invalid("Malformed URL. Check scheme, host, and port syntax.")

        if (parsed.host.isBlank()) {
            return HttpValidationResult.Invalid("URL is missing a valid hostname.")
        }

        val builder = parsed.newBuilder()
        config.queryParams.filter { it.enabled && it.key.isNotBlank() }.forEach { param ->
            builder.addQueryParameter(param.key, param.value)
        }
        return HttpValidationResult.Valid(builder.build())
    }

    suspend fun executeRequest(config: HttpRequestConfig): HttpExecutionOutcome = withContext(Dispatchers.IO) {
        val validation = validateRequest(config)
        if (validation is HttpValidationResult.Invalid) {
            return@withContext HttpExecutionOutcome.Failure("Invalid Request", validation.message, 0L)
        }
        val targetUrl = (validation as HttpValidationResult.Valid).finalUrl

        val timeout = config.timeoutSeconds.coerceIn(5, 60).toLong()
        val client = baseClient.newBuilder()
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .callTimeout(timeout + 5, TimeUnit.SECONDS)
            .followRedirects(config.followRedirects)
            .followSslRedirects(config.followRedirects)
            .build()

        val requestBuilder = Request.Builder().url(targetUrl)

        val hasCustomUa = config.headers.any {
            it.enabled && it.key.equals("User-Agent", ignoreCase = true)
        }
        if (!hasCustomUa && config.userAgent.isNotBlank()) {
            requestBuilder.header("User-Agent", config.userAgent.trim())
        }

        config.headers.filter { it.enabled && it.key.isNotBlank() }.forEach { header ->
            try {
                requestBuilder.addHeader(header.key.trim(), header.value)
            } catch (e: IllegalArgumentException) {
                return@withContext HttpExecutionOutcome.Failure(
                    "Invalid Header",
                    "Header '${header.key}' contains invalid characters: ${e.message}",
                    0L
                )
            }
        }

        val body: RequestBody? = if (config.method.supportsBody) {
            buildRequestBody(config)
        } else {
            null
        }

        try {
            requestBuilder.method(config.method.name, body)
        } catch (e: IllegalArgumentException) {
            return@withContext HttpExecutionOutcome.Failure(
                "Invalid Method",
                e.message ?: "Unsupported HTTP method",
                0L
            )
        }

        val startTime = System.nanoTime()
        val call = client.newCall(requestBuilder.build())

        try {
            val response = awaitCall(call)
            val durationMs = ((System.nanoTime() - startTime) / 1_000_000L).coerceAtLeast(1L)
            response.use { resp ->
                val rawBytes = resp.body?.bytes() ?: ByteArray(0)
                val bodyText = if (rawBytes.isEmpty()) "" else String(rawBytes, Charsets.UTF_8)
                val contentType = resp.header("Content-Type") ?: ""
                val responseHeaders = (0 until resp.headers.size).map { idx ->
                    resp.headers.name(idx) to resp.headers.value(idx)
                }

                val (isJson, prettyJson) = tryFormatJsonIfApplicable(bodyText, contentType)

                var priorCount = 0
                var prior = resp.priorResponse
                while (prior != null) {
                    priorCount++
                    prior = prior.priorResponse
                }

                HttpExecutionOutcome.Success(
                    HttpResponseResult(
                        statusCode = resp.code,
                        statusMessage = resp.message.ifBlank { defaultStatusReason(resp.code) },
                        protocol = resp.protocol.toString().uppercase(),
                        durationMs = durationMs,
                        sizeBytes = rawBytes.size.toLong(),
                        headers = responseHeaders,
                        bodyText = bodyText,
                        contentType = contentType,
                        finalUrl = resp.request.url.toString(),
                        isJson = isJson,
                        prettyJson = prettyJson,
                        tlsProtocol = resp.handshake?.tlsVersion?.javaName,
                        tlsCipherSuite = resp.handshake?.cipherSuite?.javaName,
                        redirectCount = priorCount
                    )
                )
            }
        } catch (e: SocketTimeoutException) {
            val durationMs = (System.nanoTime() - startTime) / 1_000_000L
            HttpExecutionOutcome.Failure(
                "Request Timed Out",
                "Server did not respond within ${timeout}s (${e.message ?: "timeout"}).",
                durationMs
            )
        } catch (e: UnknownHostException) {
            val durationMs = (System.nanoTime() - startTime) / 1_000_000L
            HttpExecutionOutcome.Failure(
                "DNS Resolution Failed",
                "Could not resolve host '${targetUrl.host}'. Verify domain spelling and connectivity.",
                durationMs
            )
        } catch (e: SSLException) {
            val durationMs = (System.nanoTime() - startTime) / 1_000_000L
            HttpExecutionOutcome.Failure(
                "TLS / Certificate Verification Error",
                "Secure connection rejected: ${e.message ?: "Untrusted or invalid TLS configuration."}",
                durationMs
            )
        } catch (e: IOException) {
            val durationMs = (System.nanoTime() - startTime) / 1_000_000L
            val msg = if (call.isCanceled()) "Request was cancelled by user." else (e.message ?: "Network I/O failure")
            val title = if (call.isCanceled()) "Request Cancelled" else "Connection Error"
            HttpExecutionOutcome.Failure(title, msg, durationMs)
        }
    }

    private suspend fun awaitCall(call: Call): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWith(Result.failure(e))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    private fun buildRequestBody(config: HttpRequestConfig): RequestBody {
        val effectiveContentType = config.contentTypeOverride.trim()
            .ifBlank { config.bodyType.defaultContentType }

        return when (config.bodyType) {
            RequestBodyType.FORM_URL_ENCODED -> {
                val formBuilder = FormBody.Builder()
                val raw = config.bodyContent.trim()
                if (raw.isNotEmpty()) {
                    raw.split("&").forEach { pair ->
                        val parts = pair.split("=", limit = 2)
                        if (parts[0].isNotBlank()) {
                            formBuilder.add(parts[0], parts.getOrElse(1) { "" })
                        }
                    }
                }
                formBuilder.build()
            }
            RequestBodyType.JSON, RequestBodyType.RAW -> {
                config.bodyContent.toRequestBody(effectiveContentType.toMediaTypeOrNull())
            }
        }
    }

    fun tryFormatJsonIfApplicable(body: String, contentType: String): Pair<Boolean, String?> {
        val trimmed = body.trim()
        val looksLikeJson = contentType.contains("json", ignoreCase = true) ||
            trimmed.startsWith("{") || trimmed.startsWith("[")
        if (!looksLikeJson || trimmed.isEmpty()) return false to null

        return try {
            val pretty = when {
                trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                else -> return false to null
            }
            true to pretty
        } catch (_: Exception) {
            false to null
        }
    }

    fun exportAsCurl(config: HttpRequestConfig): String {
        val validation = validateRequest(config)
        val urlString = when (validation) {
            is HttpValidationResult.Valid -> validation.finalUrl.toString()
            is HttpValidationResult.Invalid -> config.url.trim().ifBlank { "https://example.com" }
        }
        val sb = StringBuilder("curl -X ${config.method.name}")
        if (config.followRedirects) {
            sb.append(" -L")
        }
        val hasCustomUa = config.headers.any { it.enabled && it.key.equals("User-Agent", ignoreCase = true) }
        if (!hasCustomUa && config.userAgent.isNotBlank()) {
            sb.append(" -A '${escapeSingleQuotes(config.userAgent.trim())}'")
        }
        config.headers.filter { it.enabled && it.key.isNotBlank() }.forEach { h ->
            sb.append(" -H '${escapeSingleQuotes("${h.key.trim()}: ${h.value}")}'")
        }
        if (config.method.supportsBody && config.bodyContent.isNotEmpty()) {
            val hasCt = config.headers.any { it.enabled && it.key.equals("Content-Type", ignoreCase = true) }
            if (!hasCt) {
                val ct = config.contentTypeOverride.ifBlank { config.bodyType.defaultContentType }
                sb.append(" -H 'Content-Type: ${escapeSingleQuotes(ct)}'")
            }
            sb.append(" --data-raw '${escapeSingleQuotes(config.bodyContent)}'")
        }
        sb.append(" '${escapeSingleQuotes(urlString)}'")
        return sb.toString()
    }

    private fun escapeSingleQuotes(input: String): String = input.replace("'", "'\\''")

    fun defaultStatusReason(code: Int): String = when (code) {
        200 -> "OK"
        201 -> "Created"
        202 -> "Accepted"
        204 -> "No Content"
        301 -> "Moved Permanently"
        302 -> "Found"
        304 -> "Not Modified"
        307 -> "Temporary Redirect"
        308 -> "Permanent Redirect"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        503 -> "Service Unavailable"
        else -> "HTTP $code"
    }
}
