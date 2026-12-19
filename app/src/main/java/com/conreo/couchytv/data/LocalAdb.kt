package com.conreo.couchytv.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext

internal data class AdbShellResult(val exitCode: Int, val output: String)

/**
 * One authenticated connection to this TV's existing adbd, created only by an explicit shell call.
 * There is no discovery, remote-host option, pairing bypass or bundled ADB executable.
 */
internal class LocalAdb private constructor(
    private val keyProvider: () -> AdbAuthKey,
    private val socketFactory: () -> Socket,
    private val port: Int,
    private val authTimeoutMs: Long,
    private val operationTimeoutMs: Long,
) {
    constructor(context: Context) : this(
        { AndroidAdbAuthKey(context.applicationContext.packageName + ".local-adb.v1") },
        ::Socket, NETWORK_PORT, 45_000, 15_000,
    )

    /** Test-only injection keeps the destination loopback-only, including in fake-server tests. */
    internal constructor(
        key: AdbAuthKey,
        port: Int,
        socketFactory: () -> Socket = ::Socket,
        authTimeoutMs: Long = 45_000,
        operationTimeoutMs: Long = 15_000,
    ) : this({ key }, socketFactory, port, authTimeoutMs, operationTimeoutMs)

    private val key by lazy(keyProvider)

    suspend fun shell(command: String): AdbShellResult = shellSequence(listOf(command)).single()

    /** A single authenticated transport, with one completed shell stream per step. */
    suspend fun shellSequence(commands: List<String>): List<AdbShellResult> {
        require(commands.size in 1..MAX_SEQUENCE_COMMANDS)
        commands.forEach { command ->
            require(command.isNotBlank() && '\u0000' !in command) { "Invalid ADB command" }
            require(command.toByteArray(Charsets.UTF_8).size <= MAX_COMMAND_BYTES) { "ADB command is too long" }
        }
        BetaDiagnostics.event("Local ADB sequence requested steps=${commands.size}")
        val operationBudget = (operationTimeoutMs * commands.size).coerceAtMost(MAX_SEQUENCE_OPERATION_MS)
        return authenticated(operationBudget) { session, remoteMax ->
            buildList {
                for ((index, command) in commands.withIndex()) {
                    val result = session.shell(command, remoteMax, index + 1, operationTimeoutMs)
                    add(result)
                    BetaDiagnostics.event("Local ADB step=${index + 1} exit=${result.exitCode}")
                    if (result.exitCode != 0) break
                }
            }
        }
    }

    /** Stream this TV's raw remote events over its existing authorized local connection. */
    suspend fun monitorRemoteInput(onLine: (String) -> Unit) = authenticated(null) { session, remoteMax ->
        session.monitorRemoteInput(remoteMax, onLine)
    }

    /** Request a normal Android reboot on the same TV over the authenticated local transport. */
    suspend fun reboot(): Boolean = authenticated(operationTimeoutMs) { session, _ ->
        session.reboot(operationTimeoutMs).also {
            BetaDiagnostics.event("Local ADB reboot accepted=$it")
        }
    }

    private suspend fun <T> authenticated(
        operationBudget: Long?,
        operation: (AdbSession, Int) -> T,
    ): T = withTimeout(
        operationBudget?.let { CONNECT_TIMEOUT_MS + authTimeoutMs + it + TIMEOUT_HEADROOM_MS } ?: Long.MAX_VALUE,
    ) {
        withContext(Dispatchers.IO) {
            // Cancel blocked reads without leaving a detached worker.
            suspendCancellableCoroutine { continuation ->
                val socket = socketFactory()
                continuation.invokeOnCancellation { runCatching { socket.close() } }
                try {
                    continuation.context.ensureActive()
                    socket.soTimeout = READ_POLL_MS
                    socket.tcpNoDelay = true
                    socket.connect(InetSocketAddress(LOOPBACK, port), CONNECT_TIMEOUT_MS)
                    BetaDiagnostics.event("Local ADB listener connected, starting authentication")
                    val session = AdbSession(socket.getInputStream(), socket.getOutputStream(), continuation.context)
                    val remoteMax = session.connect({ key }, authTimeoutMs)
                    BetaDiagnostics.event("Local ADB authenticated")
                    val result = operation(session, remoteMax)
                    if (continuation.isActive) continuation.resume(result)
                } catch (cancelled: CancellationException) {
                    continuation.cancel(cancelled)
                } catch (error: Exception) {
                    BetaDiagnostics.failure("Local ADB transport", error)
                    if (continuation.isActive) continuation.resumeWithException(error)
                } finally {
                    runCatching { socket.close() }
                }
            }
        }
    }

    companion object {
        private val LOOPBACK = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        private const val NETWORK_PORT = 5555

        /** Check the local listener without sending ADB traffic or requesting authorization. */
        suspend fun isNetworkDebuggingAvailable(): Boolean = withContext(Dispatchers.IO) {
            try {
                Socket().use { it.connect(InetSocketAddress(LOOPBACK, NETWORK_PORT), 500) }
                true
            } catch (_: IOException) {
                false
            }
        }

        private const val CONNECT_TIMEOUT_MS = 4_000
        private const val TIMEOUT_HEADROOM_MS = 1_000L
        const val MAX_COMMAND_BYTES = 8 * 1024
        const val MAX_SEQUENCE_COMMANDS = 32
        private const val MAX_SEQUENCE_OPERATION_MS = 120_000L
        private const val READ_POLL_MS = 1_000
    }
}

