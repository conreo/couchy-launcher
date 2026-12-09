package com.conreo.couchytv.data

import android.content.Context
import android.text.TextUtils
import android.view.View
import com.conreo.couchytv.R
import java.io.IOException
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.UUID
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Serves the static guide on the TV's LAN for the duration of the QR step. */
internal class FireHomePhoneGuide private constructor(
    private val listener: ServerSocket,
    private val page: ByteArray,
) : AutoCloseable {
    private val path = "/fire-tv/${UUID.randomUUID()}"
    val url = "http://${listener.inetAddress.hostAddress}:${listener.localPort}$path"

    suspend fun serve() {
        while (true) {
            currentCoroutineContext().ensureActive()
            val peer = try { listener.accept() } catch (_: SocketTimeoutException) { continue }
            peer.use { socket ->
                try {
                    socket.soTimeout = 1_000
                    val found = readLocalGetPath(socket.getInputStream().buffered()) == path
                    val status = if (found) "200 OK" else "404 Not Found"
                    val headers = "HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\n" +
                        "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n" +
                        "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'\r\n" +
                        "Connection: close\r\nContent-Length: ${if (found) page.size else 0}\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.encodeToByteArray())
                        if (found) write(page)
                    }
                } catch (_: IOException) {
                    // A browser may cancel a request when handing off to the app store.
                }
            }
        }
    }

    override fun close() = listener.close()

    companion object {
        fun open(context: Context): FireHomePhoneGuide? {
            val address = localIpv4Address(context) ?: return null
            val configuration = context.resources.configuration
            val strings = mapOf(
                "TITLE" to R.string.fire_companion_guide_title,
                "HEADING" to R.string.fire_companion_guide_heading,
                "INTRO" to R.string.fire_companion_guide_intro,
                "INSTALL" to R.string.fire_home_guide_install,
                "CONNECT" to R.string.fire_home_guide_connect,
                "ADDRESS" to R.string.fire_home_guide_address,
                "AUTHORIZE" to R.string.fire_home_guide_authorize,
                "RUN" to R.string.fire_home_guide_run,
                "COPY" to R.string.fire_home_guide_copy,
                "COPIED" to R.string.fire_home_guide_copied,
                "MANUAL_COPY" to R.string.fire_home_guide_manual_copy,
                "FINISH" to R.string.fire_companion_guide_finish,
            )
            val page = context.assets.open("fire-home-phone.html").bufferedReader().use { it.readText() }
            val localizedPage = Regex("""\{\{([A-Z_]+)\}\}""").replace(page) { match ->
                val value = when (val key = match.groupValues[1]) {
                    "LANG" -> configuration.locales[0].toLanguageTag()
                    "DIR" -> if (configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) "rtl" else "ltr"
                    "GRANT_COMMAND" -> FireHome.GRANT_COMMAND
                    else -> context.getString(strings.getValue(key))
                }
                TextUtils.htmlEncode(value)
            }
            return FireHomePhoneGuide(openLocalListener(address), localizedPage.encodeToByteArray())
        }
    }
}
