package com.example.tools.curl

import com.example.tools.http.HttpMethod
import com.example.tools.http.HttpRequestConfig
import com.example.tools.http.KeyValueItem
import com.example.tools.http.RequestBodyType
import java.util.Base64

data class CurlParseResult(
    val config: HttpRequestConfig,
    val warnings: List<String>,
    val errorMessage: String? = null
)

/**
 * Pure Kotlin cURL parser. Never executes shell commands.
 */
object CurlParserEngine {

    fun parse(rawCommand: String): CurlParseResult {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return CurlParseResult(
                config = HttpRequestConfig(),
                warnings = emptyList(),
                errorMessage = "Paste a cURL command to parse."
            )
        }

        val tokens = tokenizeShell(trimmed)
        if (tokens.isEmpty()) {
            return CurlParseResult(HttpRequestConfig(), emptyList(), "No valid tokens found in input.")
        }

        val warnings = mutableListOf<String>()
        var idx = if (tokens[0].equals("curl", ignoreCase = true)) 1 else 0

        var method: HttpMethod? = null
        var url = ""
        val headers = mutableListOf<KeyValueItem>()
        var userAgent = ""
        var bodyParts = mutableListOf<String>()
        var followRedirects = false
        var timeoutSec = 15
        var isFormUrlEncoded = false

        while (idx < tokens.size) {
            val token = tokens[idx]
            when {
                token == "-X" || token == "--request" -> {
                    val m = tokens.getOrNull(++idx)?.uppercase()
                    val parsedMethod = m?.let { runCatching { HttpMethod.valueOf(it) }.getOrNull() }
                    if (parsedMethod != null) {
                        method = parsedMethod
                    } else {
                        warnings.add("Unsupported or missing HTTP method '${m ?: ""}' after $token.")
                    }
                }
                token.startsWith("-X") && token.length > 2 -> {
                    val m = token.substring(2).uppercase()
                    val parsedMethod = runCatching { HttpMethod.valueOf(m) }.getOrNull()
                    if (parsedMethod != null) method = parsedMethod else warnings.add("Unsupported HTTP method '$m'.")
                }
                token == "-H" || token == "--header" -> {
                    val rawHeader = tokens.getOrNull(++idx)
                    if (rawHeader != null) {
                        val colonIdx = rawHeader.indexOf(':')
                        if (colonIdx > 0) {
                            val k = rawHeader.substring(0, colonIdx).trim()
                            val v = rawHeader.substring(colonIdx + 1).trim()
                            headers.add(KeyValueItem(key = k, value = v))
                        } else {
                            warnings.add("Ignored malformed header '$rawHeader'.")
                        }
                    } else {
                        warnings.add("Missing value after $token.")
                    }
                }
                token == "-A" || token == "--user-agent" -> {
                    userAgent = tokens.getOrNull(++idx).orEmpty()
                }
                token == "-b" || token == "--cookie" -> {
                    val cookieVal = tokens.getOrNull(++idx)
                    if (!cookieVal.isNullOrBlank()) {
                        headers.add(KeyValueItem(key = "Cookie", value = cookieVal))
                    }
                }
                token == "-u" || token == "--user" -> {
                    val creds = tokens.getOrNull(++idx)
                    if (!creds.isNullOrBlank()) {
                        val encoded = Base64.getEncoder().encodeToString(creds.toByteArray(Charsets.UTF_8))
                        headers.add(KeyValueItem(key = "Authorization", value = "Basic $encoded"))
                        warnings.add("Converted -u/--user credentials into a Basic Authorization header.")
                    }
                }
                token == "-d" || token == "--data" || token == "--data-raw" ||
                    token == "--data-binary" || token == "--data-ascii" -> {
                    val data = tokens.getOrNull(++idx).orEmpty()
                    bodyParts.add(data)
                }
                token == "--data-urlencode" -> {
                    val data = tokens.getOrNull(++idx).orEmpty()
                    bodyParts.add(data)
                    isFormUrlEncoded = true
                }
                token == "-L" || token == "--location" -> {
                    followRedirects = true
                }
                token == "-I" || token == "--head" -> {
                    method = HttpMethod.HEAD
                }
                token == "-G" || token == "--get" -> {
                    method = HttpMethod.GET
                }
                token == "-m" || token == "--max-time" -> {
                    val sec = tokens.getOrNull(++idx)?.toIntOrNull()
                    if (sec != null) timeoutSec = sec.coerceIn(5, 60)
                    else warnings.add("Invalid timeout value after $token.")
                }
                token == "--url" -> {
                    url = tokens.getOrNull(++idx).orEmpty()
                }
                token == "--compressed" -> {
                    // Handled transparently by OkHttp gzip decompression
                }
                token == "-k" || token == "--insecure" -> {
                    warnings.add("Unsupported flag '$token': NEXBAR enforces standard TLS certificate verification and will not disable TLS checks.")
                }
                token == "-v" || token == "--verbose" || token == "-s" || token == "--silent" ||
                    token == "-i" || token == "--include" -> {
                    warnings.add("Flag '$token' is a CLI output modifier and is not needed in HTTP Lab.")
                }
                token.startsWith("-") -> {
                    warnings.add("Unsupported cURL flag '$token' was not imported.")
                }
                else -> {
                    if (url.isEmpty()) {
                        url = token
                    } else {
                        warnings.add("Extra positional argument '$token' was ignored.")
                    }
                }
            }
            idx++
        }

