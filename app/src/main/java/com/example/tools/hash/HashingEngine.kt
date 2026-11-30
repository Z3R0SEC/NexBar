package com.example.tools.hash

import java.io.InputStream
import java.security.MessageDigest
import java.util.Base64

enum class HashAlgorithm(val jcaName: String, val displayName: String, val bitLength: Int) {
    MD5("MD5", "MD5", 128),
    SHA1("SHA-1", "SHA-1", 160),
    SHA256("SHA-256", "SHA-256", 256),
    SHA384("SHA-384", "SHA-384", 384),
    SHA512("SHA-512", "SHA-512", 512)
}

data class HashDigestResult(
    val algorithm: HashAlgorithm,
    val hexLower: String,
    val base64: String
)

object HashingEngine {

    fun hashText(text: String, algorithms: List<HashAlgorithm> = HashAlgorithm.entries): List<HashDigestResult> {
        val bytes = text.toByteArray(Charsets.UTF_8)
        return hashBytes(bytes, algorithms)
    }

    fun hashBytes(bytes: ByteArray, algorithms: List<HashAlgorithm> = HashAlgorithm.entries): List<HashDigestResult> {
        return algorithms.map { algo ->
            val digest = MessageDigest.getInstance(algo.jcaName).digest(bytes)
            HashDigestResult(
                algorithm = algo,
                hexLower = digest.joinToString("") { "%02x".format(it) },
                base64 = Base64.getEncoder().encodeToString(digest)
            )
        }
    }

    fun hashStream(
        inputStream: InputStream,
        algorithms: List<HashAlgorithm> = HashAlgorithm.entries
    ): List<HashDigestResult> {
        val digests = algorithms.map { it to MessageDigest.getInstance(it.jcaName) }
        val buffer = ByteArray(8192)
        inputStream.use { stream ->
            var read = stream.read(buffer)
            while (read != -1) {
                digests.forEach { (_, md) -> md.update(buffer, 0, read) }
                read = stream.read(buffer)
            }
        }
        return digests.map { (algo, md) ->
            val raw = md.digest()
            HashDigestResult(
                algorithm = algo,
                hexLower = raw.joinToString("") { "%02x".format(it) },
                base64 = Base64.getEncoder().encodeToString(raw)
            )
        }
    }
}
