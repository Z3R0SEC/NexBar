package com.example.tools.dns

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class DnsRecordType(val code: Int, val label: String) {
    A(1, "A"),
    AAAA(28, "AAAA"),
    CNAME(5, "CNAME"),
    MX(15, "MX"),
    NS(2, "NS"),
    TXT(16, "TXT")
}

enum class DohProvider(val displayName: String, val endpointUrl: String) {
    CLOUDFLARE("Cloudflare DoH (1.1.1.1)", "https://cloudflare-dns.com/dns-query"),
    GOOGLE("Google Public DNS (dns.google)", "https://dns.google/resolve")
}

data class DnsAnswerRecord(
    val name: String,
    val typeLabel: String,
    val ttlSeconds: Int,
    val data: String
)

data class DnsLookupResult(
    val domain: String,
    val recordType: DnsRecordType,
    val providerName: String,
    val statusCode: Int,
    val statusLabel: String,
    val durationMs: Long,
    val records: List<DnsAnswerRecord>,
    val errorMessage: String? = null
)

object DnsLookupEngine {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun lookup(
        domainInput: String,
        recordType: DnsRecordType,
        provider: DohProvider = DohProvider.CLOUDFLARE
    ): DnsLookupResult = withContext(Dispatchers.IO) {
        val domain = sanitizeDomain(domainInput)
        if (domain.isEmpty()) {
            return@withContext DnsLookupResult(
                domain = domainInput,
                recordType = recordType,
                providerName = provider.displayName,
                statusCode = -1,
                statusLabel = "Invalid Input",
                durationMs = 0L,
                records = emptyList(),
                errorMessage = "Enter a valid domain name (e.g., example.com)."
            )
        }

        val url = provider.endpointUrl.toHttpUrl().newBuilder()
            .addQueryParameter("name", domain)
            .addQueryParameter("type", recordType.label)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/dns-json")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            client.newCall(request).execute().use { response ->
                val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext DnsLookupResult(
                        domain = domain,
                        recordType = recordType,
                        providerName = provider.displayName,
                        statusCode = response.code,
                        statusLabel = "HTTP ${response.code}",
                        durationMs = durationMs,
                        records = emptyList(),
                        errorMessage = "DoH provider returned HTTP ${response.code} ${response.message}"
                    )
                }

                val json = JSONObject(bodyStr)
                val rcode = json.optInt("Status", 0)
                val answers = json.optJSONArray("Answer")
                val records = mutableListOf<DnsAnswerRecord>()
                if (answers != null) {
                    for (i in 0 until answers.length()) {
                        val obj = answers.optJSONObject(i) ?: continue
                        val typeInt = obj.optInt("type", recordType.code)
                        val typeName = DnsRecordType.entries.firstOrNull { it.code == typeInt }?.label
                            ?: "TYPE$typeInt"
                        records.add(
                            DnsAnswerRecord(
                                name = obj.optString("name", domain),
                                typeLabel = typeName,
                                ttlSeconds = obj.optInt("TTL", 0),
                                data = obj.optString("data", "")
                            )
                        )
                    }
                }

                val statusLabel = dnsRcodeLabel(rcode)
                val err = if (rcode != 0 && records.isEmpty()) {
                    "DNS query returned $statusLabel (RCODE $rcode)."
                } else null

                DnsLookupResult(
                    domain = domain,
                    recordType = recordType,
                    providerName = provider.displayName,
                    statusCode = rcode,
                    statusLabel = statusLabel,
                    durationMs = durationMs,
                    records = records,
                    errorMessage = err
                )
            }
        } catch (e: Exception) {
            val durationMs = (System.nanoTime() - startNs) / 1_000_000L
            DnsLookupResult(
                domain = domain,
                recordType = recordType,
                providerName = provider.displayName,
                statusCode = -1,
                statusLabel = "Lookup Failed",
                durationMs = durationMs,
                records = emptyList(),
                errorMessage = e.message ?: "Network error contacting ${provider.displayName}."
            )
        }
    }

    fun sanitizeDomain(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
            .trim('.')
            .lowercase()
        if (trimmed.isEmpty() || trimmed.contains(" ") || !trimmed.contains(".")) return ""
        return trimmed
    }

    private fun dnsRcodeLabel(rcode: Int): String = when (rcode) {
        0 -> "NOERROR (0)"
        1 -> "FORMERR (1)"
        2 -> "SERVFAIL (2)"
        3 -> "NXDOMAIN (3)"
        4 -> "NOTIMP (4)"
        5 -> "REFUSED (5)"
        else -> "RCODE $rcode"
    }
}
