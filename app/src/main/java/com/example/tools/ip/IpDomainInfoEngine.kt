package com.example.tools.ip

import com.example.tools.dns.DnsLookupEngine
import com.example.tools.dns.DnsRecordType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class IpClassification(
    val ipAddress: String,
    val isValid: Boolean,
    val version: String,
    val scope: String,
    val isPublicRoutable: Boolean,
    val notes: String
)

data class ExternalIpMetadata(
    val providerName: String,
    val asn: String?,
    val organization: String?,
    val country: String?,
    val region: String?,
    val city: String?,
    val errorMessage: String? = null
)

data class DomainResolutionSummary(
    val hostname: String,
    val resolvedIps: List<IpClassification>,
    val aRecords: List<String>,
    val aaaaRecords: List<String>,
    val nsRecords: List<String>,
    val mxRecords: List<String>,
    val errorMessage: String? = null
)

object IpDomainInfoEngine {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun isIpLiteral(input: String): Boolean {
        val trimmed = input.trim()
        val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
        if (ipv4Regex.matches(trimmed)) {
            return trimmed.split(".").all { it.toIntOrNull() in 0..255 }
        }
        return trimmed.contains(":") && tryParseInetLiteral(trimmed) != null
    }

    fun classifyIp(input: String): IpClassification {
        val trimmed = input.trim()
        if (!isIpLiteral(trimmed)) {
            return IpClassification(
                ipAddress = trimmed,
                isValid = false,
                version = "Invalid",
                scope = "Unknown",
                isPublicRoutable = false,
                notes = "Input is not a valid IPv4 or IPv6 literal address."
            )
        }

        val addr = tryParseInetLiteral(trimmed)
            ?: return IpClassification(trimmed, false, "Invalid", "Unknown", false, "Could not parse IP bytes.")

        return classifyInetAddress(addr)
    }

    private fun classifyInetAddress(addr: InetAddress): IpClassification {
        val hostAddr = addr.hostAddress ?: ""
        val isV6 = addr is Inet6Address
        val version = if (isV6) "IPv6" else "IPv4"

        val bytes = addr.address
        val isCgnat = addr is Inet4Address &&
            (bytes[0].toInt() and 0xFF) == 100 &&
            (bytes[1].toInt() and 0xFF) in 64..127
        val isDocIpv4 = addr is Inet4Address && (
            ((bytes[0].toInt() and 0xFF) == 192 && (bytes[1].toInt() and 0xFF) == 0 && (bytes[2].toInt() and 0xFF) == 2) ||
                ((bytes[0].toInt() and 0xFF) == 198 && (bytes[1].toInt() and 0xFF) == 51 && (bytes[2].toInt() and 0xFF) == 100) ||
                ((bytes[0].toInt() and 0xFF) == 203 && (bytes[1].toInt() and 0xFF) == 0 && (bytes[2].toInt() and 0xFF) == 113)
            )
        val isBenchmark = addr is Inet4Address &&
            (bytes[0].toInt() and 0xFF) == 198 &&
            ((bytes[1].toInt() and 0xFF) in 18..19)

        val (scope, isPublic, notes) = when {
            addr.isLoopbackAddress -> Triple("Loopback (Reserved)", false, "Local host loopback interface (127.0.0.0/8 or ::1).")
            addr.isSiteLocalAddress -> Triple("Private Network (RFC 1918 / ULA)", false, "Private internal address not routable on the public internet.")
            addr.isLinkLocalAddress -> Triple("Link-Local (APIPA / fe80::)", false, "Auto-assigned link-local address scope.")
            addr.isMulticastAddress -> Triple("Multicast (Reserved)", false, "Multicast group destination address.")
            addr.isAnyLocalAddress -> Triple("Unspecified / Wildcard", false, "Wildcard address (0.0.0.0 or ::).")
            isCgnat -> Triple("Shared / CGNAT (RFC 6598)", false, "Carrier-Grade NAT address block 100.64.0.0/10.")
            isDocIpv4 -> Triple("Documentation (RFC 5737)", false, "Reserved documentation/example IPv4 range.")
            isBenchmark -> Triple("Benchmarking (RFC 2544)", false, "Reserved network benchmarking range 198.18.0.0/15.")
            else -> Triple("Public Internet", true, "Globally routable unicast address space.")
        }

        return IpClassification(
            ipAddress = hostAddr,
            isValid = true,
            version = version,
            scope = scope,
            isPublicRoutable = isPublic,
            notes = notes
        )
    }

