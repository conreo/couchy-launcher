package com.conreo.couchytv.data

import java.io.InputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

internal class BackupDocument(val config: LauncherConfig, val smbPassword: String? = null)

/** Shared by document, Downloads, ADB and Telegram paths; old flat JSON remains readable. */
object ConfigBackup {
    const val MAX_BYTES = 1024 * 1024
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun encode(config: LauncherConfig): String = encode(BackupDocument(config))

    internal fun encode(backup: BackupDocument): String {
        val fields = json.encodeToJsonElement(LauncherConfig.serializer(), backup.config).jsonObject
        val document = backup.smbPassword?.let { JsonObject(fields + ("smbPassword" to JsonPrimitive(it))) } ?: fields
        return json.encodeToString(document).also {
            require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Backup too large" }
        }
    }

    fun read(input: InputStream): LauncherConfig = readDocument(input).config

    internal fun readDocument(input: InputStream): BackupDocument {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            require(output.size() + count <= MAX_BYTES) { "Backup too large" }
            output.write(buffer, 0, count)
        }
        return decodeDocument(output.toString("UTF-8"))
    }

    fun decode(text: String): LauncherConfig = decodeDocument(text).config

    internal fun decodeDocument(text: String): BackupDocument {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Backup too large" }
        // Reject deeply nested/unrelated data before it reaches the serializer or launcher UI.
        var depth = 0
        var quoted = false
        var escaped = false
        text.forEach { char ->
            if (quoted) {
                if (escaped) escaped = false else if (char == '\\') escaped = true else if (char == '"') quoted = false
            } else when (char) {
                '"' -> quoted = true
                '{', '[' -> { depth++; require(depth <= 16) { "Backup too deeply nested" } }
                '}', ']' -> depth--
            }
        }
        val fields = json.parseToJsonElement(text).jsonObject
        require("categories" in fields) { "Not a Couchy backup" }
        val config = json.decodeFromJsonElement(LauncherConfig.serializer(), fields).also { config ->
            require(config.categories.isNotEmpty() && config.categories.size <= 128)
            require(config.categories.map { it.id }.distinct().size == config.categories.size)
            require(config.categories.all {
                it.id.isNotBlank() && it.name.isNotBlank() &&
                    (it.iconName == null || it.iconName.length in 1..128)
            })
            require(config.labelOverrides.all { (pkg, label) -> pkg.isNotBlank() && label.isNotBlank() && label.length <= 256 })
            require(config.recommendedAppsUrl.isEmpty() || isRecommendedAppsUrl(config.recommendedAppsUrl))
            require(!config.recommendedAppsEnabled || config.recommendedAppsUrl.isNotEmpty())
            require(config.appContentPreviewTmdbCredential.isEmpty() ||
                validTmdbCredential(config.appContentPreviewTmdbCredential))
            require(config.appContentPreviewSubtitleLanguage in LANGUAGES)
            require(!config.appContentPreviewFallback || config.appContentPreviewTmdbCredential.isNotEmpty())
            require(config.smbSetup?.isStorable() != false)
            require(config.homeAssistant.server.isEmpty() || homeAssistantUrl(config.homeAssistant.server) != null)
            require((!config.homeAssistant.enabled && config.homeAssistant.wasPaired != true) || config.homeAssistant.server.isNotEmpty())
            // Upgrades may preserve a pinned scene in addition to the original favorites.
            require(config.homeAssistant.cameraWorkflow.isValid())
            val favorites = config.homeAssistant.favorites
            require(favorites.size <= MAX_HOME_FAVORITES + MAX_WIDGET_ROWS * MAX_WIDGET_COLUMNS &&
                favorites.count { !isHomeScene(it) } <= MAX_HOME_FAVORITES &&
                favorites.all(::supportedHomeEntity))
            require(config.widgets.slots.all { (slot, spec) ->
                slot in 0 until MAX_WIDGET_ROWS * MAX_WIDGET_COLUMNS && spec.target.length <= 2048 &&
                    (spec.kind != WidgetKind.HomeScene || spec.scene?.isValid() == true) &&
                    (spec.homeDevices == null || (spec.kind == WidgetKind.SmartHome && spec.homeDevices.isValid())) &&
                    (if (spec.kind == WidgetKind.HomeCamera) spec.camera?.isValid() == true else spec.camera == null)
            })
            require(config.weatherLat.isFinite() && config.weatherLon.isFinite())
        }
        val password = fields["smbPassword"]?.takeUnless { it is JsonNull }?.let {
            require(it is JsonPrimitive && it.isString && config.smbSetup?.isValid() == true) {
                "Invalid SMB credentials in backup"
            }
            it.content
        }
        return BackupDocument(config.withUnifiedSceneWidgets(), password)
    }
}
