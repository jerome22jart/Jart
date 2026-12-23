package com.example.adb

import org.conscrypt.Conscrypt
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.SSLSocket

/**
 * Pure-Kotlin Android 11+ Wireless Debugging pairing client (`adb pair`).
 *
 * Protocol flow:
 * 1. Open TLS 1.3 connection to the local `_adb-tls-pairing._tcp.` endpoint.
 * 2. Export 64 bytes of RFC 5705 keying material with label `"adb-label\0"`.
 * 3. Concatenate UTF-8 6-digit pairing code + keying material as SPAKE2 password.
 * 4. Exchange `SPAKE2_MSG` (type 0) packets.
 * 5. Exchange AES-128-GCM encrypted 8192-byte `PEER_INFO` (type 1) containing our RSA public key.
 */
class AdbPairingClient(private val keyStore: AdbKeyStore) {

    fun pair(host: String, port: Int, pairingCode: String): Result<Unit> = runCatching {
        val cleanCode = pairingCode.trim().filter { it.isDigit() }
        require(cleanCode.length == 6) { "Enter the exact 6-digit pairing code." }

        val sslContext = keyStore.createTlsContext()
        val rawSocket = sslContext.socketFactory.createSocket() as SSLSocket
        rawSocket.use { sslSocket ->
            sslSocket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            sslSocket.soTimeout = READ_TIMEOUT_MS
            sslSocket.enabledProtocols = arrayOf("TLSv1.3")
            sslSocket.startHandshake()

            val exportedKey = Conscrypt.exportKeyingMaterial(
                sslSocket,
                EXPORT_KEY_LABEL,
                null,
                EXPORT_KEY_LENGTH,
            ) ?: error("TLS keying material export returned null.")

            val passwordBytes = ByteArray(cleanCode.length + exportedKey.size)
            System.arraycopy(cleanCode.toByteArray(Charsets.UTF_8), 0, passwordBytes, 0, cleanCode.length)
            System.arraycopy(exportedKey, 0, passwordBytes, cleanCode.length, exportedKey.size)

            val auth = Spake2PairingAuth(passwordBytes, isClient = true)
            val input = DataInputStream(sslSocket.inputStream)
            val output = DataOutputStream(sslSocket.outputStream)

            // 1. Send our SPAKE2 public message.
            val mySpakeMsg = auth.getMessage()
            writePacket(output, PACKET_TYPE_SPAKE2_MSG, mySpakeMsg)

            // 2. Receive peer's SPAKE2 public message.
            val (peerType, peerSpakeMsg) = readPacket(input)
            require(peerType == PACKET_TYPE_SPAKE2_MSG) {
                "Expected SPAKE2 message from Android pairing dialog, got type $peerType."
            }
            auth.processPeerMessage(peerSpakeMsg)

            // 3. Send encrypted PeerInfo with Android-formatted RSA public key.
            val peerInfo = ByteArray(PEER_INFO_SIZE)
            peerInfo[0] = PEER_INFO_TYPE_ADB_RSA_PUB_KEY
            val pubKeyBytes = keyStore.getAndroidPublicKeyBytes()
            require(pubKeyBytes.size < PEER_INFO_SIZE) { "Public key too large." }
            System.arraycopy(pubKeyBytes, 0, peerInfo, 1, pubKeyBytes.size)
            val encryptedPeerInfo = auth.encrypt(peerInfo)
            writePacket(output, PACKET_TYPE_PEER_INFO, encryptedPeerInfo)

            // 4. Receive and verify peer's encrypted PeerInfo.
            val (infoType, encryptedServerInfo) = readPacket(input)
            require(infoType == PACKET_TYPE_PEER_INFO) {
                "Expected encrypted PeerInfo confirmation, got type $infoType."
            }
            val decrypted = try {
                auth.decrypt(encryptedServerInfo)
            } catch (_: Exception) {
                throw IllegalArgumentException("Wrong pairing code. Check the 6 digits and try again.")
            }
            require(decrypted.size == PEER_INFO_SIZE) {
                "Pairing confirmation failed (unexpected size ${decrypted.size})."
            }
        }
    }

    private fun writePacket(out: DataOutputStream, type: Byte, payload: ByteArray) {
        val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
        header.put(PROTOCOL_VERSION)
        header.put(type)
        header.putInt(payload.size)
        out.write(header.array())
        out.write(payload)
        out.flush()
    }

    private fun readPacket(input: DataInputStream): Pair<Byte, ByteArray> {
        val headerBytes = ByteArray(HEADER_SIZE)
        input.readFully(headerBytes)
        val header = ByteBuffer.wrap(headerBytes).order(ByteOrder.BIG_ENDIAN)
        val version = header.get()
        require(version == PROTOCOL_VERSION) { "Unsupported ADB pairing version: $version" }
        val type = header.get()
        val length = header.int
        require(length in 1..MAX_PAYLOAD_SIZE) { "Invalid pairing payload size: $length" }
        val payload = ByteArray(length)
        input.readFully(payload)
        return type to payload
    }

    companion object {
        private const val PROTOCOL_VERSION: Byte = 1
        private const val HEADER_SIZE = 6
        private const val PACKET_TYPE_SPAKE2_MSG: Byte = 0
        private const val PACKET_TYPE_PEER_INFO: Byte = 1
        private const val PEER_INFO_SIZE = 8192
        private const val PEER_INFO_TYPE_ADB_RSA_PUB_KEY: Byte = 0
        private const val MAX_PAYLOAD_SIZE = 16 * 1024
        private const val EXPORT_KEY_LABEL = "adb-label\u0000"
        private const val EXPORT_KEY_LENGTH = 64
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
    }
}
