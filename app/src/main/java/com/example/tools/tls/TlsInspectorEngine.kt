package com.example.tools.tls

import com.example.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class TlsCertificateInfo(
    val position: Int,
    val subject: String,
    val issuer: String,
    val validFrom: String,
    val validUntil: String,
    val remainingDays: Long,
    val serialNumberHex: String,
    val signatureAlgorithm: String,
    val sha256Fingerprint: String,
    val subjectAlternativeNames: List<String>
)

data class TlsInspectionResult(
    val hostname: String,
    val port: Int,
    val connected: Boolean,
    val connectionResult: String,
    val tlsProtocol: String?,
    val cipherSuite: String?,
    val durationMs: Long,
    val certificates: List<TlsCertificateInfo>,
    val errorDetails: String? = null
)

object TlsInspectorEngine {

    suspend fun inspect(hostInput: String, port: Int = 443, timeoutMs: Int = 10000): TlsInspectionResult =
        withContext(Dispatchers.IO) {
            val host = hostInput.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
                .substringBefore(":")
                .trim()

            if (host.isEmpty()) {
                return@withContext TlsInspectionResult(
                    hostname = hostInput,
                    port = port,
                    connected = false,
                    connectionResult = "Invalid Hostname",
                    tlsProtocol = null,
                    cipherSuite = null,
                    durationMs = 0L,
                    certificates = emptyList(),
                    errorDetails = "Enter a valid hostname (e.g., example.com)."
                )
            }

            if (port !in 1..65535) {
                return@withContext TlsInspectionResult(
                    hostname = host,
                    port = port,
                    connected = false,
                    connectionResult = "Invalid Port",
                    tlsProtocol = null,
                    cipherSuite = null,
                    durationMs = 0L,
                    certificates = emptyList(),
                    errorDetails = "Port must be between 1 and 65535."
                )
            }

            val startNs = System.nanoTime()
            var socket: SSLSocket? = null
            try {
                // Uses Android's default system TrustManager; never disables certificate validation.
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                socket = factory.createSocket() as SSLSocket
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.startHandshake()

                val session = socket.session
                val hostnameVerified = HttpsURLConnection.getDefaultHostnameVerifier().verify(host, session)
                val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                val peerCerts = session.peerCertificates.mapIndexedNotNull { idx, cert ->
                    (cert as? X509Certificate)?.let { toCertInfo(idx, it) }
                }

                if (!hostnameVerified) {
                    return@withContext TlsInspectionResult(
                        hostname = host,
                        port = port,
                        connected = false,
                        connectionResult = "Hostname Verification Failed",
                        tlsProtocol = session.protocol,
                        cipherSuite = session.cipherSuite,
                        durationMs = durationMs,
                        certificates = peerCerts,
                        errorDetails = "Certificate chain was trusted, but the certificate subject/SAN did not match '$host'."
                    )
                }

                TlsInspectionResult(
                    hostname = host,
                    port = port,
                    connected = true,
                    connectionResult = "Verified TLS Connection",
                    tlsProtocol = session.protocol,
                    cipherSuite = session.cipherSuite,
                    durationMs = durationMs,
                    certificates = peerCerts
                )
            } catch (e: SSLPeerUnverifiedException) {
                val durationMs = (System.nanoTime() - startNs) / 1_000_000L
                TlsInspectionResult(
                    hostname = host,
                    port = port,
                    connected = false,
                    connectionResult = "Peer Unverified",
                    tlsProtocol = null,
                    cipherSuite = null,
                    durationMs = durationMs,
                    certificates = emptyList(),
                    errorDetails = "TLS peer could not be verified: ${e.message}"
                )
            } catch (e: Exception) {
                val durationMs = (System.nanoTime() - startNs) / 1_000_000L
                TlsInspectionResult(
                    hostname = host,
                    port = port,
                    connected = false,
                    connectionResult = "TLS Handshake Failed",
                    tlsProtocol = null,
                    cipherSuite = null,
                    durationMs = durationMs,
                    certificates = emptyList(),
                    errorDetails = "${e.javaClass.simpleName}: ${e.message ?: "Unable to establish verified TLS connection."}"
                )
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }

    private fun toCertInfo(position: Int, cert: X509Certificate): TlsCertificateInfo {
        val nowMs = System.currentTimeMillis()
        val remainingDays = TimeUnit.MILLISECONDS.toDays(cert.notAfter.time - nowMs)
        val sans = try {
            cert.subjectAlternativeNames?.mapNotNull { entry ->
                val type = entry.getOrNull(0) as? Int
                val value = entry.getOrNull(1)?.toString()
                if (value != null) {
                    val prefix = when (type) {
                        2 -> "DNS"
                        7 -> "IP"
                        else -> "SAN"
                    }
                    "$prefix: $value"
                } else null
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        val sha256 = try {
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            "Unavailable"
        }

        return TlsCertificateInfo(
            position = position,
            subject = cert.subjectX500Principal.name,
            issuer = cert.issuerX500Principal.name,
            validFrom = FormatUtils.formatTimestamp(cert.notBefore.time),
            validUntil = FormatUtils.formatTimestamp(cert.notAfter.time),
            remainingDays = remainingDays,
            serialNumberHex = cert.serialNumber.toString(16).uppercase(),
            signatureAlgorithm = cert.sigAlgName,
            sha256Fingerprint = sha256,
            subjectAlternativeNames = sans
        )
    }
}