/** AOSP ADB protocol packets. The payload bound is checked before allocating a buffer. */
internal data class AdbPacket(
    val command: Int,
    val arg0: Int,
    val arg1: Int,
    val payload: ByteArray = byteArrayOf(),
    val wireChecksum: Int = AdbWire.checksum(payload),
)

internal object AdbWire {
    const val VERSION = 0x01000001
    const val VERSION_LEGACY = 0x01000000
    const val MAX_PACKET_BYTES = 1024 * 1024
    const val CNXN = 0x4e584e43
    const val AUTH = 0x48545541
    const val OPEN = 0x4e45504f
    const val OKAY = 0x59414b4f
    const val WRTE = 0x45545257
    const val CLSE = 0x45534c43

    fun checksum(bytes: ByteArray): Int = bytes.fold(0) { sum, byte -> sum + (byte.toInt() and 0xff) }

    fun write(output: OutputStream, packet: AdbPacket) {
        if (packet.payload.size > MAX_PACKET_BYTES) throw IOException("ADB packet is too large")
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(packet.command).putInt(packet.arg0).putInt(packet.arg1)
            .putInt(packet.payload.size).putInt(checksum(packet.payload)).putInt(packet.command.inv()).array()
        output.write(header)
        output.write(packet.payload)
        output.flush()
    }

    fun read(input: InputStream, requireChecksum: Boolean, check: () -> Unit = {}): AdbPacket {
        val header = ByteBuffer.wrap(readExactly(input, 24, check)).order(ByteOrder.LITTLE_ENDIAN)
        val command = header.int
        val arg0 = header.int
        val arg1 = header.int
        val length = header.int
        val checksum = header.int
        val magic = header.int
        if (magic != command.inv()) throw IOException("Invalid ADB packet magic")
        if (length < 0 || length > MAX_PACKET_BYTES) throw IOException("ADB packet exceeds the payload limit")
        val payload = readExactly(input, length, check)
        val packet = AdbPacket(command, arg0, arg1, payload, checksum)
        checkChecksum(packet, requireChecksum)
        return packet
    }

    fun checkChecksum(packet: AdbPacket, required: Boolean) {
        // Revision 0x01000001 permits zero checksums; a nonzero checksum is still checked.
        if ((required || packet.wireChecksum != 0) && packet.wireChecksum != checksum(packet.payload))
            throw IOException("Invalid ADB packet checksum")
    }

    private fun readExactly(input: InputStream, length: Int, check: () -> Unit): ByteArray {
        val bytes = ByteArray(length)
        var offset = 0
        while (offset < length) {
            check()
            try {
                val count = input.read(bytes, offset, length - offset)
                if (count < 0) throw EOFException("Local ADB connection closed")
                if (count > 0) offset += count
            } catch (_: SocketTimeoutException) {
                check()
            }
        }
        check()
        return bytes
    }
}

