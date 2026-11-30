package com.example.tools.url

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ParsedQueryParam(
    val id: Long = System.nanoTime(),
    val key: String,
    val value: String
)

data class ParsedUrlResult(
    val rawUrl: String,
    val scheme: String,
    val userInfo: String,
    val host: String,
    val explicitPort: String,
    val effectivePort: Int?,
    val path: String,
    val rawQuery: String,
    val queryParams: List<ParsedQueryParam>,
    val fragment: String
)

object UrlToolkitEngine {

    fun parseUrl(input: String): Result<ParsedUrlResult> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a URL to parse."))
        }
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme.isBlank()) {
                return Result.failure(IllegalArgumentException("URL scheme is missing (e.g., https://)."))
            }
            val host = uri.host.orEmpty()
            val explicitPort = if (uri.port != -1) uri.port.toString() else ""
            val effectivePort = when {
                uri.port != -1 -> uri.port
                scheme == "https" -> 443
                scheme == "http" -> 80
                scheme == "ftp" -> 21
                scheme == "ws" -> 80
                scheme == "wss" -> 443
                else -> null
            }
            val rawQuery = uri.rawQuery.orEmpty()
            val params = parseQueryString(rawQuery)
            Result.success(
                ParsedUrlResult(
                    rawUrl = trimmed,
                    scheme = scheme,
                    userInfo = uri.userInfo.orEmpty(),
                    host = host,
                    explicitPort = explicitPort,
                    effectivePort = effectivePort,
                    path = uri.rawPath.orEmpty().ifEmpty { "/" },
                    rawQuery = rawQuery,
                    queryParams = params,
                    fragment = uri.rawFragment?.let { decodeComponent(it) }.orEmpty()
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid URL syntax: ${e.message ?: "parse error"}"))
        }
    }

    fun parseQueryString(rawQuery: String): List<ParsedQueryParam> {
        if (rawQuery.isBlank()) return emptyList()
        val cleaned = rawQuery.removePrefix("?")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split("&").mapNotNull { pair ->
            if (pair.isEmpty()) return@mapNotNull null
            val idx = pair.indexOf('=')
            if (idx == -1) {
                ParsedQueryParam(key = decodeComponent(pair), value = "")
            } else {
                val k = decodeComponent(pair.substring(0, idx))
                val v = decodeComponent(pair.substring(idx + 1))
                ParsedQueryParam(key = k, value = v)
            }
        }
    }

    fun rebuildUrl(
        scheme: String,
        host: String,
        port: String,
        path: String,
        queryParams: List<ParsedQueryParam>,
        fragment: String,
        userInfo: String = ""
    ): Result<String> {
        val cleanScheme = scheme.trim().lowercase()
        val cleanHost = host.trim()
        if (cleanScheme.isBlank()) return Result.failure(IllegalArgumentException("Scheme cannot be empty."))
        if (cleanHost.isBlank()) return Result.failure(IllegalArgumentException("Host cannot be empty."))

        val cleanPort = port.trim()
        if (cleanPort.isNotEmpty()) {
            val portNum = cleanPort.toIntOrNull()
                ?: return Result.failure(IllegalArgumentException("Port must be a valid number."))
            if (portNum !in 1..65535) {
                return Result.failure(IllegalArgumentException("Port must be between 1 and 65535."))
            }
        }

        val normalizedPath = path.trim().let {
            when {
                it.isEmpty() -> ""
                it.startsWith("/") -> it
                else -> "/$it"
            }
        }

        val sb = StringBuilder()
        sb.append(cleanScheme).append("://")
        if (userInfo.isNotBlank()) {
            sb.append(userInfo.trim()).append("@")
        }
        sb.append(cleanHost)
        if (cleanPort.isNotEmpty()) {
            sb.append(":").append(cleanPort)
        }
        sb.append(normalizedPath)

        val validParams = queryParams.filter { it.key.isNotBlank() }
        if (validParams.isNotEmpty()) {
            sb.append("?")
            sb.append(validParams.joinToString("&") { param ->
                "${encodeComponent(param.key)}=${encodeComponent(param.value)}"
            })
        }
        if (fragment.isNotBlank()) {
            sb.append("#").append(encodeComponent(fragment.trim()))
        }
        return Result.success(sb.toString())
    }

    fun encodeComponent(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }

    fun decodeComponent(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }
}
