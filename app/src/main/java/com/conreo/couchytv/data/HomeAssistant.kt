package com.conreo.couchytv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import okio.BufferedSource
import okio.buffer
import okio.source
import org.apache.http.config.MessageConstraints
import org.apache.http.entity.ByteArrayEntity
import org.apache.http.impl.DefaultBHttpClientConnection
import org.apache.http.message.BasicHttpEntityEnclosingRequest
import org.apache.http.message.BasicHttpRequest
import org.apache.http.protocol.HttpCoreContext
import org.apache.http.protocol.HttpRequestExecutor
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class HomeAssistantConfig(
    val server: String = "",
    val enabled: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val includeRoomName: Boolean = false,
    val wasPaired: Boolean? = null,
    val groupOverlayByRoom: Boolean = false,
    val cameraWorkflow: HomeCameraWorkflow = HomeCameraWorkflow(),
)

private val entityIdPattern = Regex("(light|switch|fan|scene|climate|cover|sensor|binary_sensor|camera|event)\\.[a-z0-9_]{1,200}")
internal const val MAX_HOME_FAVORITES = 24
internal fun supportedHomeEntity(id: String) = entityIdPattern.matches(id)
internal fun isHomeScene(id: String) = id.startsWith("scene.") && supportedHomeEntity(id)
internal fun isHomeCamera(id: String) = id.startsWith("camera.") && supportedHomeEntity(id)

internal fun LauncherConfig.restoredHomeAssistantServer(): HttpUrl? {
    val server = homeAssistantUrl(homeAssistant.server) ?: return null
    val wasPaired = homeAssistant.wasPaired ?: (
        homeAssistant.enabled || homeAssistant.favorites.isNotEmpty() || widgets.slots.values.any { widget ->
            homeAssistantUrl(widget.scene?.server.orEmpty()) == server ||
                homeAssistantUrl(widget.homeDevices?.server.orEmpty()) == server ||
                homeAssistantUrl(widget.camera?.server.orEmpty()) == server
        }
    )
    return server.takeIf { wasPaired }
}

internal fun homeAssistantUrl(value: String): HttpUrl? =
    value.trim().takeIf { it.length <= 500 }?.toHttpUrlOrNull()?.takeIf {
        it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null
    }

@Serializable
internal class HomeAssistantCredential(val server: String, val clientId: String, val refreshToken: String)

internal object HomeAssistantCredentials {
    private const val alias = "couchy.homeassistant"
    private const val ivSize = 12
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "home-assistant"))

    @Synchronized
    fun read(context: Context, server: HttpUrl): HomeAssistantCredential? {
        val bytes = try { file(context).readFully() } catch (_: FileNotFoundException) { return null }
        require(bytes.size in (ivSize + 16)..16_384)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, ivSize))
        return Json.decodeFromString<HomeAssistantCredential>(
            cipher.doFinal(bytes, ivSize, bytes.size - ivSize).decodeToString(),
        ).takeIf { it.server == server.toString() }
    }

    @Synchronized
    fun save(context: Context, credential: HomeAssistantCredential) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == ivSize)
        val bytes = cipher.iv + cipher.doFinal(Json.encodeToString(HomeAssistantCredential.serializer(), credential).encodeToByteArray())
        val file = file(context)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }

    @Synchronized
    fun remove(context: Context) = file(context).delete()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }
}

