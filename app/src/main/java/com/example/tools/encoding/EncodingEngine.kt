package com.example.tools.encoding

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

enum class EncodingOperation(val label: String, val supportsSwap: Boolean = true) {
    BASE64_ENCODE("Base64 Encode"),
    BASE64_DECODE("Base64 Decode"),
    URL_ENCODE("URL Encode"),
    URL_DECODE("URL Decode"),
    HTML_ENCODE("HTML Entity Encode"),
    HTML_DECODE("HTML Entity Decode"),
    UNICODE_ENCODE("Unicode Escape (\\uXXXX)"),
    UNICODE_DECODE("Unicode Unescape"),
    HEX_ENCODE("Hex Encode"),
    HEX_DECODE("Hex Decode"),
    BINARY_ENCODE("Binary (8-bit) Encode"),
    BINARY_DECODE("Binary (8-bit) Decode"),
    ASCII_ENCODE("ASCII Decimal Encode"),
    ASCII_DECODE("ASCII Decimal Decode")
}

object EncodingEngine {

    fun transform(operation: EncodingOperation, input: String): Result<String> {
        if (input.isEmpty()) return Result.success("")
        return try {
            val out = when (operation) {
                EncodingOperation.BASE64_ENCODE -> Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))
                EncodingOperation.BASE64_DECODE -> decodeBase64(input)
                EncodingOperation.URL_ENCODE -> URLEncoder.encode(input, StandardCharsets.UTF_8.name()).replace("+", "%20")
                EncodingOperation.URL_DECODE -> decodeUrl(input)
                EncodingOperation.HTML_ENCODE -> encodeHtmlEntities(input)
                EncodingOperation.HTML_DECODE -> decodeHtmlEntities(input)
                EncodingOperation.UNICODE_ENCODE -> encodeUnicodeEscapes(input)
                EncodingOperation.UNICODE_DECODE -> decodeUnicodeEscapes(input)
                EncodingOperation.HEX_ENCODE -> encodeHex(input)
                EncodingOperation.HEX_DECODE -> decodeHex(input)
                EncodingOperation.BINARY_ENCODE -> encodeBinary(input)
                EncodingOperation.BINARY_DECODE -> decodeBinary(input)
                EncodingOperation.ASCII_ENCODE -> encodeAsciiDecimal(input)
                EncodingOperation.ASCII_DECODE -> decodeAsciiDecimal(input)
            }
            Result.success(out)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Conversion failed for ${operation.label}."))
        }
    }

    private fun decodeBase64(input: String): String {
        val cleaned = input.trim().replace("\n", "").replace("\r", "")
        val normalized = cleaned.replace('-', '+').replace('_', '/')
        val padded = when (normalized.length % 4) {
            2 -> "$normalized=="
            3 -> "$normalized="
            1 -> throw IllegalArgumentException("Invalid Base64 length.")
            else -> normalized
        }
        val bytes = Base64.getDecoder().decode(padded)
        return String(bytes, Charsets.UTF_8)
    }

    private fun decodeUrl(input: String): String {
        return try {
            URLDecoder.decode(input, StandardCharsets.UTF_8.name())
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Malformed percent-encoded sequence: ${e.message}")
        }
    }

    private fun encodeHtmlEntities(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> if (ch.code > 127) sb.append("&#${ch.code};") else sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun decodeHtmlEntities(input: String): String {
        val named = mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to "\u00A0"
        )
        val regex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
        return regex.replace(input) { match ->
            val token = match.groupValues[1]
            when {
                token.startsWith("#x", ignoreCase = true) -> {
                    val code = token.substring(2).toIntOrNull(16)
                    if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else match.value
                }
                token.startsWith("#") -> {
                    val code = token.substring(1).toIntOrNull(10)
                    if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else match.value
                }
                else -> named[token.lowercase()] ?: match.value
            }
        }
    }

    private fun encodeUnicodeEscapes(input: String): String {
        return buildString {
            input.forEach { ch ->
                append(String.format("\\u%04X", ch.code))
            }
        }
    }

    private fun decodeUnicodeEscapes(input: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input[i] == '\\' && i + 1 < input.length && (input[i + 1] == 'u' || input[i + 1] == 'U')) {
                if (i + 6 > input.length) {
                    throw IllegalArgumentException("Incomplete Unicode escape sequence at index $i.")
                }
                val hex = input.substring(i + 2, i + 6)
                val code = hex.toIntOrNull(16)
                    ?: throw IllegalArgumentException("Invalid hex digits '$hex' in Unicode escape at index $i.")
                sb.append(code.toChar())
                i += 6
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
    }

    private fun encodeHex(input: String): String {
        return input.toByteArray(Charsets.UTF_8).joinToString("") { byte ->
            String.format("%02x", byte.toInt() and 0xFF)
        }
    }

    private fun decodeHex(input: String): String {
        val cleaned = input.trim()
            .replace("0x", "", ignoreCase = true)
            .replace(Regex("[\\s:,-]+"), "")
        if (cleaned.isEmpty()) return ""
        if (cleaned.length % 2 != 0) {
            throw IllegalArgumentException("Hex string must have an even number of characters (got ${cleaned.length}).")
        }
        val bytes = ByteArray(cleaned.length / 2)
        for (i in bytes.indices) {
            val byteStr = cleaned.substring(i * 2, i * 2 + 2)
            val parsed = byteStr.toIntOrNull(16)
                ?: throw IllegalArgumentException("Invalid hex byte '$byteStr' at position ${i * 2}.")
            bytes[i] = parsed.toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun encodeBinary(input: String): String {
        return input.toByteArray(Charsets.UTF_8).joinToString(" ") { byte ->
            Integer.toBinaryString(byte.toInt() and 0xFF).padStart(8, '0')
        }
    }

    private fun decodeBinary(input: String): String {
        val tokens = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        val bytes = ByteArray(tokens.size)
        tokens.forEachIndexed { idx, token ->
            if (!token.matches(Regex("[01]{1,8}"))) {
                throw IllegalArgumentException("Invalid 8-bit binary token '$token' at group ${idx + 1}.")
            }
            bytes[idx] = token.toInt(2).toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun encodeAsciiDecimal(input: String): String {
        return input.toByteArray(Charsets.UTF_8).joinToString(" ") { byte ->
            (byte.toInt() and 0xFF).toString()
        }
    }

    private fun decodeAsciiDecimal(input: String): String {
        val tokens = input.trim().split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        val bytes = ByteArray(tokens.size)
        tokens.forEachIndexed { idx, token ->
            val value = token.toIntOrNull()
                ?: throw IllegalArgumentException("Invalid ASCII decimal code '$token' at item ${idx + 1}.")
            if (value !in 0..255) {
                throw IllegalArgumentException("Byte value '$value' out of 0..255 range.")
            }
            bytes[idx] = value.toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    fun oppositeOperation(op: EncodingOperation): EncodingOperation = when (op) {
        EncodingOperation.BASE64_ENCODE -> EncodingOperation.BASE64_DECODE
        EncodingOperation.BASE64_DECODE -> EncodingOperation.BASE64_ENCODE
        EncodingOperation.URL_ENCODE -> EncodingOperation.URL_DECODE
        EncodingOperation.URL_DECODE -> EncodingOperation.URL_ENCODE
        EncodingOperation.HTML_ENCODE -> EncodingOperation.HTML_DECODE
        EncodingOperation.HTML_DECODE -> EncodingOperation.HTML_ENCODE
        EncodingOperation.UNICODE_ENCODE -> EncodingOperation.UNICODE_DECODE
        EncodingOperation.UNICODE_DECODE -> EncodingOperation.UNICODE_ENCODE
        EncodingOperation.HEX_ENCODE -> EncodingOperation.HEX_DECODE
        EncodingOperation.HEX_DECODE -> EncodingOperation.HEX_ENCODE
        EncodingOperation.BINARY_ENCODE -> EncodingOperation.BINARY_DECODE
        EncodingOperation.BINARY_DECODE -> EncodingOperation.BINARY_ENCODE
        EncodingOperation.ASCII_ENCODE -> EncodingOperation.ASCII_DECODE
        EncodingOperation.ASCII_DECODE -> EncodingOperation.ASCII_ENCODE
    }
}
