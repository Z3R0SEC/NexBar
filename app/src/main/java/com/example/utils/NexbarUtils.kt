package com.example.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ClipboardUtils {
    fun copyText(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun pasteText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val item = clipboard?.primaryClip?.getItemAt(0) ?: return null
        return item.coerceToText(context)?.toString()
    }
}

object FormatUtils {
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
            .withZone(ZoneId.systemDefault())

    fun formatTimestamp(epochMillis: Long): String {
        return dateTimeFormatter.format(Instant.ofEpochMilli(epochMillis))
    }

    fun formatEpochSeconds(epochSeconds: Long): String {
        return dateTimeFormatter.format(Instant.ofEpochSecond(epochSeconds))
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes < 0) return "0 B"
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}

object SensitiveDataSanitizer {
    private val sensitiveHeaderNames = setOf(
        "authorization",
        "proxy-authorization",
        "cookie",
        "set-cookie",
        "x-api-key",
        "x-auth-token",
        "x-access-token",
        "x-session-id",
        "api-key"
    )

    private val sensitiveBodyRegex = Regex(
        """(?i)("(?:password|passwd|secret|token|access_token|refresh_token|api_key|apikey|authorization)"\s*:\s*)"[^"]*""""
    )

    private val sensitiveFormRegex = Regex(
        """(?i)\b(password|passwd|secret|token|access_token|refresh_token|api_key)=([^&\s]+)"""
    )

    fun isSensitiveHeader(name: String): Boolean {
        return name.trim().lowercase(Locale.US) in sensitiveHeaderNames
    }

    fun containsSensitiveData(headers: List<Pair<String, String>>, body: String): Boolean {
        val hasSensitiveHeader = headers.any { isSensitiveHeader(it.first) && it.second.isNotBlank() }
        if (hasSensitiveHeader) return true
        return sensitiveBodyRegex.containsMatchIn(body) || sensitiveFormRegex.containsMatchIn(body)
    }

    fun redactHeaders(headers: List<Pair<String, String>>): List<Pair<String, String>> {
        return headers.map { (k, v) ->
            if (isSensitiveHeader(k) && v.isNotBlank()) k to "[REDACTED]" else k to v
        }
    }

    fun redactBody(body: String): String {
        if (body.isBlank()) return body
        var sanitized = sensitiveBodyRegex.replace(body) { match ->
            "${match.groupValues[1]}\"[REDACTED]\""
        }
        sanitized = sensitiveFormRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}=[REDACTED]"
        }
        return sanitized
    }
}
