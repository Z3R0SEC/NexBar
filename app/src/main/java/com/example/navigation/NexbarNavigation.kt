package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shortcut
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

enum class ToolCategory(val label: String) {
    HTTP("HTTP"),
    WEB("Web"),
    ENCODING("Encoding"),
    CRYPTO("Crypto"),
    NETWORK("Network"),
    DEVELOPER("Developer"),
    UTILITIES("Utilities")
}

data class NexbarToolDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val route: String,
    val icon: ImageVector,
    val isOfflineCapable: Boolean,
    val keywords: List<String> = emptyList()
)

object NexbarRoutes {
    const val HOME = "home"
    const val TOOLS = "tools"
    const val HTTP_LAB = "http_lab"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    const val URL_TOOLKIT = "tool/url_toolkit"
    const val ENCODING_LAB = "tool/encoding_lab"
    const val HASHING_LAB = "tool/hashing_lab"
    const val JWT_INSPECTOR = "tool/jwt_inspector"
    const val VIEWER_LAB = "tool/viewer_lab"
    const val REGEX_LAB = "tool/regex_lab"
    const val DNS_LOOKUP = "tool/dns_lookup"
    const val TLS_INSPECTOR = "tool/tls_inspector"
    const val SECURITY_HEADERS = "tool/security_headers"
    const val REDIRECT_INSPECTOR = "tool/redirect_inspector"
    const val COOKIE_INSPECTOR = "tool/cookie_inspector"
    const val IP_DOMAIN_INFO = "tool/ip_domain_info"
    const val CURL_IMPORTER = "tool/curl_importer"
    const val SNIPPETS = "tool/snippets"
    const val WORKSPACES = "tool/workspaces"
}

data class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

object NexbarToolCatalog {
    val bottomNavItems = listOf(
        BottomNavDestination(NexbarRoutes.HOME, "Home", Icons.Outlined.Home),
        BottomNavDestination(NexbarRoutes.TOOLS, "Tools", Icons.Outlined.Widgets),
        BottomNavDestination(NexbarRoutes.HTTP_LAB, "HTTP Lab", Icons.Outlined.Http),
        BottomNavDestination(NexbarRoutes.HISTORY, "History", Icons.Outlined.History),
        BottomNavDestination(NexbarRoutes.SETTINGS, "Settings", Icons.Outlined.Settings)
    )

