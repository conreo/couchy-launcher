package com.conreo.couchytv.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.OffsetDateTime
import java.io.IOException
import okio.BufferedSource

internal val CAMERA_PREVIEW_SIZES = listOf(20, 30, 40, 50, 100)
private val triggerEntityPattern = Regex("(event|binary_sensor)\\.[a-z0-9_]{1,200}")

internal fun isCameraTriggerEntity(id: String): Boolean = triggerEntityPattern.matches(id)

private fun String.validEventType(): Boolean =
    isNotBlank() && length <= 120 && none(Char::isISOControl)

@Serializable
data class HomeCameraWorkflow(
    val triggerEntity: String = "",
    val triggerType: String = "",
    val cameraEntity: String = "",
    val sizePercent: Int = 30,
) {
    internal fun isValid(): Boolean =
        (triggerEntity.isEmpty() || isCameraTriggerEntity(triggerEntity)) &&
            (triggerType.isEmpty() || triggerEntity.isNotEmpty() && triggerType.validEventType()) &&
            (cameraEntity.isEmpty() || isHomeCamera(cameraEntity)) &&
            sizePercent in CAMERA_PREVIEW_SIZES

    internal fun isReady(favorites: Set<String>): Boolean =
        isValid() && triggerType.isNotEmpty() && triggerEntity in favorites && cameraEntity in favorites
}

internal fun HomeEntity.cameraTriggerTypes(): List<String> = when (domain) {
    "event" -> (attributes["event_types"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::validEventType) }
        .distinct()
    "binary_sensor" -> listOf("on", "off")
    else -> emptyList()
}

internal fun HomeEntity.cameraTriggerType(previousState: String): String? {
    if (state == previousState) return null
    return when (domain) {
        "event" -> {
            val timestamp = runCatching { OffsetDateTime.parse(state) }.getOrNull() ?: return null
            val previous = runCatching { OffsetDateTime.parse(previousState) }.getOrNull()
            if (previous != null && !timestamp.isAfter(previous)) return null
            (attributes["event_type"] as? JsonPrimitive)?.contentOrNull
        }
        "binary_sensor" -> state.takeIf { previousState in listOf("on", "off") && it in listOf("on", "off") }
        else -> null
    }
}

/** Home Assistant prefixes each frame in its camera proxy with multipart headers. */
internal fun readHomeCameraPart(source: BufferedSource): ByteArray? {
    var boundary = source.readUtf8LineStrict(1024)
    if (boundary.isEmpty() && !source.exhausted()) boundary = source.readUtf8LineStrict(1024)
    if (!boundary.startsWith("--")) throw IOException("Invalid Home Assistant camera boundary")
    if (boundary.endsWith("--")) return null
    var length: Long? = null
    repeat(16) {
        val header = source.readUtf8LineStrict(1024)
        if (header.isEmpty()) {
            val count = length?.takeIf { it in 1..8L * 1024 * 1024 }
                ?: throw IOException("Missing or oversized Home Assistant camera frame")
            return source.readByteArray(count)
        }
        if (header.substringBefore(':').equals("Content-Length", ignoreCase = true)) {
            length = header.substringAfter(':').trim().toLongOrNull()
        }
    }
    throw IOException("Too many Home Assistant camera frame headers")
}