@Serializable
internal data class HomeEntity(
    @SerialName("entity_id") val id: String,
    val state: String,
    val attributes: JsonObject = JsonObject(emptyMap()),
    @Transient val roomName: String? = null,
    @Transient val prefixRoomName: Boolean = true,
) {
    val name: String get() = (attributes["friendly_name"] as? JsonPrimitive)?.contentOrNull
        ?.take(150)?.takeIf { it.isNotBlank() } ?: id.substringAfter('.').replace('_', ' ')
    val displayName: String
        get() {
            val label = name
            val room = roomName?.takeIf { prefixRoomName } ?: return label
            val alreadyPrefixed = label.startsWith(room, ignoreCase = true) &&
                (label.length == room.length || label[room.length].isWhitespace() || label[room.length] in "-–—:·")
            return if (alreadyPrefixed) label else "$room · $label"
        }
    val domain: String get() = id.substringBefore('.')
    val available: Boolean get() = state != "unavailable" && (domain == "scene" || state != "unknown")
    val isOn: Boolean get() = state == "on"
    val supportsBrightness: Boolean get() = domain == "light" &&
        ((attributes["supported_color_modes"] as? JsonArray)?.any { mode ->
            (mode as? JsonPrimitive)?.contentOrNull in dimmableLightModes
        } ?: (attribute("brightness")?.intOrNull != null ||
            attribute("supported_features")?.intOrNull?.and(1) == 1))
    val brightnessPercent: Int? get() = if (!supportsBrightness || !available) null else if (!isOn) 0
        else attribute("brightness")?.intOrNull?.takeIf { it in 0..255 }?.let { (it * 100 + 127) / 255 }
    val isCamera: Boolean get() = domain == "camera"
    val isSensor: Boolean get() = domain == "sensor" || domain == "binary_sensor" || domain == "event"
    val reading: String get() = state.filterNot(Char::isISOControl).take(100)
    val unitOfMeasurement: String? get() = attribute("unit_of_measurement")?.contentOrNull
        ?.filterNot(Char::isISOControl)?.take(24)?.takeIf(String::isNotBlank)
    val deviceClass: String? get() = attribute("device_class")?.contentOrNull
    val isWindowCover: Boolean get() = domain == "cover" && deviceClass in windowCoverClasses
    val coverPosition: Int? get() = attribute("current_position")?.intOrNull?.takeIf { it in 0..100 }
    fun supportsCoverAction(action: HomeCoverAction): Boolean {
        val features = attribute("supported_features")?.intOrNull ?: return false
        return isWindowCover && available && features >= 0 && (features and action.flag) != 0
    }
    val iconName: String? get() = attribute("icon")?.contentOrNull?.takeIf { it.startsWith("mdi:") }
        ?.removePrefix("mdi:")?.takeIf(mdiNamePattern::matches)
    val currentTemperature: Double? get() = temperatureAttribute("current_temperature")
    val targetTemperature: Double? get() = temperatureAttribute("temperature")
    val currentHumidity: Double? get() = temperatureAttribute("current_humidity")?.takeIf { it in 0.0..100.0 }
    val hvacAction: String? get() = attribute("hvac_action")?.contentOrNull
    val hvacModes: List<HomeHvacMode> get() = (attributes["hvac_modes"] as? JsonArray).orEmpty()
        .mapNotNull { value -> HomeHvacMode.entries.find { it.wireValue == (value as? JsonPrimitive)?.contentOrNull } }
        .distinct()
    val targetLow: Double? get() = temperatureAttribute("target_temp_low")
    val targetHigh: Double? get() = temperatureAttribute("target_temp_high")
    val temperatureUnit: String get() = attribute("temperature_unit")?.contentOrNull
        ?.takeIf { it == "°C" || it == "°F" } ?: "°"
    val temperatureControl: HomeTemperatureControl?
        get() = if (state == "heat_cool" || !supportsTemperature(1)) null
            else targetTemperature?.let(::temperatureControlFor)
    val temperatureRange: HomeTemperatureRange?
        get() {
            if (!supportsTemperature(2) || (state in setOf("heat", "cool") && temperatureControl != null)) return null
            val low = targetLow ?: return null
            val high = targetHigh ?: return null
            if (low > high) return null
            val lower = temperatureControlFor(low) ?: return null
            val upper = temperatureControlFor(high) ?: return null
            return HomeTemperatureRange(lower, upper)
        }

    private fun supportsTemperature(feature: Int): Boolean = domain == "climate" && available &&
        (attribute("supported_features")?.intOrNull?.let { (it and feature) != 0 } ?: true)

    private fun temperatureControlFor(target: Double): HomeTemperatureControl? {
        val minimum = temperatureAttribute("min_temp") ?: return null
        val maximum = temperatureAttribute("max_temp") ?: return null
        if (target !in minimum..maximum || minimum == maximum) return null
        val step = temperatureAttribute("target_temp_step")?.takeIf { it > 0 } ?: 1.0
        return HomeTemperatureControl(target, minimum, maximum, step)
    }

    private fun attribute(name: String) = attributes[name] as? JsonPrimitive
    private fun temperatureAttribute(name: String): Double? = attribute(name)?.doubleOrNull?.takeIf(Double::isFinite)
}

private val dimmableLightModes = setOf("brightness", "color_temp", "hs", "xy", "rgb", "rgbw", "rgbww", "white")
private val windowCoverClasses = setOf("blind", "curtain", "shade", "shutter")

internal enum class HomeCoverAction(val flag: Int, val service: String) {
    Open(1, "open_cover"),
    Stop(8, "stop_cover"),
    Close(2, "close_cover"),
}

private val mdiNamePattern = Regex("[a-z0-9-]{1,100}")