    val allTools: List<NexbarToolDef> = listOf(
        NexbarToolDef(
            id = "http_lab",
            title = "HTTP Request Lab",
            subtitle = "Build, send, inspect & export real HTTP requests",
            category = ToolCategory.HTTP,
            route = NexbarRoutes.HTTP_LAB,
            icon = Icons.Outlined.Http,
            isOfflineCapable = false,
            keywords = listOf("rest", "api", "get", "post", "curl", "headers", "body")
        ),
        NexbarToolDef(
            id = "url_toolkit",
            title = "URL Toolkit",
            subtitle = "Parse, edit query params, encode, decode & rebuild URLs",
            category = ToolCategory.WEB,
            route = NexbarRoutes.URL_TOOLKIT,
            icon = Icons.Outlined.Link,
            isOfflineCapable = true,
            keywords = listOf("uri", "query", "fragment", "scheme", "port", "host")
        ),
        NexbarToolDef(
            id = "encoding_lab",
            title = "Encoding Lab",
            subtitle = "Base64, URL, HTML, Unicode, Hex, Binary & ASCII",
            category = ToolCategory.ENCODING,
            route = NexbarRoutes.ENCODING_LAB,
            icon = Icons.Outlined.Code,
            isOfflineCapable = true,
            keywords = listOf("base64", "hex", "binary", "ascii", "unicode", "html", "decode")
        ),
        NexbarToolDef(
            id = "hashing_lab",
            title = "Hashing Lab",
            subtitle = "MD5, SHA-1, SHA-256, SHA-384, SHA-512 for text & files",
            category = ToolCategory.CRYPTO,
            route = NexbarRoutes.HASHING_LAB,
            icon = Icons.Outlined.Fingerprint,
            isOfflineCapable = true,
            keywords = listOf("hash", "digest", "sha256", "md5", "checksum", "file")
        ),
        NexbarToolDef(
            id = "jwt_inspector",
            title = "JWT Inspector",
            subtitle = "Decode headers, claims & timestamps locally",
            category = ToolCategory.CRYPTO,
            route = NexbarRoutes.JWT_INSPECTOR,
            icon = Icons.Outlined.Key,
            isOfflineCapable = true,
            keywords = listOf("token", "bearer", "claims", "exp", "iat", "json web token")
        ),
        NexbarToolDef(
            id = "viewer_lab",
            title = "JSON / HTML / XML Viewer",
            subtitle = "Format, validate, minify & sandboxed HTML preview",
            category = ToolCategory.DEVELOPER,
            route = NexbarRoutes.VIEWER_LAB,
            icon = Icons.Outlined.DataObject,
            isOfflineCapable = true,
            keywords = listOf("pretty", "minify", "xml", "json", "html", "webview")
        ),
        NexbarToolDef(
            id = "regex_lab",
            title = "Regex Lab",
            subtitle = "Live matching, capture groups, flags & replace mode",
            category = ToolCategory.DEVELOPER,
            route = NexbarRoutes.REGEX_LAB,
            icon = Icons.Outlined.ManageSearch,
            isOfflineCapable = true,
            keywords = listOf("regular expression", "pattern", "match", "groups", "replace")
        ),
        NexbarToolDef(
            id = "dns_lookup",
            title = "DNS Lookup",
            subtitle = "Query A, AAAA, CNAME, MX, NS & TXT via DoH",
            category = ToolCategory.NETWORK,
            route = NexbarRoutes.DNS_LOOKUP,
            icon = Icons.Outlined.Dns,
            isOfflineCapable = false,
            keywords = listOf("records", "doh", "cloudflare", "mx", "txt", "domain")
        ),
        NexbarToolDef(
            id = "tls_inspector",
            title = "TLS / SSL Inspector",
            subtitle = "Inspect verified cert chains, SANs, expiry & ciphers",
            category = ToolCategory.NETWORK,
            route = NexbarRoutes.TLS_INSPECTOR,
            icon = Icons.Outlined.EnhancedEncryption,
            isOfflineCapable = false,
            keywords = listOf("ssl", "certificate", "x509", "https", "san", "validity")
        ),
        NexbarToolDef(
            id = "security_headers",
            title = "Security Header Analyzer",
            subtitle = "Passive HTTP security header audit & guidance",
            category = ToolCategory.WEB,
            route = NexbarRoutes.SECURITY_HEADERS,
            icon = Icons.Outlined.Security,
            isOfflineCapable = false,
            keywords = listOf("csp", "hsts", "x-frame-options", "cors", "coop", "headers")
        ),
        NexbarToolDef(
            id = "redirect_inspector",
            title = "Redirect Inspector",
            subtitle = "Trace HTTP redirect hops, loops & downgrades",
            category = ToolCategory.HTTP,
            route = NexbarRoutes.REDIRECT_INSPECTOR,
            icon = Icons.Outlined.Shortcut,
            isOfflineCapable = false,
            keywords = listOf("301", "302", "location", "chain", "loop")
        ),
        NexbarToolDef(
            id = "cookie_inspector",
            title = "Cookie Inspector",
            subtitle = "Analyze Set-Cookie attributes & security flags",
            category = ToolCategory.WEB,
            route = NexbarRoutes.COOKIE_INSPECTOR,
            icon = Icons.Outlined.Cookie,
            isOfflineCapable = true,
            keywords = listOf("httponly", "secure", "samesite", "session", "set-cookie")
        ),
        NexbarToolDef(
            id = "ip_domain_info",
            title = "IP & Domain Info",
            subtitle = "IPv4/IPv6 classification, DNS & ASN/region lookup",
            category = ToolCategory.NETWORK,
            route = NexbarRoutes.IP_DOMAIN_INFO,
            icon = Icons.Outlined.Public,
            isOfflineCapable = false,
            keywords = listOf("ipv4", "ipv6", "asn", "rfc1918", "private", "public")
        ),
        NexbarToolDef(
            id = "curl_importer",
            title = "cURL Importer",
            subtitle = "Parse cURL commands safely into HTTP Lab",
            category = ToolCategory.HTTP,
            route = NexbarRoutes.CURL_IMPORTER,
            icon = Icons.Outlined.Terminal,
            isOfflineCapable = true,
            keywords = listOf("import", "command", "cli", "request")
        ),
        NexbarToolDef(
            id = "snippets",
            title = "Payload & Snippet Library",
            subtitle = "Manage request templates, notes & safe lab probes",
            category = ToolCategory.UTILITIES,
            route = NexbarRoutes.SNIPPETS,
            icon = Icons.Outlined.Tune,
            isOfflineCapable = true,
            keywords = listOf("templates", "payloads", "notes", "favorites")
        ),
        NexbarToolDef(
            id = "workspaces",
            title = "Workspaces",
            subtitle = "Organize authorized domains, notes & saved requests",
            category = ToolCategory.UTILITIES,
            route = NexbarRoutes.WORKSPACES,
            icon = Icons.Outlined.FolderCopy,
            isOfflineCapable = true,
            keywords = listOf("projects", "scope", "findings", "domains")
        )
    )

    fun findById(id: String): NexbarToolDef? = allTools.firstOrNull { it.id == id }
}