        if (url.isBlank()) {
            return CurlParseResult(
                config = HttpRequestConfig(),
                warnings = warnings,
                errorMessage = "Could not find a target URL in the cURL command."
            )
        }

        val normalizedUrl = if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            "https://$url"
        } else {
            url
        }

        val combinedBody = bodyParts.joinToString("&")
        val contentTypeHeader = headers.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value.orEmpty()
        val bodyType = when {
            isFormUrlEncoded || contentTypeHeader.contains("x-www-form-urlencoded", ignoreCase = true) ->
                RequestBodyType.FORM_URL_ENCODED
            contentTypeHeader.contains("json", ignoreCase = true) ||
                combinedBody.trim().startsWith("{") || combinedBody.trim().startsWith("[") ->
                RequestBodyType.JSON
            else -> RequestBodyType.RAW
        }

        val effectiveMethod = method ?: if (combinedBody.isNotEmpty()) HttpMethod.POST else HttpMethod.GET

        val config = HttpRequestConfig(
            method = effectiveMethod,
            url = normalizedUrl,
            headers = headers,
            bodyType = bodyType,
            bodyContent = combinedBody,
            contentTypeOverride = contentTypeHeader,
            userAgent = userAgent.ifBlank { "NEXBAR/1.0 (Android; Mobile Security Toolkit)" },
            timeoutSeconds = timeoutSec,
            followRedirects = followRedirects
        )

        return CurlParseResult(config = config, warnings = warnings)
    }

    fun tokenizeShell(input: String): List<String> {
        val normalized = input.replace("\\\r\n", " ").replace("\\\n", " ")
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inSingleQuote = false
        var inDoubleQuote = false
        var escaped = false
        var tokenStarted = false

        for (ch in normalized) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                    tokenStarted = true
                }
                ch == '\\' && !inSingleQuote -> {
                    escaped = true
                    tokenStarted = true
                }
                ch == '\'' && !inDoubleQuote -> {
                    inSingleQuote = !inSingleQuote
                    tokenStarted = true
                }
                ch == '"' && !inSingleQuote -> {
                    inDoubleQuote = !inDoubleQuote
                    tokenStarted = true
                }
                ch.isWhitespace() && !inSingleQuote && !inDoubleQuote -> {
                    if (tokenStarted) {
                        tokens.add(current.toString())
                        current.setLength(0)
                        tokenStarted = false
                    }
                }
                else -> {
                    current.append(ch)
                    tokenStarted = true
                }
            }
        }
        if (tokenStarted) {
            tokens.add(current.toString())
        }
        return tokens
    }
}
