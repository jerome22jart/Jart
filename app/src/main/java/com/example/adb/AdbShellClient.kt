package com.example.adb

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.SSLSocket

/**
 * Pure-Kotlin ADB transport client (`_adb-tls-connect._tcp.`) supporting `CNXN`, `STLS`,
 * legacy `AUTH`, and `shell:` streams to run local Device Owner provisioning commands
 * directly on the device without a computer, cable, or second app.
 */
class AdbShellClient(private val keyStore: AdbKeyStore) : Closeable {

    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private var nextLocalId: Int = 1

    fun connect(host: String, port: Int, timeoutMs: Int = 8_000) {
        val raw = Socket()
        raw.connect(InetSocketAddress(host, port), timeoutMs)
        raw.soTimeout = timeoutMs
        socket = raw
        input = DataInputStream(raw.getInputStream())
        output = DataOutputStream(raw.getOutputStream())

        // Send CNXN banner declaring ADB TLS support.
        sendPacket(
            command = CMD_CNXN,
            arg0 = ADB_VERSION,
            arg1 = ADB_MAX_DATA,
            data = "host::features=shell_v2,cmd\u0000".toByteArray(Charsets.UTF_8),
        )

        var sentSignature = false
        while (true) {
            val packet = readPacket()
            when (packet.command) {
                CMD_CNXN -> return
                CMD_STLS -> {
                    // Upgrade plain TCP socket to TLS 1.3 using our paired RSA certificate.
                    sendPacket(CMD_STLS, STLS_VERSION, 0, ByteArray(0))
                    val sslContext = keyStore.createTlsContext()
                    val sslSocket = sslContext.socketFactory.createSocket(
                        raw,
                        host,
                        port,
                        true,
                    ) as SSLSocket
                    sslSocket.soTimeout = timeoutMs
                    sslSocket.startHandshake()
                    socket = sslSocket
                    input = DataInputStream(sslSocket.inputStream)
                    output = DataOutputStream(sslSocket.outputStream)
                }
                CMD_AUTH -> {
                    if (packet.arg0 == AUTH_TYPE_TOKEN) {
                        if (!sentSignature) {
                            sentSignature = true
                            val sig = AdbKeyStore.signAdbToken(packet.data, keyStore.getOrCreateKeyPair().private)
                            sendPacket(CMD_AUTH, AUTH_TYPE_SIGNATURE, 0, sig)
                        } else {
                            sendPacket(CMD_AUTH, AUTH_TYPE_RSAPUBLICKEY, 0, keyStore.getAndroidPublicKeyBytes())
                        }
                    } else {
                        error("Unexpected ADB AUTH type: ${packet.arg0}")
                    }
                }
                else -> error("Unexpected ADB handshake command: 0x${packet.command.toString(16)}")
            }
        }
    }

    /**
     * Executes a shell command on local `adbd` and returns the complete stdout/stderr text.
     */
    fun shell(command: String): String {
        val localId = nextLocalId++
        sendPacket(
            command = CMD_OPEN,
            arg0 = localId,
            arg1 = 0,
            data = "shell:$command\u0000".toByteArray(Charsets.UTF_8),
        )

        var remoteId = 0
        val out = StringBuilder()

        while (true) {
            val packet = readPacket()
            when (packet.command) {
                CMD_OKAY -> {
                    if (remoteId == 0 && packet.arg1 == localId) {
                        remoteId = packet.arg0
                    }
                }
                CMD_WRTE -> {
                    if (packet.arg1 == localId) {
                        remoteId = packet.arg0
                        out.append(String(packet.data, Charsets.UTF_8))
                        sendPacket(CMD_OKAY, localId, remoteId, ByteArray(0))
                    }
                }
                CMD_CLSE -> {
                    if (packet.arg1 == localId) {
                        sendPacket(CMD_CLSE, localId, packet.arg0, ByteArray(0))
                        break
                    }
                }
            }
        }
        return out.toString().trim()
    }

    /**
     * Checks for extra users / work profiles and accounts before setting Device Owner,
     * so we can tell a non-technical user exactly what still needs removing.
     */
    fun inspectBlockingAccountsAndUsers(): BlockingPrecheck {
        val usersOut = shell("pm list users")
        val userIds = Regex("""UserInfo\{(\d+):([^:}]+)""")
            .findAll(usersOut)
            .map { it.groupValues[1].toInt() to it.groupValues[2] }
            .filter { (id, _) -> id != 0 }
            .map { (id, name) -> "User $id ($name)" }
            .toList()

        val accountsOut = shell("dumpsys account")
        val accounts = Regex("""Account \{name=([^,]+),\s*type=([^}]+)\}""")
            .findAll(accountsOut)
            .map { "${it.groupValues[1]} (${it.groupValues[2]})" }
            .distinct()
            .toList()

        return BlockingPrecheck(
            extraUsers = userIds,
            accounts = accounts,
        )
    }

