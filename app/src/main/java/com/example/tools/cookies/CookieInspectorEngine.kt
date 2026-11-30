package com.example.tools.cookies

data class ParsedCookie(
    val name: String,
    val value: String,
    val domain: String? = null,
    val path: String? = null,
    val expires: String? = null,
    val maxAge: String? = null,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val sameSite: String? = null,
    val isSetCookieHeader: Boolean = true,
    val securityNotes: List<String> = emptyList()
)

object CookieInspectorEngine {

    fun parseCookies(rawInput: String): List<ParsedCookie> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val results = mutableListOf<ParsedCookie>()

        for (line in lines) {
            val cleanedLine = line
                .removePrefix("Set-Cookie:")
                .removePrefix("set-cookie:")
                .removePrefix("Cookie:")
                .removePrefix("cookie:")
                .trim()

            if (line.startsWith("Set-Cookie:", ignoreCase = true) || looksLikeSetCookie(cleanedLine)) {
                parseSingleSetCookie(cleanedLine)?.let { results.add(it) }
            } else {
                // Cookie request header format: name1=val1; name2=val2
                cleanedLine.split(";").map { it.trim() }.filter { it.contains("=") }.forEach { pair ->
                    val idx = pair.indexOf('=')
                    val name = pair.substring(0, idx).trim()
                    val value = pair.substring(idx + 1).trim()
                    if (name.isNotEmpty()) {
                        results.add(
                            ParsedCookie(
                                name = name,
                                value = value,
                                isSetCookieHeader = false,
                                securityNotes = listOf("Client Cookie request header (attributes like HttpOnly/Secure are only sent in Set-Cookie response headers).")
                            )
                        )
                    }
                }
            }
        }
        return results
    }

    private fun looksLikeSetCookie(line: String): Boolean {
        val lower = line.lowercase()
        return lower.contains("; secure") ||
            lower.contains(";secure") ||
            lower.contains("; httponly") ||
            lower.contains(";httponly") ||
            lower.contains("samesite=") ||
            lower.contains("max-age=") ||
            lower.contains("expires=") ||
            lower.contains("domain=") ||
            lower.contains("path=")
    }

    private fun parseSingleSetCookie(raw: String): ParsedCookie? {
        val parts = raw.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        val nameVal = parts[0]
        val eqIdx = nameVal.indexOf('=')
        if (eqIdx <= 0) return null

        val name = nameVal.substring(0, eqIdx).trim()
        val value = nameVal.substring(eqIdx + 1).trim()

        var domain: String? = null
        var path: String? = null
        var expires: String? = null
        var maxAge: String? = null
        var secure = false
        var httpOnly = false
        var sameSite: String? = null

        for (i in 1 until parts.size) {
            val attr = parts[i]
            val attrEq = attr.indexOf('=')
            val attrKey = (if (attrEq != -1) attr.substring(0, attrEq) else attr).trim().lowercase()
            val attrVal = if (attrEq != -1) attr.substring(attrEq + 1).trim() else ""

            when (attrKey) {
                "domain" -> domain = attrVal
                "path" -> path = attrVal
                "expires" -> expires = attrVal
                "max-age" -> maxAge = attrVal
                "secure" -> secure = true
                "httponly" -> httpOnly = true
                "samesite" -> sameSite = attrVal
            }
        }

        val notes = mutableListOf<String>()
        if (!secure) notes.add("Missing 'Secure' flag — cookie may be transmitted over unencrypted HTTP.")
        if (!httpOnly) notes.add("Missing 'HttpOnly' flag — accessible via document.cookie in browser scripts.")
        if (sameSite.isNullOrBlank()) {
            notes.add("No explicit 'SameSite' attribute (modern browsers default to Lax).")
        } else if (sameSite.equals("None", ignoreCase = true) && !secure) {
            notes.add("'SameSite=None' requires the 'Secure' attribute in modern browsers.")
        }
        if (name.startsWith("__Host-") && (!secure || path != "/" || domain != null)) {
            notes.add("'__Host-' prefix requires Secure, Path=/, and no Domain attribute.")
        }
        if (name.startsWith("__Secure-") && !secure) {
            notes.add("'__Secure-' prefix requires the Secure attribute.")
        }

        return ParsedCookie(
            name = name,
            value = value,
            domain = domain,
            path = path,
            expires = expires,
            maxAge = maxAge,
            secure = secure,
            httpOnly = httpOnly,
            sameSite = sameSite,
            isSetCookieHeader = true,
            securityNotes = notes
        )
    }
}