    suspend fun resolveDomainSummary(domainInput: String): DomainResolutionSummary = withContext(Dispatchers.IO) {
        val host = DnsLookupEngine.sanitizeDomain(domainInput)
        if (host.isEmpty()) {
            return@withContext DomainResolutionSummary(
                hostname = domainInput,
                resolvedIps = emptyList(),
                aRecords = emptyList(),
                aaaaRecords = emptyList(),
                nsRecords = emptyList(),
                mxRecords = emptyList(),
                errorMessage = "Enter a valid domain name (e.g., example.com)."
            )
        }

        val resolved = try {
            InetAddress.getAllByName(host).map { classifyInetAddress(it) }
        } catch (_: Exception) {
            emptyList()
        }

        val aRes = DnsLookupEngine.lookup(host, DnsRecordType.A)
        val aaaaRes = DnsLookupEngine.lookup(host, DnsRecordType.AAAA)
        val nsRes = DnsLookupEngine.lookup(host, DnsRecordType.NS)
        val mxRes = DnsLookupEngine.lookup(host, DnsRecordType.MX)

        val err = if (resolved.isEmpty() && aRes.records.isEmpty() && aaaaRes.records.isEmpty()) {
            aRes.errorMessage ?: "Could not resolve '$host'."
        } else null

        DomainResolutionSummary(
            hostname = host,
            resolvedIps = resolved,
            aRecords = aRes.records.map { it.data },
            aaaaRecords = aaaaRes.records.map { it.data },
            nsRecords = nsRes.records.map { it.data },
            mxRecords = mxRes.records.map { it.data },
            errorMessage = err
        )
    }

    suspend fun fetchExternalIpMetadata(ipAddress: String): ExternalIpMetadata = withContext(Dispatchers.IO) {
        val providerName = "ipwho.is (HTTPS Public RDAP/Geo Provider)"
        val classification = classifyIp(ipAddress)
        if (!classification.isValid || !classification.isPublicRoutable) {
            return@withContext ExternalIpMetadata(
                providerName = providerName,
                asn = null,
                organization = null,
                country = null,
                region = null,
                city = null,
                errorMessage = "External ASN/region lookup is only performed for valid public IP addresses."
            )
        }

        val request = Request.Builder()
            .url("https://ipwho.is/${classification.ipAddress}")
            .header("Accept", "application/json")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ExternalIpMetadata(
                        providerName = providerName,
                        asn = null, organization = null, country = null, region = null, city = null,
                        errorMessage = "Provider returned HTTP ${response.code}."
                    )
                }
                val json = JSONObject(body)
                if (!json.optBoolean("success", true)) {
                    return@withContext ExternalIpMetadata(
                        providerName = providerName,
                        asn = null, organization = null, country = null, region = null, city = null,
                        errorMessage = json.optString("message", "Provider could not resolve metadata.")
                    )
                }
                val conn = json.optJSONObject("connection")
                ExternalIpMetadata(
                    providerName = providerName,
                    asn = conn?.optInt("asn", 0)?.takeIf { it > 0 }?.let { "AS$it" },
                    organization = conn?.optString("org")?.ifBlank { conn.optString("isp") }?.ifBlank { null },
                    country = json.optString("country").ifBlank { null },
                    region = json.optString("region").ifBlank { null },
                    city = json.optString("city").ifBlank { null }
                )
            }
        } catch (e: Exception) {
            ExternalIpMetadata(
                providerName = providerName,
                asn = null, organization = null, country = null, region = null, city = null,
                errorMessage = "Provider unavailable: ${e.message ?: "network error"}"
            )
        }
    }

    private fun tryParseInetLiteral(ip: String): InetAddress? {
        return try {
            // Only parse numeric IP literals without triggering DNS resolution
            if (ip.any { it.isLetter() && it.lowercaseChar() !in 'a'..'f' }) return null
            InetAddress.getByName(ip)
        } catch (_: Exception) {
            null
        }
    }
}
