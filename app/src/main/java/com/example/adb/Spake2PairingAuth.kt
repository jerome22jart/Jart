package com.example.adb

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * BoringSSL-compatible SPAKE2 (Ed25519) + HKDF-SHA256 + AES-128-GCM framing matching
 * Android's `libadb_pairing_auth`.
 */
class Spake2PairingAuth(
    password: ByteArray,
    private val isClient: Boolean = true,
) {
    private val myName: ByteArray = if (isClient) CLIENT_NAME else SERVER_NAME
    private val theirName: ByteArray = if (isClient) SERVER_NAME else CLIENT_NAME
    private val myBlindingPoint: Ed25519Math.Point = if (isClient) POINT_M else POINT_N
    private val theirBlindingPoint: Ed25519Math.Point = if (isClient) POINT_N else POINT_M

    private val passwordHash: ByteArray = sha512(password)
    private val passwordScalar: BigInteger = Ed25519Math.reduceScalarLe(passwordHash)
    private val privateScalar: BigInteger = generateRandomScalar()
    private val myMessage: ByteArray

    private var encryptKey: ByteArray? = null
    private var decryptKey: ByteArray? = null
    private var encryptSeq: Long = 0L
    private var decryptSeq: Long = 0L

    init {
        val xG = Ed25519Math.scalarMultiply(Ed25519Math.BASE_POINT, privateScalar)
        val wM = Ed25519Math.scalarMultiply(myBlindingPoint, passwordScalar)
        val pub = Ed25519Math.add(xG, wM)
        myMessage = Ed25519Math.encodePoint(pub)
    }

    fun getMessage(): ByteArray = myMessage.copyOf()

    /**
     * Completes SPAKE2 key agreement with the peer's 32-byte Ed25519 message and derives
     * the 16-byte AES-128-GCM key using HKDF-SHA256.
     */
    fun processPeerMessage(theirMessage: ByteArray): ByteArray {
        require(theirMessage.size == 32) { "Unexpected SPAKE2 message size: ${theirMessage.size}" }
        val peerPoint = Ed25519Math.decodePoint(theirMessage)
        val wN = Ed25519Math.scalarMultiply(theirBlindingPoint, passwordScalar)
        val unblinded = Ed25519Math.subtract(peerPoint, wN)
        val sharedPoint = Ed25519Math.scalarMultiply(unblinded, privateScalar)
        require(sharedPoint != Ed25519Math.IDENTITY) { "Invalid pairing code or peer message." }
        val sharedBytes = Ed25519Math.encodePoint(sharedPoint)

        // BoringSSL SPAKE2 transcript: SHA512(lp(aliceName)||lp(bobName)||lp(aliceMsg)||lp(bobMsg)||lp(K)||lp(pwHash))
        val aliceName = if (isClient) myName else theirName
        val bobName = if (isClient) theirName else myName
        val aliceMsg = if (isClient) myMessage else theirMessage
        val bobMsg = if (isClient) theirMessage else myMessage

        val digest = MessageDigest.getInstance("SHA-512")
        updateLengthPrefixed(digest, aliceName)
        updateLengthPrefixed(digest, bobName)
        updateLengthPrefixed(digest, aliceMsg)
        updateLengthPrefixed(digest, bobMsg)
        updateLengthPrefixed(digest, sharedBytes)
        updateLengthPrefixed(digest, passwordHash)
        val keyMaterial = digest.digest()

        // Match Android pairing_auth: single 16-byte AES-128-GCM key derived with HKDF-SHA256.
        val aesKey = hkdfSha256(
            ikm = keyMaterial,
            salt = ByteArray(32),
            info = HKDF_INFO,
            length = 16,
        )
        encryptKey = aesKey
        decryptKey = aesKey
        encryptSeq = 0L
        decryptSeq = 0L
        return keyMaterial
    }

    fun encrypt(plaintext: ByteArray): ByteArray {
        val key = checkNotNull(encryptKey) { "SPAKE2 handshake not completed" }
        val iv = sequenceToNonce(encryptSeq++)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(plaintext)
    }

    fun decrypt(ciphertext: ByteArray): ByteArray {
        val key = checkNotNull(decryptKey) { "SPAKE2 handshake not completed" }
        val iv = sequenceToNonce(decryptSeq++)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun sequenceToNonce(seq: Long): ByteArray {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putLong(seq)
        return buf.array()
    }

    private fun updateLengthPrefixed(digest: MessageDigest, data: ByteArray) {
        val lenBuf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        lenBuf.putLong(data.size.toLong())
        digest.update(lenBuf.array())
        digest.update(data)
    }

    private fun generateRandomScalar(): BigInteger {
        val buf = ByteArray(64)
        SecureRandom().nextBytes(buf)
        var s = Ed25519Math.reduceScalarLe(buf)
        if (s == BigInteger.ZERO) s = BigInteger.ONE
        return s
    }

    private fun sha512(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-512").digest(input)

    companion object {
        // Null-terminated role identities matching AOSP `system/core/adb/pairing/pairing_auth.cpp`.
        val CLIENT_NAME: ByteArray = "adb pair client\u0000".toByteArray(Charsets.UTF_8)
        val SERVER_NAME: ByteArray = "adb pair server\u0000".toByteArray(Charsets.UTF_8)
        val HKDF_INFO: ByteArray = "adb pairing_auth aes-128-gcm key\u0000".toByteArray(Charsets.UTF_8)

        // BoringSSL Ed25519 SPAKE2 blinding points M and N.
        private val POINT_M: Ed25519Math.Point by lazy {
            Ed25519Math.decodePoint(hexToBytes("d048032c6ea0b6d697ddc2e86bda85a33adac920f1bf18e1b0c6d166a5cecdaf"))
        }
        private val POINT_N: Ed25519Math.Point by lazy {
            Ed25519Math.decodePoint(hexToBytes("d3bfb518f44f3430f29d0c92af503865a1ed3281dc69b35dd868ba85f886c4ab"))
        }

        fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
            val prk = hmacSha256(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
            val okm = ByteArrayOutputStream()
            var prev = ByteArray(0)
            var counter = 1
            while (okm.size() < length) {
                val input = ByteArrayOutputStream().apply {
                    write(prev)
                    write(info)
                    write(counter++)
                }.toByteArray()
                prev = hmacSha256(prk, input)
                okm.write(prev)
            }
            return okm.toByteArray().copyOf(length)
        }

        private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key, "HmacSHA256"))
            return mac.doFinal(data)
        }

        fun hexToBytes(hex: String): ByteArray {
            require(hex.length % 2 == 0)
            return ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }
    }
}
