package com.example.tools.jwt

import com.example.utils.FormatUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

data class JwtClaimItem(
    val key: String,
    val value: String,
    val humanReadable: String? = null
)

data class JwtInspectionResult(
    val headerJson: String,
    val payloadJson: String,
    val signaturePresent: Boolean,
    val signatureSegment: String,
    val algorithm: String,
    val issuer: String?,
    val subject: String?,
    val audience: String?,
    val issuedAtReadable: String?,
    val expirationReadable: String?,
    val notBeforeReadable: String?,
    val isExpiredByClock: Boolean?,
    val claims: List<JwtClaimItem>,
    val securityWarning: String = WARNING_UNVERIFIED
) {
    companion object {
        const val WARNING_UNVERIFIED = "Decoded only. Signature not verified."
    }
}

object JwtInspectorEngine {

    fun inspect(rawToken: String): Result<JwtInspectionResult> {
        val cleaned = rawToken.trim()
            .removePrefix("Bearer ")
            .removePrefix("bearer ")
            .trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Paste a JWT token to decode."))
        }

        val parts = cleaned.split(".")
        if (parts.size < 2 || parts.size > 3) {
            return Result.failure(
                IllegalArgumentException("Invalid JWT structure: expected 2 or 3 dot-separated segments, found ${parts.size}.")
            )
        }

        val headerText = try {
            decodeBase64Url(parts[0])
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Failed to decode JWT header segment: ${e.message}"))
        }

        val payloadText = try {
            decodeBase64Url(parts[1])
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Failed to decode JWT payload segment: ${e.message}"))
        }

        val headerJsonObj = try {
            JSONObject(headerText)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("JWT header is not valid JSON: ${e.message}"))
        }

        val payloadJsonObj = try {
            JSONObject(payloadText)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("JWT payload is not valid JSON: ${e.message}"))
        }

        val alg = headerJsonObj.optString("alg", "Unknown")
        val iss = if (payloadJsonObj.has("iss")) payloadJsonObj.opt("iss")?.toString() else null
        val sub = if (payloadJsonObj.has("sub")) payloadJsonObj.opt("sub")?.toString() else null
        val aud = if (payloadJsonObj.has("aud")) {
            when (val rawAud = payloadJsonObj.opt("aud")) {
                is JSONArray -> (0 until rawAud.length()).joinToString(", ") { rawAud.optString(it) }
                else -> rawAud?.toString()
            }
        } else null

        val iatSec = parseEpochLong(payloadJsonObj.opt("iat"))
        val expSec = parseEpochLong(payloadJsonObj.opt("exp"))
        val nbfSec = parseEpochLong(payloadJsonObj.opt("nbf"))

        val nowSec = System.currentTimeMillis() / 1000L
        val isExpired = expSec?.let { it < nowSec }

        val claims = mutableListOf<JwtClaimItem>()
        val keys = payloadJsonObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = payloadJsonObj.opt(k)?.toString().orEmpty()
            val readable = when (k) {
                "exp", "iat", "nbf", "auth_time" -> parseEpochLong(payloadJsonObj.opt(k))?.let {
                    FormatUtils.formatEpochSeconds(it)
                }
                else -> null
            }
            claims.add(JwtClaimItem(key = k, value = v, humanReadable = readable))
        }

        val sigSegment = parts.getOrElse(2) { "" }

        return Result.success(
            JwtInspectionResult(
                headerJson = headerJsonObj.toString(2),
                payloadJson = payloadJsonObj.toString(2),
                signaturePresent = sigSegment.isNotBlank(),
                signatureSegment = sigSegment,
                algorithm = alg,
                issuer = iss,
                subject = sub,
                audience = aud,
                issuedAtReadable = iatSec?.let { FormatUtils.formatEpochSeconds(it) },
                expirationReadable = expSec?.let { FormatUtils.formatEpochSeconds(it) },
                notBeforeReadable = nbfSec?.let { FormatUtils.formatEpochSeconds(it) },
                isExpiredByClock = isExpired,
                claims = claims
            )
        )
    }

    private fun decodeBase64Url(segment: String): String {
        val normalized = segment.replace('-', '+').replace('_', '/')
        val padded = when (normalized.length % 4) {
            2 -> "$normalized=="
            3 -> "$normalized="
            1 -> throw IllegalArgumentException("Corrupt Base64URL padding")
            else -> normalized
        }
        return String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
    }

    private fun parseEpochLong(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> value.toLongOrNull()
        else -> null
    }
}
