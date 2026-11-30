package com.conreo.couchytv.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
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
)

private val entityIdPattern = Regex("(light|switch|fan|scene)\\.[a-z0-9_]{1,200}")
internal const val MAX_HOME_FAVORITES = 24
internal fun supportedHomeEntity(id: String) = entityIdPattern.matches(id)
internal fun isHomeScene(id: String) = id.startsWith("scene.") && supportedHomeEntity(id)

internal fun homeAssistantUrl(value: String): HttpUrl? =
    value.trim().takeIf { it.length <= 500 }?.toHttpUrlOrNull()?.takeIf {
        it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null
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
) {
    val name: String get() = (attributes["friendly_name"] as? JsonPrimitive)?.contentOrNull
        ?.take(150)?.takeIf { it.isNotBlank() } ?: id.substringAfter('.').replace('_', ' ')
    val domain: String get() = id.substringBefore('.')
    val available: Boolean get() = state != "unavailable" && (domain == "scene" || state != "unknown")
    val isOn: Boolean get() = state == "on"
}

internal class HomeAssistantAuthException : IOException("Home Assistant authorization expired")

internal class HomeAssistant(val server: HttpUrl, private val credentials: HomeAssistantCredential) {
    private val tokenLock = kotlinx.coroutines.sync.Mutex()
    private var token: TokenResponse? = null
    private var expiresAt = 0L

    suspend fun entities(): List<HomeEntity> {
        val request = Request.Builder().url(endpoint(server, "api", "states"))
        return json.decodeFromString<List<HomeEntity>>(authorized(request))
            .filter { supportedHomeEntity(it.id) }
            .sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
    }

    suspend fun operate(entity: HomeEntity) {
        require(supportedHomeEntity(entity.id) && entity.available)
        if (entity.domain == "scene") activateScene(entity.id)
        else callEntityService(entity.id, if (entity.isOn) "turn_off" else "turn_on")
    }

    suspend fun activateScene(sceneId: String) {
        require(isHomeScene(sceneId))
        callEntityService(sceneId, "turn_on")
    }

    private suspend fun callEntityService(entityId: String, action: String) {
        val body = buildJsonObject { put("entity_id", JsonPrimitive(entityId)) }
        authorized(Request.Builder().url(endpoint(server, "api", "services", entityId.substringBefore('.'), action))
            .post(body.toString().toRequestBody("application/json".toMediaType())))
    }

    private suspend fun authorized(builder: Request.Builder): String {
        tokenLock.lock()
        val access = try {
            val now = android.os.SystemClock.elapsedRealtime()
            val current = token?.takeIf { now < expiresAt } ?: token(server, FormBody.Builder()
                .add("grant_type", "refresh_token").add("client_id", credentials.clientId)
                .add("refresh_token", credentials.refreshToken).build()).also {
                token = it
                expiresAt = now + (it.expiresIn.coerceIn(30L, 7_200L) - 20) * 1000
            }
            current.accessToken
        } finally {
            tokenLock.unlock()
        }
        return request(builder.header("Authorization", "Bearer $access").build())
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

        private suspend fun request(request: Request, auth: Boolean = false): String = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403 || (auth && response.code == 400)) {
                    throw HomeAssistantAuthException()
                }
                if (!response.isSuccessful) throw IOException("Home Assistant HTTP ${response.code}")
                val source = response.body?.source() ?: return@use ""
                if (source.request(maxBody + 1)) throw IOException("Home Assistant response too large")
                source.readUtf8()
            }
        }
    }
}