internal enum class HomeHvacMode(val wireValue: String) {
    Off("off"), Heat("heat"), Cool("cool"), HeatCool("heat_cool"), Auto("auto"),
}

internal data class HomeTemperatureRange(val heat: HomeTemperatureControl, val cool: HomeTemperatureControl)

internal data class HomeTemperatureControl(val target: Double, val min: Double, val max: Double, val step: Double) {
    fun adjust(value: Double, direction: Int): Double =
        (Math.round((value + direction * step) * 1_000) / 1_000.0).coerceIn(min, max)
}

internal class HomeAssistantAuthException : IOException("Home Assistant authorization expired")

internal class HomeAssistant(val server: HttpUrl, private val credentials: HomeAssistantCredential) {
    private val tokenLock = Mutex()
    private val roomsLock = Mutex()
    private var rooms: Map<String, String?> = emptyMap()
    private var roomsExpireAt = 0L
    private var roomsUnavailableUntil = 0L
    private var token: TokenResponse? = null
    private var expiresAt = 0L

    suspend fun entities(includeRoomName: Boolean = false, loadRooms: Boolean = includeRoomName): List<HomeEntity> {
        val request = Request.Builder().url(endpoint(server, "api", "states"))
        val entities = json.decodeFromString<List<HomeEntity>>(authorized(request))
            .filter { supportedHomeEntity(it.id) && (it.domain != "cover" || it.isWindowCover) }
        val roomNames = if (loadRooms && entities.isNotEmpty()) roomNames(entities) else emptyMap()
        return entities.map { entity ->
            val room = roomNames[entity.id]
            if (room == null) entity else entity.copy(roomName = room, prefixRoomName = includeRoomName)
        }.sortedWith(compareBy({ it.displayName.lowercase() }, { it.id }))
    }