    /**
     * Runs `dpm set-device-owner <adminComponent>` and classifies Android's exact response.
     */
    fun setDeviceOwner(adminComponent: String): DeviceOwnerShellResult {
        val output = shell("dpm set-device-owner $adminComponent")
        val lower = output.lowercase()
        return when {
            lower.contains("success: device owner set") ->
                DeviceOwnerShellResult.Success(output)
            lower.contains("already set") || lower.contains("already has a device owner") ->
                DeviceOwnerShellResult.Success(output)
            lower.contains("account") ->
                DeviceOwnerShellResult.BlockedByAccounts(output)
            lower.contains("several users") || lower.contains("multiple users") || lower.contains("user") && lower.contains("exist") ->
                DeviceOwnerShellResult.BlockedByUsers(output)
            else ->
                DeviceOwnerShellResult.Failed(output.ifBlank { "No response from Android dpm command." })
        }
    }

    /**
     * Configures Private DNS via shell settings as an extra safeguard verification step
     * (primary enforcement uses DevicePolicyManager once Device Owner is set).
     */
    fun setPrivateDnsViaShell(hostname: String) {
        shell("settings put global private_dns_specifier $hostname")
        shell("settings put global private_dns_mode hostname")
    }

    private fun sendPacket(command: Int, arg0: Int, arg1: Int, data: ByteArray) {
        val out = checkNotNull(output) { "ADB socket not connected" }
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(command)
        header.putInt(arg0)
        header.putInt(arg1)
        header.putInt(data.size)
        header.putInt(checksum(data))
        header.putInt(command xor -1)
        out.write(header.array())
        if (data.isNotEmpty()) out.write(data)
        out.flush()
    }

    private fun readPacket(): AdbPacket {
        val inp = checkNotNull(input) { "ADB socket not connected" }
        val headerBytes = ByteArray(24)
        inp.readFully(headerBytes)
        val header = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = header.int
        val arg0 = header.int
        val arg1 = header.int
        val dataLen = header.int
        header.int // checksum
        val magic = header.int
        require(magic == (cmd xor -1)) { "Invalid ADB packet magic." }
        require(dataLen in 0..MAX_PACKET_LEN) { "Invalid ADB packet length: $dataLen" }
        val data = ByteArray(dataLen)
        if (dataLen > 0) inp.readFully(data)
        return AdbPacket(cmd, arg0, arg1, data)
    }

    private fun checksum(data: ByteArray): Int {
        var sum = 0
        for (b in data) sum += (b.toInt() and 0xFF)
        return sum
    }

    override fun close() {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        input = null
        output = null
    }

    data class AdbPacket(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    data class BlockingPrecheck(
        val extraUsers: List<String>,
        val accounts: List<String>,
    ) {
        val hasBlockers: Boolean get() = extraUsers.isNotEmpty() || accounts.isNotEmpty()
    }

    sealed interface DeviceOwnerShellResult {
        data class Success(val raw: String) : DeviceOwnerShellResult
        data class BlockedByAccounts(val raw: String) : DeviceOwnerShellResult
        data class BlockedByUsers(val raw: String) : DeviceOwnerShellResult
        data class Failed(val raw: String) : DeviceOwnerShellResult
    }

    companion object {
        private const val ADB_VERSION = 0x01000001
        private const val ADB_MAX_DATA = 256 * 1024
        private const val STLS_VERSION = 0x01000000
        private const val MAX_PACKET_LEN = 1024 * 1024

        private const val CMD_CNXN = 0x4E584E43 // "CNXN"
        private const val CMD_AUTH = 0x48545541 // "AUTH"
        private const val CMD_STLS = 0x534C5453 // "STLS"
        private const val CMD_OPEN = 0x4E45504F // "OPEN"
        private const val CMD_OKAY = 0x59414B4F // "OKAY"
        private const val CMD_CLSE = 0x45534C43 // "CLSE"
        private const val CMD_WRTE = 0x45545257 // "WRTE"

        private const val AUTH_TYPE_TOKEN = 1
        private const val AUTH_TYPE_SIGNATURE = 2
        private const val AUTH_TYPE_RSAPUBLICKEY = 3
    }
}
