package com.conreo.couchytv.data

import android.content.Context
import android.os.Build
import com.conreo.couchytv.R
import com.conreo.couchytv.BuildConfig
import io.xbot.tdlib.TdLib
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Opt-in Telegram backup: the TV signs in using a QR code or phone number
 * and any required verification, then sends or reads a
 * `.couchybak` file in Saved Messages. Nothing is uploaded until the user
 * picks Save in the Cloud.
 *
 * Requires `telegram.api.id` + `telegram.api.hash` from https://my.telegram.org
 * at build time (local.properties / env). Empty = Cloud options toast
 * "not configured".
 */
class TelegramCloudBackup private constructor(private val app: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startMutex = Mutex()
    private val uploadMutex = Mutex()
    private val authMutex = Mutex()
    @Volatile private var uploadUpdates: Channel<JsonObject>? = null
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JsonObject>>()
    private val started = AtomicBoolean(false)

    @Volatile private var clientId: Int = 0
    private var receiveJob: Job? = null
    @Volatile private var lastAuthType: String = ""
    @Volatile private var phoneLogin = false
    @Volatile private var lastQrLink: String = ""
    @Volatile private var lastPasswordHint: String = ""
    @Volatile private var userId: Long = 0L
    @Volatile private var loginRequested: Boolean = false

    private val _session = MutableStateFlow(CloudSession.Empty)
    val session: StateFlow<CloudSession> = _session.asStateFlow()

    private val _authUi = MutableStateFlow<TelegramAuthUi>(TelegramAuthUi.Idle)
    internal val authUi: StateFlow<TelegramAuthUi> = _authUi.asStateFlow()

    fun isConfigured(): Boolean =
        BuildConfig.TELEGRAM_API_ID != 0 && BuildConfig.TELEGRAM_API_HASH.isNotBlank()

    fun unavailableMessage(): String = app.getString(R.string.cloud_not_configured)

    /** Opens the TDLib client so [session] can show an existing Saved-Messages login. */
    fun warmup() {
        if (isConfigured()) scope.launch { runCatching { ensureStarted() } }
    }

    fun beginLogin() {
        BetaDiagnostics.event("Telegram sign-in requested")
        loginRequested = true
        phoneLogin = false
        _authUi.value = TelegramAuthUi.Working
        showAuthState()
        scope.launch {
            try {
                ensureStarted()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                authStartupFailed(error)
            } catch (error: LinkageError) {
                authStartupFailed(error)
            }
        }
    }

    fun endLogin() {
        loginRequested = false
    }

    suspend fun awaitLoggedIn() {
        _authUi.first { it is TelegramAuthUi.Success }
    }

    fun usePhoneNumber() {
        if (_authUi.value == TelegramAuthUi.Success) return
        phoneLogin = true
        _authUi.value = TelegramAuthUi.Input(TelegramLoginField.Phone)
        BetaDiagnostics.event("Telegram phone sign-in selected")
    }

    internal suspend fun submitLogin(field: TelegramLoginField, value: String) = withContext(Dispatchers.IO) {
        val current = _authUi.value as? TelegramAuthUi.Input ?: return@withContext
        if (!loginRequested || current.field != field || current.submitting) return@withContext
        authMutex.lock()
        try {
            if (!loginRequested || _authUi.value !== current) return@withContext
            val submitting = current.copy(submitting = true, rejected = false)
            if (!_authUi.compareAndSet(current, submitting)) return@withContext
            try {
                if (field == TelegramLoginField.Phone) preparePhoneLogin()
                if (lastAuthType == "authorizationStateReady" || _authUi.value == TelegramAuthUi.Success) {
                    showAuthState()
                    return@withContext
                }
                sendAwait(telegramLoginRequest(field, value), timeoutMs = 30_000)
                val advanced = withTimeoutOrNull(10_000) { _authUi.first { it != submitting } }
                if (advanced == null && loginRequested) {
                    _authUi.compareAndSet(submitting, current.copy(rejected = true))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                recordAuthFailure("Telegram sign-in field=$field", error)
                if (loginRequested) _authUi.compareAndSet(submitting, current.copy(rejected = true))
            }
        } finally {
            authMutex.unlock()
        }
    }

    private suspend fun preparePhoneLogin() {
        suspend fun waitForInputState() {
            check(withTimeoutOrNull(20_000) {
                val starting = setOf("", "authorizationStateWaitTdlibParameters",
                    "authorizationStateClosed", "authorizationStateClosing", "authorizationStateLoggingOut")
                while (lastAuthType in starting) {
                    delay(50)
                }
                true
            } == true) { "Telegram was not ready for sign-in" }
        }

        ensureStarted()
        waitForInputState()
        // TDLib persists pending QR login across close/reopen and won't accept a
        // phone number in that state. Discard the pending attempt first.
        val state = sendAwait(buildJsonObject {
            put("@type", JsonPrimitive("getAuthorizationState"))
        }, timeoutMs = 10_000).str("@type")
        if (state == "authorizationStateReady") {
            _authUi.value = TelegramAuthUi.Success
            return
        }
        if (state != "authorizationStateWaitOtherDeviceConfirmation") return
        BetaDiagnostics.event("Telegram discarding pending QR sign-in for phone sign-in")
        sendAwait(buildJsonObject { put("@type", JsonPrimitive("logOut")) }, timeoutMs = 15_000)
        check(withTimeoutOrNull(15_000) {
            while (started.get()) delay(50)
            true
        } == true) { "Telegram QR session did not close" }
        ensureStarted()
        waitForInputState()
    }

    private fun authStartupFailed(error: Throwable) {
        recordAuthFailure("Telegram sign-in initialization", error)
        if (loginRequested) _authUi.value = TelegramAuthUi.Failed(unsupported = false)
    }

    private fun recordAuthFailure(operation: String, error: Throwable) {
        // Auth responses can contain account data. Record only the numeric error code.
        if (error is TelegramRequestFailure) {
            BetaDiagnostics.event("$operation failed method=${error.method} code=${error.code ?: "timeout"}")
        } else {
            BetaDiagnostics.failure(operation, error)
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        BetaDiagnostics.event("Telegram sign-out requested")
        runCatching {
            sendAwait(buildJsonObject { put("@type", JsonPrimitive("logOut")) })
        }
        loginRequested = false
        userId = 0L
        _session.value = CloudSession.Empty
        _authUi.value = TelegramAuthUi.Idle
    }

    internal suspend fun saveConfig(backup: BackupDocument) = uploadMutex.withLock {
        withContext(Dispatchers.IO) { BetaDiagnostics.operation("Telegram backup upload") { upload(backup) } }
    }

    private suspend fun upload(backup: BackupDocument) {
        ensureReady()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        val timeLabel = SimpleDateFormat("HH:mm yyyy-MM-dd", Locale.US).format(Date())
        val chatId = savedMessagesChatId()
        val file = File.createTempFile("CouchyBackup_${stamp}_", ".$EXT", app.cacheDir)
        val caption = "$TAG\nname=$timeLabel Couchy backup"
        file.writeText(ConfigBackup.encode(backup))
        uploadDocument(chatId, file, caption)
        // TDLib may reuse the uploaded local file for a restore on this TV.
    }

    internal suspend fun submitDiagnostics() = uploadMutex.withLock {
        withContext(Dispatchers.IO) {
            BetaDiagnostics.operation("Telegram diagnostics submission") {
                check(BetaDiagnostics.enabled)
                ensureReady()
                val chat = sendAwait(buildJsonObject {
                    put("@type", JsonPrimitive("searchPublicChat"))
                    put("username", JsonPrimitive(DIAGNOSTICS_BOT))
                }, timeoutMs = 15_000)
                val chatType = chat["type"] as? JsonObject
                val userId = chatType?.long("user_id") ?: 0L
                val chatId = chat.long("id")
                if (chatType?.str("@type") != "chatTypePrivate" || userId == 0L || chatId == 0L) {
                    error("Diagnostic recipient is not a Telegram bot")
                }
                val user = sendAwait(buildJsonObject {
                    put("@type", JsonPrimitive("getUser"))
                    put("user_id", JsonPrimitive(userId))
                }, timeoutMs = 15_000)
                if ((user["type"] as? JsonObject)?.str("@type") != "userTypeBot") {
                    error("Diagnostic recipient is not a Telegram bot")
                }
                val file = File.createTempFile("Couchy-Diagnostics-", ".txt", app.cacheDir)
                try {
                    BetaDiagnostics.copyReport(app, file)
                    uploadDocument(chatId, file, "Couchy Launcher beta diagnostics")
                } finally {
                    file.delete()
                }
            }
        }
    }

    private suspend fun uploadDocument(chatId: Long, file: File, caption: String) {
        val updates = Channel<JsonObject>(capacity = 32)
        try {
            // Listen before sending so a fast upload cannot race the sendMessage response.
            uploadUpdates = updates
            val sent = sendAwait(
                telegramBackupMessage(chatId, file.absolutePath, caption),
                timeoutMs = 90_000,
            )
            awaitBackupUpload(sent, chatId, updates)
        } finally {
            uploadUpdates = null
            updates.close()
        }
    }

    /** Validated settings from the newest sent Couchy backup in Saved Messages. */
    internal suspend fun loadConfig(): BackupDocument? = withContext(Dispatchers.IO) {
        BetaDiagnostics.event("Telegram backup lookup started")
        ensureReady()
        val chatId = savedMessagesChatId()
        val found = sendAwait(
            buildJsonObject {
                put("@type", JsonPrimitive("searchChatMessages"))
                put("chat_id", JsonPrimitive(chatId))
                put("query", JsonPrimitive(TAG))
                put("from_message_id", JsonPrimitive(0))
                put("offset", JsonPrimitive(0))
                put("limit", JsonPrimitive(20))
                put(
                    "filter",
                    buildJsonObject { put("@type", JsonPrimitive("searchMessagesFilterDocument")) },
                )
            },
        )
        val msg = pickLatestBackup(found) ?: return@withContext null
        val fileObj = msg["content"]?.jsonObject
            ?.get("document")?.jsonObject
            ?.get("document")?.jsonObject
            ?: return@withContext null
        require(fileObj.long("size") <= ConfigBackup.MAX_BYTES) { "Backup too large" }
        val local = fileObj["local"]?.jsonObject
        val existing = local?.str("path")?.takeIf(String::isNotBlank)?.let(::File)
        if (local?.str("is_downloading_completed") == "true" && existing?.isFile == true) {
            return@withContext existing.inputStream().use(ConfigBackup::readDocument)
        }
        val fileId = fileObj.int("id")
        if (fileId == 0) return@withContext null
        val downloaded = sendAwait(
            buildJsonObject {
                put("@type", JsonPrimitive("downloadFile"))
                put("file_id", JsonPrimitive(fileId))
                put("priority", JsonPrimitive(1))
                put("offset", JsonPrimitive(0))
                put("limit", JsonPrimitive(ConfigBackup.MAX_BYTES + 1))
                put("synchronous", JsonPrimitive(true))
            },
            timeoutMs = 90_000,
        )
        val downloadedLocal = downloaded["local"]?.jsonObject ?: error("Missing backup download")
        check(downloadedLocal.str("is_downloading_completed") == "true") { "Backup download did not complete" }
        val path = downloadedLocal.str("path")
        check(path.isNotBlank()) { "Missing backup download" }
        File(path).inputStream().use(ConfigBackup::readDocument)
    }

    private suspend fun ensureReady() {
        if (!isConfigured()) throw CloudNotConfigured()
        ensureStarted()
        withTimeout(45_000) {
            while (true) {
                when (lastAuthType) {
                    "authorizationStateReady" -> break
                    "authorizationStateWaitPhoneNumber",
                    "authorizationStateWaitOtherDeviceConfirmation",
                    "authorizationStateWaitPassword",
                    "authorizationStateWaitCode",
                    "authorizationStateWaitEmailAddress",
                    "authorizationStateWaitEmailCode",
                    "authorizationStateWaitRegistration",
                    "authorizationStateWaitPremiumPurchase",
                    -> throw NeedTelegramLogin()
                }
                delay(50)
            }
        }
        if (!_session.value.signedIn) refreshMe()
    }

    private suspend fun savedMessagesChatId(): Long {
        if (userId == 0L) refreshMe()
        val request = buildJsonObject {
            put("@type", JsonPrimitive("createPrivateChat"))
            put("user_id", JsonPrimitive(userId))
            // Resolve the self chat with its current server metadata before sending.
            put("force", JsonPrimitive(false))
        }
        val chat = sendAwait(request)
        val id = chat.long("id")
        check(chat.str("@type") == "chat" && id != 0L) { "Telegram did not return Saved Messages" }
        return id
    }

    private suspend fun refreshMe() {
        val me = sendAwait(buildJsonObject { put("@type", JsonPrimitive("getMe")) })
        val id = me.long("id")
        check(me.str("@type") == "user" && id > 0L) { "Telegram did not return the signed-in user" }
        userId = id
        val username = (me["usernames"] as? JsonObject)?.str("editable_username")
            ?.ifBlank { null }
            ?.let { "@$it" }
        val name = me.str("first_name").trim()
        val label = username ?: name.ifBlank { userId.toString() }
        _session.value = CloudSession(signedIn = true, accountLabel = label)
    }

    private suspend fun ensureStarted() {
        if (!isConfigured()) throw CloudNotConfigured()
        startMutex.withLock {
            if (started.get()) return
            TdLib.execute("""{"@type":"setLogVerbosityLevel","new_verbosity_level":1}""")
            clientId = TdLib.createClientId()
            lastAuthType = ""
            TdLib.requestAuthorizationState(clientId)
            if (receiveJob?.isActive != true) receiveJob = scope.launch { receiveLoop() }
            started.set(true)
        }
    }

    private fun requestQr() {
        scope.launch {
            authMutex.withLock {
                if (!loginRequested || phoneLogin || lastAuthType != "authorizationStateWaitPhoneNumber") return@withLock
                try {
                    sendAwait(buildJsonObject {
                        put("@type", JsonPrimitive("requestQrCodeAuthentication"))
                        put("other_user_ids", buildJsonArray {})
                    }, timeoutMs = 25_000)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    recordAuthFailure("Telegram QR request", error)
                    if (loginRequested && !phoneLogin && lastAuthType == "authorizationStateWaitPhoneNumber") {
                        _authUi.value = TelegramAuthUi.Failed(unsupported = false)
                    }
                }
            }
        }
    }

    private suspend fun receiveLoop() {
        while (true) {
            val raw = runCatching { TdLib.receive(1.0) }.getOrNull()
            if (raw.isNullOrBlank()) continue
            val obj = runCatching {
                kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject
            }.getOrNull()?.takeIf { it.int("@client_id") == clientId } ?: continue
            val extra = obj.str("@extra")
            if (extra.isNotBlank()) pending.remove(extra)?.complete(obj)
            when (obj.str("@type")) {
                "updateAuthorizationState" ->
                    obj["authorization_state"]?.jsonObject?.let { handleAuth(it) }
                "updateMessageSendSucceeded", "updateMessageSendFailed" ->
                    uploadUpdates?.trySend(obj)
            }
        }
    }

    private fun handleAuth(state: JsonObject) {
        val type = state.str("@type")
        lastAuthType = type
        if (BetaDiagnostics.enabled && type.startsWith("authorizationState") && type.length <= 66 && type.all(Char::isLetter)) {
            BetaDiagnostics.event("Telegram authentication state=$type")
        }
        when (type) {
            "authorizationStateWaitTdlibParameters" -> scope.launch {
                try {
                    sendAwait(tdlibParameters())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    authStartupFailed(error)
                }
            }
            "authorizationStateWaitOtherDeviceConfirmation" -> lastQrLink = state.str("link")
            "authorizationStateWaitPassword" -> lastPasswordHint = state.str("password_hint")
            "authorizationStateReady" -> scope.launch { runCatching { refreshMe() } }
            "authorizationStateWaitPhoneNumber", "authorizationStateLoggingOut", "authorizationStateClosing" ->
                _session.value = CloudSession.Empty
            "authorizationStateClosed" -> {
                lastQrLink = ""
                _session.value = CloudSession.Empty
                started.set(false)
            }
        }
        showAuthState()
    }

    private fun showAuthState() {
        if (!loginRequested) return
        fun showInput(field: TelegramLoginField, hint: String = "") {
            val current = _authUi.value as? TelegramAuthUi.Input
            if (current?.field != field) _authUi.value = TelegramAuthUi.Input(field, hint)
        }
        when (lastAuthType) {
            "authorizationStateWaitPhoneNumber" ->
                if (phoneLogin) showInput(TelegramLoginField.Phone) else requestQr()
            "authorizationStateWaitOtherDeviceConfirmation" ->
                if (!phoneLogin && lastQrLink.isNotBlank()) _authUi.value = TelegramAuthUi.Qr(lastQrLink)
            "authorizationStateWaitPassword" -> showInput(TelegramLoginField.Password, lastPasswordHint)
            "authorizationStateWaitCode" -> showInput(TelegramLoginField.Code)
            "authorizationStateWaitEmailAddress" -> showInput(TelegramLoginField.Email)
            "authorizationStateWaitEmailCode" -> showInput(TelegramLoginField.EmailCode)
            "authorizationStateWaitRegistration", "authorizationStateWaitPremiumPurchase" ->
                _authUi.value = TelegramAuthUi.Failed(unsupported = true)
            "authorizationStateReady" -> _authUi.value = TelegramAuthUi.Success
        }
    }

    private fun tdlibParameters(): JsonObject {
        val dir = File(app.filesDir, "tdlib").apply { mkdirs() }.absolutePath
        return buildJsonObject {
            put("@type", JsonPrimitive("setTdlibParameters"))
            put("use_test_dc", JsonPrimitive(false))
            put("database_directory", JsonPrimitive(dir))
            put("files_directory", JsonPrimitive(dir))
            put("database_encryption_key", JsonPrimitive(""))
            put("use_file_database", JsonPrimitive(true))
            put("use_chat_info_database", JsonPrimitive(true))
            put("use_message_database", JsonPrimitive(true))
            put("use_secret_chats", JsonPrimitive(false))
            put("api_id", JsonPrimitive(BuildConfig.TELEGRAM_API_ID))
            put("api_hash", JsonPrimitive(BuildConfig.TELEGRAM_API_HASH))
            put("system_language_code", JsonPrimitive(Locale.getDefault().language.ifBlank { "en" }))
            put("device_model", JsonPrimitive("Android TV (${Build.MODEL})"))
            put("system_version", JsonPrimitive(Build.VERSION.RELEASE ?: ""))
            put("application_version", JsonPrimitive(BuildConfig.VERSION_NAME))
        }
    }

    private suspend fun sendAwait(body: JsonObject, timeoutMs: Long = 60_000): JsonObject {
        ensureStarted()
        val extra = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<JsonObject>()
        pending[extra] = deferred
        val payload = buildJsonObject {
            body.forEach { (k, v) -> put(k, v) }
            put("@extra", JsonPrimitive(extra))
        }
        val method = body.str("@type")
        val result = try {
            TdLib.send(clientId, payload.toString())
            withTimeoutOrNull(timeoutMs) { deferred.await() }
                ?: throw TelegramRequestFailure(method, detail = "Timed out")
        } finally {
            pending.remove(extra)
        }
        if (result.str("@type") == "error") {
            throw TelegramRequestFailure(method, result.int("code"), result.str("message"))
        }
        return result
    }

    private fun pickLatestBackup(found: JsonObject): JsonObject? {
        val messages = found["messages"] as? JsonArray ?: return null
        return messages.map { it.jsonObject }
            .filter { it.isSentMessage() && isCouchyBackup(it) }
            .maxWithOrNull(compareBy({ it.long("date") }, { it.long("id") }))
    }

    private fun isCouchyBackup(msg: JsonObject): Boolean {
        val content = msg["content"]?.jsonObject ?: return false
        if (content.str("@type") != "messageDocument") return false
        val caption = content["caption"]?.jsonObject?.str("text").orEmpty()
        if (caption.startsWith(TAG)) return true
        val name = content["document"]?.jsonObject?.str("file_name").orEmpty()
        return name.endsWith(".$EXT") || name.contains("CouchyBackup")
    }

    companion object {
        const val LOCAL_FILE = ConfigStore.LOCAL_FILE
        const val TAG = "COUCHY_BACKUP"
        const val EXT = "couchybak"
        private const val DIAGNOSTICS_BOT = "DikoPlusBot"

        @Volatile private var instance: TelegramCloudBackup? = null

        fun get(context: Context): TelegramCloudBackup {
            return instance ?: synchronized(this) {
                instance ?: TelegramCloudBackup(context.applicationContext).also { instance = it }
            }
        }
    }
}

data class CloudSession(
    val signedIn: Boolean = false,
    val accountLabel: String = "",
) {
    companion object {
        val Empty = CloudSession()
    }
}

internal sealed class TelegramAuthUi {
    data object Idle : TelegramAuthUi()
    data object Working : TelegramAuthUi()
    data class Qr(val link: String) : TelegramAuthUi()
    data class Input(
        val field: TelegramLoginField,
        val hint: String = "",
        val submitting: Boolean = false,
        val rejected: Boolean = false,
    ) : TelegramAuthUi()
    data object Success : TelegramAuthUi()
    data class Failed(val unsupported: Boolean) : TelegramAuthUi()
}

class NeedTelegramLogin : Exception()
class CloudNotConfigured : Exception()

internal class TelegramRequestFailure(
    val method: String,
    val code: Int? = null,
    detail: String,
) : IllegalStateException(detail) {
    // Exclude paths, links, handles and long numeric identifiers from a shareable log.
    val reason: String? = detail.trim().takeIf {
        it.length in 1..120 && it.matches(Regex("[A-Za-z][A-Za-z0-9_ .,!'()?-]*")) &&
            !Regex("[0-9]{5,}").containsMatchIn(it)
    }
    val diagnostic: String
        get() {
            if (code == null) return "$method timed out"
            val base = "$method failed (Telegram code $code)"
            return reason?.let { "$base: $it" } ?: base
        }
}

private fun JsonObject.str(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

private fun JsonObject.int(key: String): Int =
    this[key]?.jsonPrimitive?.content?.toIntOrNull() ?: 0

private fun JsonObject.long(key: String): Long =
    this[key]?.jsonPrimitive?.longOrNull
        ?: this[key]?.jsonPrimitive?.content?.toLongOrNull()
        ?: 0L

private fun JsonObject.isSentMessage(): Boolean =
    this["sending_state"] == null || this["sending_state"] == JsonNull

internal fun telegramBackupMessage(chatId: Long, path: String, caption: String): JsonObject = buildJsonObject {
    put("@type", JsonPrimitive("sendMessage"))
    put("chat_id", JsonPrimitive(chatId))
    put("input_message_content", buildJsonObject {
        put("@type", JsonPrimitive("inputMessageDocument"))
        // TDLib 1.8.69 expects inputDocument to contain the actual InputFile.
        put("document", buildJsonObject {
            put("@type", JsonPrimitive("inputDocument"))
            put("disable_content_type_detection", JsonPrimitive(true))
            put("document", buildJsonObject {
                put("@type", JsonPrimitive("inputFileLocal"))
                put("path", JsonPrimitive(path))
            })
        })
        put("caption", buildJsonObject {
            put("@type", JsonPrimitive("formattedText"))
            put("text", JsonPrimitive(caption))
            put("entities", buildJsonArray {})
        })
    })
}

internal suspend fun awaitBackupUpload(
    message: JsonObject,
    chatId: Long,
    updates: Channel<JsonObject>,
) {
    val messageId = message.long("id")
    check(message.str("@type") == "message" && messageId != 0L && message.long("chat_id") == chatId) {
        "Telegram did not accept the backup message"
    }
    if (message.isSentMessage()) return
    check(message["sending_state"]?.jsonObject?.str("@type") == "messageSendingStatePending") {
        "Telegram failed to send the backup"
    }
    withTimeout(90_000) {
        while (true) {
            val update = updates.receive()
            val sent = update["message"]?.jsonObject ?: continue
            if (update.long("old_message_id") != messageId || sent.long("chat_id") != chatId) continue
            if (update.str("@type") != "updateMessageSendSucceeded") {
                val error = update["error"] as? JsonObject
                val code = error?.int("code") ?: update.int("error_code")
                val reason = error?.str("message")?.takeIf { it.isNotBlank() } ?: update.str("error_message")
                throw TelegramRequestFailure("sendMessage", code, reason)
            }
            return@withTimeout
        }
    }
}