    private suspend fun roomNames(entities: List<HomeEntity>): Map<String, String?> = roomsLock.withLock {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < roomsUnavailableUntil) return@withLock rooms
        val ids = entities.map(HomeEntity::id)
        if (now < roomsExpireAt && ids.all(rooms::containsKey)) return@withLock rooms
        val body = buildJsonObject {
            put("template", JsonPrimitive(areaNamesTemplate))
            put("variables", buildJsonObject { put("ids", JsonArray(ids.map(::JsonPrimitive))) })
        }
        try {
            val request = Request.Builder().url(endpoint(server, "api", "template"))
                .post(body.toString().toRequestBody("application/json".toMediaType()))
            val response = json.decodeFromString<Map<String, String?>>(authorized(request))
            rooms = ids.associateWith { id ->
                response[id]?.filterNot(Char::isISOControl)?.trim()?.take(150)?.takeIf(String::isNotEmpty)
            }
            roomsExpireAt = now + 60_000
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            if (failure is HomeAssistantAuthException) rooms = emptyMap()
            roomsUnavailableUntil = now + 60_000
        }
        rooms
    }

    suspend fun operate(entity: HomeEntity) {
        require(supportedHomeEntity(entity.id) && entity.available)
        require(entity.domain != "climate" && entity.domain != "cover" && !entity.isSensor && !entity.isCamera)
        if (entity.domain == "scene") activateScene(entity.id)
        else callEntityService(entity.id, if (entity.isOn) "turn_off" else "turn_on")
    }

    suspend fun activateScene(sceneId: String) {
        require(isHomeScene(sceneId))
        callEntityService(sceneId, "turn_on")
    }

    suspend fun operateCover(entity: HomeEntity, action: HomeCoverAction) {
        require(supportedHomeEntity(entity.id) && entity.supportsCoverAction(action))
        callEntityService(entity.id, action.service)
    }

    suspend fun setLightBrightness(entity: HomeEntity, percent: Int) {
        require(supportedHomeEntity(entity.id) && entity.available && entity.supportsBrightness)
        require(percent in 0..100 && percent % 10 == 0)
        if (percent == 0) callEntityService(entity.id, "turn_off")
        else callEntityService(entity.id, "turn_on") { put("brightness_pct", JsonPrimitive(percent)) }
    }

    suspend fun setTemperature(entity: HomeEntity, value: Double) {
        require(supportedHomeEntity(entity.id))
        val control = requireNotNull(entity.temperatureControl)
        require(value.isFinite() && value in control.min..control.max)
        callEntityService(entity.id, "set_temperature") { put("temperature", JsonPrimitive(value)) }
    }

    suspend fun setTemperatureRange(entity: HomeEntity, low: Double, high: Double) {
        require(supportedHomeEntity(entity.id))
        val range = requireNotNull(entity.temperatureRange)
        require(low.isFinite() && high.isFinite() && low <= high &&
            low in range.heat.min..range.heat.max && high in range.cool.min..range.cool.max)
        callEntityService(entity.id, "set_temperature") {
            put("target_temp_low", JsonPrimitive(low))
            put("target_temp_high", JsonPrimitive(high))
        }
    }

    suspend fun setHvacMode(entity: HomeEntity, mode: HomeHvacMode) {
        require(supportedHomeEntity(entity.id) && entity.domain == "climate" && entity.available && mode in entity.hvacModes)
        callEntityService(entity.id, "set_hvac_mode") { put("hvac_mode", JsonPrimitive(mode.wireValue)) }
    }

    private suspend fun callEntityService(
        entityId: String, action: String, arguments: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {},
    ) {
        val body = buildJsonObject {
            put("entity_id", JsonPrimitive(entityId))
            arguments()
        }
        authorized(Request.Builder().url(endpoint(server, "api", "services", entityId.substringBefore('.'), action))
            .post(body.toString().toRequestBody("application/json".toMediaType())))
    }

    suspend fun cameraTriggerSources(favorites: Set<String>): Map<String, Set<String>> {
        if (favorites.isEmpty()) return emptyMap()
        require(favorites.size <= MAX_HOME_FAVORITES && favorites.all(::supportedHomeEntity))
        val body = buildJsonObject {
            put("template", JsonPrimitive(cameraTriggerSourcesTemplate))
            put("variables", buildJsonObject { put("ids", JsonArray(favorites.map(::JsonPrimitive))) })
        }
        val request = Request.Builder().url(endpoint(server, "api", "template"))
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        return json.decodeFromString<Map<String, Set<String>>>(authorized(request))
    }

    suspend fun cameraTriggerState(entityId: String): HomeEntity {
        require(isCameraTriggerEntity(entityId))
        return json.decodeFromString(authorized(Request.Builder().url(endpoint(server, "api", "states", entityId))))
    }

    fun cameraPreviewFrames(entityId: String, maxSide: Int): Flow<Bitmap> = channelFlow {
        require(isHomeCamera(entityId) && maxSide in 1..1920)
        val request = Request.Builder().url(endpoint(server, "api", "camera_proxy_stream", entityId))
            .header("Authorization", "Bearer ${accessToken()}").build()
        readResponse(request, stream = true) { source ->
            if (source == null) throw IOException("Empty Home Assistant camera stream")
            while (!source.exhausted()) {
                currentCoroutineContext().ensureActive()
                val frame = readHomeCameraPart(source) ?: break
                send(decodeCameraImage(frame, maxSide))
            }
        }
    }.conflate()

    suspend fun cameraImage(entityId: String, maxSide: Int): Bitmap {
        require(isHomeCamera(entityId) && maxSide in 1..1920)
        val request = Request.Builder().url(endpoint(server, "api", "camera_proxy", entityId))
            .header("Authorization", "Bearer ${accessToken()}").build()
        val bytes = requestBytes(request, limit = 8L * 1024 * 1024)
        return withContext(Dispatchers.IO) { decodeCameraImage(bytes, maxSide) }
    }

    private fun decodeCameraImage(bytes: ByteArray, maxSide: Int): Bitmap {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth !in 1..8192 || options.outHeight !in 1..8192) {
            throw IOException("Invalid Home Assistant camera image dimensions")
        }
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > maxSide * 2) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IOException("Invalid Home Assistant camera image")
    }

    private suspend fun authorized(builder: Request.Builder): String =
        request(builder.header("Authorization", "Bearer ${accessToken()}").build())

    suspend fun validateSignIn() {
        accessToken()
    }

    private suspend fun accessToken(): String = tokenLock.withLock {
        val now = android.os.SystemClock.elapsedRealtime()
        val current = token?.takeIf { now < expiresAt } ?: token(server, FormBody.Builder()
            .add("grant_type", "refresh_token").add("client_id", credentials.clientId)
            .add("refresh_token", credentials.refreshToken).build()).also {
            token = it
            expiresAt = now + (it.expiresIn.coerceIn(30L, 7_200L) - 20) * 1000
        }
        current.accessToken
    }

    @Serializable
    private class TokenResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long = 1800,
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(10, TimeUnit.SECONDS).build()
        private val streamClient = client.newBuilder().callTimeout(0, TimeUnit.SECONDS).build()
        // Pass IDs as data to a fixed, read-only template. Home Assistant resolves entity/device area inheritance.
        private const val cameraTriggerSourcesTemplate = """{ {% for id in ids %}{% set device = device_id(id) %}{{ id | to_json }}: {{ (device_entities(device) if device else []) | to_json }}{% if not loop.last %}, {% endif %}{% endfor %} }"""
        private const val areaNamesTemplate = """{ {% for id in ids %}{{ id | to_json }}: {{ area_name(id) | to_json }}{% if not loop.last %}, {% endif %}{% endfor %} }"""
        private const val maxBody = 2L * 1024 * 1024

        internal fun endpoint(server: HttpUrl, vararg segments: String): HttpUrl =
            server.newBuilder().apply {
                if (server.pathSegments.last().isEmpty()) removePathSegment(server.pathSize - 1)
                segments.forEach(::addPathSegment)
            }.build()

        suspend fun exchange(server: HttpUrl, clientId: String, code: String, verifier: String): HomeAssistantCredential {
            val response = token(server, FormBody.Builder().add("grant_type", "authorization_code")
                .add("client_id", clientId).add("code", code).add("code_verifier", verifier).build())
            val refresh = response.refreshToken?.takeIf { it.isNotBlank() && it.length <= 4096 }
                ?: throw HomeAssistantAuthException()
            return HomeAssistantCredential(server.toString(), clientId, refresh)
        }

        suspend fun revoke(server: HttpUrl, credential: HomeAssistantCredential) {
            request(Request.Builder().url(endpoint(server, "auth", "revoke"))
                .post(FormBody.Builder().add("token", credential.refreshToken).build()).build())
        }

        private suspend fun token(server: HttpUrl, data: FormBody): TokenResponse =
            json.decodeFromString(request(Request.Builder().url(endpoint(server, "auth", "token")).post(data).build(), auth = true))

        private suspend fun request(request: Request, auth: Boolean = false): String =
            requestBytes(request, auth).decodeToString()

        private suspend fun requestBytes(
            request: Request, auth: Boolean = false, limit: Long = maxBody,
        ): ByteArray = readResponse(request, auth = auth) { source ->
            if (source == null) return@readResponse ByteArray(0)
            if (source.request(limit + 1)) throw IOException("Home Assistant response too large")
            source.readByteArray()
        }

        private suspend fun <T> readResponse(
            request: Request, auth: Boolean = false, stream: Boolean = false,
            read: suspend (BufferedSource?) -> T,
        ): T = withContext(Dispatchers.IO) {
            if (request.url.isHttps) {
                val connection = if (stream) streamClient else client
                connection.newCall(request).execute().use { response ->
                    checkStatus(response.code, auth)
                    read(response.body?.source())
                }
            } else {
                requestLocalHttp(request, auth, read)
            }
        }

        // Use a direct connection only for the Home Assistant server explicitly configured as HTTP.
        private suspend fun <T> requestLocalHttp(
            request: Request, auth: Boolean, read: suspend (BufferedSource?) -> T,
        ): T {
            val url = request.url
            val target = url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
            val body = request.body
            val message = if (body == null) BasicHttpRequest(request.method, target) else {
                val bytes = Buffer().also(body::writeTo).readByteArray()
                BasicHttpEntityEnclosingRequest(request.method, target).apply {
                    entity = ByteArrayEntity(bytes)
                    setHeader("Content-Length", bytes.size.toString())
                    body.contentType()?.let { setHeader("Content-Type", it.toString()) }
                }
            }
            message.setHeader("Host", url.toUri().rawAuthority)
            message.setHeader("Connection", "close")
            request.header("Authorization")?.let { message.setHeader("Authorization", it) }
            Socket().use { socket ->
                socket.connect(InetSocketAddress(url.host, url.port), 10_000)
                socket.soTimeout = 10_000
                val constraints = MessageConstraints.custom().setMaxHeaderCount(100).setMaxLineLength(8_192).build()
                DefaultBHttpClientConnection(8_192, null, null, constraints).use { connection ->
                    connection.bind(socket)
                    val response = HttpRequestExecutor().execute(message, connection, HttpCoreContext.create())
                    checkStatus(response.statusLine.statusCode, auth)
                    return read(response.entity?.content?.source()?.buffer())
                }
            }
        }

        private fun checkStatus(code: Int, auth: Boolean) {
            if (code == 401 || code == 403 || (auth && code == 400)) throw HomeAssistantAuthException()
            if (code !in 200..299) throw IOException("Home Assistant HTTP $code")
        }
    }
}