private class AdbSession(
    private val input: InputStream,
    private val output: OutputStream,
    private val context: CoroutineContext,
) {
    private var legacyChecksums = false

    fun connect(keyProvider: () -> AdbAuthKey, authTimeoutMs: Long): Int {
        send(AdbWire.CNXN, AdbWire.VERSION, AdbWire.MAX_PACKET_BYTES, "host::\u0000".toByteArray())
        val authDeadline = deadline(authTimeoutMs)
        var authResponses = 0
        var remoteMax = 0
        while (remoteMax == 0) {
            val packet = read(authDeadline)
            when (packet.command) {
                AdbWire.AUTH -> {
                    if (packet.arg0 != 1 || packet.arg1 != 0 || packet.payload.size != 20)
                        throw IOException("Invalid local ADB authentication challenge")
                    val key = keyProvider()
                    when (authResponses++) {
                        0 -> send(AdbWire.AUTH, 2, 0, key.signToken(packet.payload))
                        1 -> {
                            BetaDiagnostics.event("Local ADB requesting authorization")
                            send(AdbWire.AUTH, 3, 0, key.publicKeyPacket())
                        }
                        else -> throw IOException("Local ADB authorization was not accepted")
                    }
                }
                AdbWire.CNXN -> {
                    if (packet.arg0 < AdbWire.VERSION_LEGACY || packet.arg1 !in 1..AdbWire.MAX_PACKET_BYTES)
                        throw IOException("Unsupported local ADB protocol")
                    legacyChecksums = packet.arg0 < AdbWire.VERSION
                    AdbWire.checkChecksum(packet, legacyChecksums)
                    remoteMax = packet.arg1
                }
                else -> throw IOException("Local ADB connection was not authorized")
            }
        }

        return remoteMax
    }

    fun reboot(operationTimeoutMs: Long): Boolean {
        val localId = 1
        send(AdbWire.OPEN, localId, 0, "reboot:\u0000".toByteArray())
        val reply = read(deadline(operationTimeoutMs))
        // The device can disconnect as soon as adbd accepts the reboot request.
        return reply.command == AdbWire.OKAY && reply.arg0 != 0 && reply.arg1 == localId && reply.payload.isEmpty()
    }

    fun shell(command: String, remoteMax: Int, localId: Int, operationTimeoutMs: Long): AdbShellResult {
        val operationDeadline = deadline(operationTimeoutMs)
        val marker = "__COUCHY_EXIT_${UUID.randomUUID().toString().replace("-", "")}:"
        // Run in a subshell so an explicit exit or shell state change cannot skip the exit marker.
        val script = "(\n$command\n)\n__couchy_exit=\$?\nprintf '\\n${marker}%s\\n' \"\$__couchy_exit\""
        val response = ByteArrayOutputStream()
        streamShell(script, remoteMax, localId, operationDeadline) { payload ->
            if (response.size() + payload.size > MAX_RESPONSE_BYTES)
                throw IOException("Local ADB response exceeds the output limit")
            response.write(payload)
        }
        return parseResult(response.toString("UTF-8"), marker)
    }

    fun monitorRemoteInput(remoteMax: Int, onLine: (String) -> Unit) {
        val line = ByteArrayOutputStream()
        var oversized = false
        streamShell("exec getevent -l", remoteMax, 1, Long.MAX_VALUE) { payload ->
            for (byte in payload) {
                if (byte == '\n'.code.toByte()) {
                    if (!oversized) onLine(line.toString("UTF-8").trimEnd('\r'))
                    line.reset()
                    oversized = false
                } else if (line.size() < 512) {
                    line.write(byte.toInt())
                } else {
                    oversized = true
                }
            }
        }
        throw IOException("Local ADB remote input ended")
    }

    private fun streamShell(
        script: String,
        remoteMax: Int,
        localId: Int,
        operationDeadline: Long,
        onChunk: (ByteArray) -> Unit,
    ) {
        val service = ("shell:" + script + '\u0000').toByteArray(Charsets.UTF_8)
        if (service.size > remoteMax) throw IOException("Command exceeds this ADB daemon's service limit")
        send(AdbWire.OPEN, localId, 0, service)
        val opened = readForShell(minOf(operationDeadline, deadline(15_000)), localId)
        if (opened.command != AdbWire.OKAY || opened.arg0 == 0 || opened.arg1 != localId || opened.payload.isNotEmpty())
            throw IOException("Local ADB shell service was refused")
        val remoteId = opened.arg0
        while (true) {
            val packet = readForShell(operationDeadline, localId)
            if (packet.arg0 != remoteId || packet.arg1 != localId)
                throw IOException("Local ADB shell stream did not match")
            when (packet.command) {
                AdbWire.WRTE -> {
                    onChunk(packet.payload)
                    send(AdbWire.OKAY, localId, remoteId)
                }
                AdbWire.CLSE -> {
                    if (packet.payload.isNotEmpty()) throw IOException("Invalid local ADB close packet")
                    send(AdbWire.CLSE, localId, remoteId)
                    return
                }
                else -> throw IOException("Unexpected local ADB shell packet")
            }
        }
    }

    private fun readForShell(deadline: Long, localId: Int): AdbPacket {
        while (true) {
            val packet = read(deadline)
            // Android may send a second close after the previous stream has
            // already completed. It does not belong to the next shell.
            if (packet.command != AdbWire.CLSE || packet.arg1 !in 1 until localId || packet.payload.isNotEmpty()) {
                return packet
            }
        }
    }

    private fun parseResult(text: String, marker: String): AdbShellResult {
        val match = Regex("\\r?\\n${Regex.escape(marker)}([0-9]{1,3})\\r?\\n?\\z").find(text)
            ?: throw IOException("Local ADB shell did not report an exit status")
        val exitCode = match.groupValues[1].toInt()
        if (exitCode !in 0..255) throw IOException("Invalid local ADB exit status")
        return AdbShellResult(exitCode, text.substring(0, match.range.first))
    }

    private fun send(command: Int, arg0: Int, arg1: Int, payload: ByteArray = byteArrayOf()) {
        context.ensureActive()
        AdbWire.write(output, AdbPacket(command, arg0, arg1, payload))
    }

    private fun read(deadline: Long): AdbPacket = AdbWire.read(input, legacyChecksums) {
        context.ensureActive()
        if (Thread.currentThread().isInterrupted) throw InterruptedIOException("Local ADB operation interrupted")
        if (System.nanoTime() >= deadline) throw SocketTimeoutException("Local ADB authorization or operation timed out")
    }

    private fun deadline(timeoutMs: Long): Long = System.nanoTime() + timeoutMs * 1_000_000L

    private companion object { const val MAX_RESPONSE_BYTES = 256 * 1024 }
}

