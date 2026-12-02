package com.conreo.couchytv.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.EOFException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/** The phone sends back a one-time OAuth code. The PKCE verifier stays on the TV. */
internal class HomeAssistantPairing private constructor(
    private val listener: ServerSocket,
    private val server: HttpUrl,
    address: Inet4Address,
) : AutoCloseable {
    private val clientId = "http://${address.hostAddress}:${listener.localPort}/"
    private val callback = "${clientId}home-assistant"
    private val state = randomValue()
    private val verifier = randomValue()
    val signInUrl: String = HomeAssistant.endpoint(server, "auth", "authorize").newBuilder()
        .addQueryParameter("response_type", "code").addQueryParameter("client_id", clientId)
        .addQueryParameter("redirect_uri", callback).addQueryParameter("state", state)
        .addQueryParameter("code_challenge_method", "S256")
        .addQueryParameter("code_challenge", urlEncode(MessageDigest.getInstance("SHA-256").digest(verifier.encodeToByteArray())))
        .build().toString()

    suspend fun await(): HomeAssistantCredential = withContext(Dispatchers.IO) {
        val deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(5)
        while (System.nanoTime() < deadline) {
            currentCoroutineContext().ensureActive()
            val peer = try { listener.accept() } catch (_: SocketTimeoutException) { continue }
            val code = peer.use { socket ->
                socket.soTimeout = 1500
                val path = try { readLocalGetPath(socket.getInputStream().buffered()) } catch (_: java.io.IOException) { null }
                val target = path?.let { (clientId.dropLast(1) + it).toHttpUrlOrNull() }
                val code = target?.takeIf { it.encodedPath == "/home-assistant" && it.queryParameter("state") == state }
                    ?.queryParameter("code")?.takeIf { it.length in 1..1024 }
                val result = if (code == null) "400 Bad Request" else "200 OK"
                val message = if (code == null) "The Couchy pairing request could not be completed."
                    else "Return to your TV to finish connecting Home Assistant."
                runCatching {
                    socket.getOutputStream().write(("HTTP/1.1 $result\r\nContent-Type: text/plain; charset=utf-8\r\n" +
                        "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n" +
                        "Content-Length: ${message.toByteArray().size}\r\n\r\n$message").encodeToByteArray())
                }
                code
            }
            if (code != null) {
                listener.close()
                return@withContext HomeAssistant.exchange(server, clientId, code, verifier)
            }
        }
        throw SocketTimeoutException("Home Assistant pairing expired")
    }

    override fun close() = listener.close()

    companion object {
        private fun urlEncode(bytes: ByteArray): String =
            Base64.encodeToString(bytes, Base64.NO_PADDING or Base64.NO_WRAP or Base64.URL_SAFE)
        private fun randomValue(): String = urlEncode(ByteArray(32).also(SecureRandom()::nextBytes))

        fun open(context: Context, server: HttpUrl): HomeAssistantPairing? {
            val address = localIpv4Address(context) ?: return null
            return HomeAssistantPairing(openLocalListener(address), server, address)
        }
    }
}

@Suppress("DEPRECATION")
internal fun localIpv4Address(context: Context): Inet4Address? {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
    return manager.allNetworks.asSequence().filter { network ->
        val capability = manager.getNetworkCapabilities(network)
        capability?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            capability?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
    }.flatMap { manager.getLinkProperties(it)?.linkAddresses.orEmpty().asSequence() }
        .mapNotNull { it.address as? Inet4Address }
        .firstOrNull { it.isSiteLocalAddress }
}

internal fun openLocalListener(address: Inet4Address): ServerSocket {
    val listener = ServerSocket()
    return try {
        listener.bind(InetSocketAddress(address, 0))
        listener.soTimeout = 1_000
        listener
    } catch (failure: Exception) {
        listener.close()
        throw failure
    }
}

internal fun readLocalGetPath(input: InputStream): String? {
    val headers = StringBuilder()
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
    repeat(8192) {
        if (System.nanoTime() >= deadline) return null
        val next = input.read()
        if (next == -1) throw EOFException()
        headers.append(next.toChar())
        val length = headers.length
        if (length >= 4 && headers.substring(length - 4) == "\r\n\r\n") {
            val request = headers.toString().substringBefore("\r\n").split(' ')
            val path = request.getOrNull(1) ?: return null
            return path.takeIf { request.firstOrNull() == "GET" && it.startsWith('/') && !it.startsWith("//") }
        }
    }
    return null
}
