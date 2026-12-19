package com.conreo.couchytv.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.OffsetDateTime
import java.io.IOException
import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8

internal val CAMERA_PREVIEW_SIZES = listOf(20, 30, 40, 50, 100)
private val triggerEntityPattern = Regex("(event|binary_sensor|light|switch)\\.[a-z0-9_]{1,200}")

private val cameraPowerStates = listOf("on", "off")

internal fun isCameraTriggerEntity(id: String): Boolean = triggerEntityPattern.matches(id)

private fun String.validEventType(): Boolean =
    isNotBlank() && length <= 120 && none(Char::isISOControl)

@Serializable
data class HomeCameraWorkflow(
    val triggerEntity: String = "",
    val triggerType: String = "",
    val cameraEntity: String = "",
    val sizePercent: Int = 30,
    val triggerDevice: String = "",
) {
    internal val selectedTriggerDevice get() = triggerDevice.ifEmpty { triggerEntity }

    internal fun selectTriggerDevice(id: String): HomeCameraWorkflow =
        if (id == selectedTriggerDevice) this else copy(triggerDevice = id, triggerEntity = "", triggerType = "")

    internal fun isValid(): Boolean =
        (triggerDevice.isEmpty() || supportedHomeEntity(triggerDevice)) &&
            (triggerEntity.isEmpty() || isCameraTriggerEntity(triggerEntity)) &&
            (triggerType.isEmpty() || triggerEntity.isNotEmpty() && triggerType.validEventType()) &&
            (cameraEntity.isEmpty() || isHomeCamera(cameraEntity)) &&
            sizePercent in CAMERA_PREVIEW_SIZES

    internal fun isReady(favorites: Set<String>): Boolean =
        isValid() && triggerType.isNotEmpty() && selectedTriggerDevice in favorites && cameraEntity in favorites
}

internal fun HomeEntity.cameraTriggerTypes(): List<String> = when (domain) {
    "event" -> (attributes["event_types"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::validEventType) }
        .distinct()
        .ifEmpty {
            listOfNotNull((attributes["event_type"] as? JsonPrimitive)?.contentOrNull?.takeIf(String::validEventType))
        }
    "binary_sensor", "light", "switch" -> cameraPowerStates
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
        "binary_sensor", "light", "switch" -> state.takeIf { previousState in cameraPowerStates && it in cameraPowerStates }
        else -> null
    }
}

private const val MAX_HOME_CAMERA_FRAME_BYTES = 8L * 1024 * 1024

/** Read one bounded part from Home Assistant's multipart camera response. */
internal fun readHomeCameraPart(source: BufferedSource): ByteArray? {
    var boundary = source.readUtf8LineStrict(1024)
    if (boundary.isEmpty() && !source.exhausted()) boundary = source.readUtf8LineStrict(1024)
    if (!boundary.startsWith("--")) throw IOException("Invalid Home Assistant camera boundary")
    if (boundary.endsWith("--")) return null
    var length: Long? = null
    repeat(16) {
        val header = source.readUtf8LineStrict(1024)
        if (header.isEmpty()) {
            return length?.let { source.readByteArray(it) } ?: readCameraPartToBoundary(source, boundary)
        }
        if (header.substringBefore(':').equals("Content-Length", ignoreCase = true)) {
            length = header.substringAfter(':').trim().toLongOrNull()
                ?.takeIf { it in 1..MAX_HOME_CAMERA_FRAME_BYTES }
                ?: throw IOException("Invalid Home Assistant camera frame length")
        }
    }
    throw IOException("Too many Home Assistant camera frame headers")
}

private fun readCameraPartToBoundary(source: BufferedSource, boundary: String): ByteArray {
    val nextPartCrLf = "$boundary\r\n".encodeUtf8()
    val nextPartLf = "$boundary\n".encodeUtf8()
    val closingPart = "$boundary--".encodeUtf8()
    var offset = 0L
    while (offset <= MAX_HOME_CAMERA_FRAME_BYTES) {
        val newline = source.indexOf('\n'.code.toByte(), offset, MAX_HOME_CAMERA_FRAME_BYTES + 2)
        if (newline < 0) break
        val markerOffset = newline + 1
        if (source.rangeEquals(markerOffset, nextPartCrLf) ||
            source.rangeEquals(markerOffset, nextPartLf) ||
            source.rangeEquals(markerOffset, closingPart)
        ) {
            val count = if (newline > 0 && source.buffer[newline - 1] == '\r'.code.toByte()) newline - 1 else newline
            if (count in 1..MAX_HOME_CAMERA_FRAME_BYTES) return source.readByteArray(count)
            break
        }
        offset = newline + 1
    }
    throw IOException("Missing or oversized Home Assistant camera frame")
}