internal interface AdbAuthKey {
    fun signToken(token: ByteArray): ByteArray
    fun publicKeyPacket(): ByteArray
}

/** AndroidKeyStore private material stays in the platform provider and is never serialized. */
internal class AndroidAdbAuthKey(alias: String) : AdbAuthKey {
    private val entry = loadOrCreate(alias)
    private val publicKey = entry.certificate.publicKey as RSAPublicKey

    override fun signToken(token: ByteArray): ByteArray {
        require(token.size == 20) { "ADB authentication token must contain 20 bytes" }
        return Signature.getInstance("NONEwithRSA").run {
            initSign(entry.privateKey)
            update(AdbRsaAuth.SHA1_DIGEST_INFO)
            update(token)
            sign()
        }
    }

    override fun publicKeyPacket(): ByteArray = AdbRsaAuth.publicKeyPacket(publicKey)

    private companion object {
        @Synchronized
        fun loadOrCreate(alias: String): KeyStore.PrivateKeyEntry {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getEntry(alias, null) as? KeyStore.PrivateKeyEntry)?.let { return it }
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_NONE)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .setUserAuthenticationRequired(false)
                    .build())
                generateKeyPair()
            }
            return store.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
                ?: throw IOException("AndroidKeyStore could not retain the local ADB key")
        }
    }
}

internal object AdbRsaAuth {
    val SHA1_DIGEST_INFO = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)
    private val TWO_32 = BigInteger.ONE.shiftLeft(32)

    /** Android's 524-byte RSAPublicKey struct, not an X.509 SubjectPublicKeyInfo. */
    fun publicKeyPacket(key: RSAPublicKey): ByteArray {
        require(key.modulus.bitLength() == 2048 && key.publicExponent == BigInteger.valueOf(65537)) {
            "ADB requires a 2048-bit RSA key with exponent 65537"
        }
        val modulus = key.modulus
        val n0inv = modulus.mod(TWO_32).modInverse(TWO_32).negate().mod(TWO_32).toInt()
        val rr = BigInteger.ONE.shiftLeft(4096).mod(modulus)
        val encoded = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(64).putInt(n0inv).put(littleEndian(modulus)).put(littleEndian(rr))
            .putInt(65537).array()
        return (Base64.getEncoder().encodeToString(encoded) + " couchy@android\u0000").toByteArray(Charsets.US_ASCII)
    }

    private fun littleEndian(number: BigInteger): ByteArray {
        val bytes = number.toByteArray()
        return ByteArray(256) { index -> bytes.getOrElse(bytes.lastIndex - index) { 0 } }
    }
}
