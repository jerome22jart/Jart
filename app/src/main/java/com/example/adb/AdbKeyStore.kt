package com.example.adb

import android.content.Context
import android.util.Base64
import org.conscrypt.Conscrypt
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Security
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager
import java.net.Socket

/**
 * Generates, persists (locally in app-private storage), and wipes the RSA-2048 identity
 * used by the built-in local ADB client to pair with Android Wireless Debugging on this device.
 *
 * No keys are hardcoded, shipped, or transmitted to any remote server.
 */
class AdbKeyStore(context: Context) {

    private val prefs = context.applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getOrCreateKeyPair(): KeyPair {
        val privB64 = prefs.getString(KEY_PRIVATE, null)
        val pubB64 = prefs.getString(KEY_PUBLIC, null)
        if (!privB64.isNullOrBlank() && !pubB64.isNullOrBlank()) {
            try {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(privB64, Base64.NO_WRAP)))
                val pub = kf.generatePublic(X509EncodedKeySpec(Base64.decode(pubB64, Base64.NO_WRAP)))
                return KeyPair(pub, priv)
            } catch (_: Exception) {
                // Regenerate below if corrupted.
            }
        }
        val gen = KeyPairGenerator.getInstance("RSA")
        gen.initialize(2048, SecureRandom())
        val pair = gen.generateKeyPair()
        prefs.edit()
            .putString(KEY_PRIVATE, Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP))
            .putString(KEY_PUBLIC, Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP))
            .commit()
        return pair
    }

    @Synchronized
    fun getOrCreateCertificate(keyPair: KeyPair = getOrCreateKeyPair()): X509Certificate {
        val cached = prefs.getString(KEY_CERT, null)
        if (!cached.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(cached, Base64.NO_WRAP)
                return CertificateFactory.getInstance("X.509")
                    .generateCertificate(bytes.inputStream()) as X509Certificate
            } catch (_: Exception) {
                // Regenerate below.
            }
        }
        val der = SelfSignedX509Builder.buildRsaCertificate(keyPair, commonName = "SteadyGuard-Local")
        prefs.edit().putString(KEY_CERT, Base64.encodeToString(der, Base64.NO_WRAP)).commit()
        return CertificateFactory.getInstance("X.509")
            .generateCertificate(der.inputStream()) as X509Certificate
    }

    /**
     * Builds a TLS 1.3 SSLContext backed by Conscrypt so RFC 5705 exportKeyingMaterial works
     * cleanly across Android 11–16+ without relying on hidden platform APIs.
     */
    fun createTlsContext(): SSLContext {
        ensureConscryptInstalled()
        val keyPair = getOrCreateKeyPair()
        val cert = getOrCreateCertificate(keyPair)

        val keyManager: KeyManager = object : X509ExtendedKeyManager() {
            private val alias = "steadyguard"
            override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?): Array<String> =
                arrayOf(alias)
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: Socket?): String =
                alias
            override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?): Array<String>? =
                null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out java.security.Principal>?, socket: Socket?): String? =
                null
            override fun getCertificateChain(alias: String?): Array<X509Certificate> =
                arrayOf(cert)
            override fun getPrivateKey(alias: String?): PrivateKey =
                keyPair.private
        }

        // Pairing authenticates the peer via SPAKE2 + the user's 6-digit code bound to
        // the TLS exporter secret; self-signed device certs are expected on loopback adbd.
        val trustManager: TrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val provider = Conscrypt.newProvider()
        return SSLContext.getInstance("TLSv1.3", provider).apply {
            init(arrayOf(keyManager), arrayOf(trustManager), SecureRandom())
        }
    }

    /**
     * Encodes the RSA-2048 public key in Android's exact 524-byte `RSAPublicKey` C struct
     * followed by " user@steadyguard\0" as required by `adbd` PeerInfo and AUTH packets.
     */
    fun getAndroidPublicKeyBytes(): ByteArray {
        val rsaPub = getOrCreateKeyPair().public as RSAPublicKey
        val rawStruct = encodeAndroidRsaPublicKey(rsaPub)
        val b64 = Base64.encodeToString(rawStruct, Base64.NO_WRAP)
        return "$b64 steadyguard@local\u0000".toByteArray(Charsets.UTF_8)
    }

    /**
     * Deletes the local ADB RSA keypair & certificate once Device Owner setup finishes.
     */
    @Synchronized
    fun wipe() {
        prefs.edit().clear().commit()
    }

    private fun ensureConscryptInstalled() {
        if (Security.getProvider("Conscrypt") == null) {
            try {
                Security.insertProviderAt(Conscrypt.newProvider(), 1)
            } catch (_: Exception) {
                // Provider can still be passed directly to SSLContext.getInstance above.
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "steadyguard_local_adb_keys"
        private const val KEY_PRIVATE = "rsa_priv"
        private const val KEY_PUBLIC = "rsa_pub"
        private const val KEY_CERT = "x509_cert"

        private const val RSANUMBYTES = 256
        private const val RSANUMWORDS = RSANUMBYTES / 4 // 64

        fun encodeAndroidRsaPublicKey(pub: RSAPublicKey): ByteArray {
            val n = pub.modulus
            val r32 = BigInteger.ONE.shiftLeft(32)
            val r = BigInteger.ONE.shiftLeft(RSANUMBYTES * 8)
            val rr = r.multiply(r).mod(n)
            val n0inv = r32.subtract(n.modInverse(r32)).mod(r32)

            val buf = ByteBuffer.allocate(4 + 4 + RSANUMBYTES + RSANUMBYTES + 4)
                .order(ByteOrder.LITTLE_ENDIAN)
            buf.putInt(RSANUMWORDS)
            buf.putInt(n0inv.toInt())
            buf.put(bigIntToLeFixed(n, RSANUMBYTES))
            buf.put(bigIntToLeFixed(rr, RSANUMBYTES))
            buf.putInt(pub.publicExponent.toInt())
            return buf.array()
        }

        private fun bigIntToLeFixed(value: BigInteger, size: Int): ByteArray {
            val be = value.toByteArray()
            val out = ByteArray(size)
            for (i in 0 until size) {
                val beIndex = be.size - 1 - i
                out[i] = if (beIndex >= 0) be[beIndex] else 0
            }
            return out
        }

        fun signAdbToken(token: ByteArray, privateKey: PrivateKey): ByteArray {
            // ADB AUTH signature uses PKCS#1 v1.5 padded SHA-1 DigestInfo without re-hashing
            // (the 20-byte token from adbd IS already a SHA-1 digest).
            val sig = Signature.getInstance("NONEwithRSA")
            sig.initSign(privateKey)
            val sha1DigestInfoPrefix = byteArrayOf(
                0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
                0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14,
            )
            sig.update(sha1DigestInfoPrefix)
            sig.update(token)
            return sig.sign()
        }
    }
}

/**
 * Minimal pure-Kotlin DER builder for a self-signed X.509 v3 certificate used strictly
 * for the local TLS 1.3 handshake with Android's on-device `adbd`.
 */
private object SelfSignedX509Builder {

    fun buildRsaCertificate(keyPair: KeyPair, commonName: String): ByteArray {
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60L * 60L * 1000L)
        val notAfter = Date(now + 10L * 365L * 24L * 60L * 60L * 1000L)
        val serial = BigInteger(63, SecureRandom()).abs().add(BigInteger.ONE)

        val sha256WithRsaAlg = sequence(
            oid("1.2.840.113549.1.1.11"), // sha256WithRSAEncryption
            byteArrayOf(0x05, 0x00),      // NULL
        )
        val name = sequence(
            set(
                sequence(
                    oid("2.5.4.3"), // CN
                    utf8String(commonName),
                ),
            ),
        )
        val validity = sequence(
            generalizedTime(notBefore),
            generalizedTime(notAfter),
        )
        val spki = keyPair.public.encoded // Already DER SubjectPublicKeyInfo

        val tbs = sequence(
            tag(0xA0, integer(BigInteger.valueOf(2))), // v3
            integer(serial),
            sha256WithRsaAlg,
            name,
            validity,
            name,
            spki,
        )

        val signature = Signature.getInstance("SHA256withRSA").apply {
            initSign(keyPair.private)
            update(tbs)
        }.sign()

        return sequence(
            tbs,
            sha256WithRsaAlg,
            bitString(signature),
        )
    }

    private fun tag(tagByte: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tagByte)
        writeLength(out, content.size)
        out.write(content)
        return out.toByteArray()
    }

    private fun sequence(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return tag(0x30, body.toByteArray())
    }

    private fun set(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return tag(0x31, body.toByteArray())
    }

    private fun integer(value: BigInteger): ByteArray = tag(0x02, value.toByteArray())

    private fun bitString(bytes: ByteArray): ByteArray {
        val body = ByteArray(bytes.size + 1)
        body[0] = 0
        System.arraycopy(bytes, 0, body, 1, bytes.size)
        return tag(0x03, body)
    }

    private fun utf8String(value: String): ByteArray =
        tag(0x0C, value.toByteArray(Charsets.UTF_8))

    private fun generalizedTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return tag(0x18, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun oid(dotted: String): ByteArray {
        val parts = dotted.split('.').map { it.toLong() }
        val out = ByteArrayOutputStream()
        out.write((parts[0] * 40 + parts[1]).toInt())
        for (i in 2 until parts.size) {
            var v = parts[i]
            val stack = ArrayDeque<Int>()
            stack.addLast((v and 0x7F).toInt())
            v = v ushr 7
            while (v > 0) {
                stack.addLast(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            while (stack.isNotEmpty()) out.write(stack.removeLast())
        }
        return tag(0x06, out.toByteArray())
    }

    private fun writeLength(out: ByteArrayOutputStream, len: Int) {
        if (len < 128) {
            out.write(len)
        } else {
            val bytes = ByteArrayOutputStream()
            var v = len
            while (v > 0) {
                bytes.write(v and 0xFF)
                v = v ushr 8
            }
            val arr = bytes.toByteArray().reversedArray()
            out.write(0x80 or arr.size)
            out.write(arr)
        }
    }
}
