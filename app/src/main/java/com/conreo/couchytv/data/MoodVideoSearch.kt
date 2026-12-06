package com.conreo.couchytv.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val MAX_SEARCH_PAGE_BYTES = 4L * 1024 * 1024
private const val MOOD_RESULTS = 5
internal const val MAX_MOOD_QUERY_LENGTH = 120
private val searchDataMarker = Regex("""(?:var\s+ytInitialData|window\["ytInitialData"\])\s*=\s*""")

/** Reads public search results. Playback still uses the official YouTube embed. */
internal object MoodVideoSearch {
    private val base = "https://www.youtube.com/".toHttpUrl()
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun search(input: String): List<String> {
        val query = input.trim().take(MAX_MOOD_QUERY_LENGTH)
        if (query.isEmpty()) return emptyList()
        val searchUrl = base.newBuilder().addPathSegment("results")
            .addQueryParameter("search_query", query).addQueryParameter("hl", "en").build()
        val request = Request.Builder().url(searchUrl)
            // Use the public desktop result layout recognized by the parser.
            .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
            .build()
        val page = readMoodSearchPage(client.newCall(request)) ?: throw IOException("Mood search unavailable")
        val ids = moodVideoCandidates(page) ?: throw IOException("Mood search response unavailable")
        val accepted = mutableListOf<String>()
        for (batch in ids.take(15).chunked(MOOD_RESULTS)) {
            val checked = coroutineScope {
                batch.map { id -> async { id.takeIf { isEmbeddable(it) } } }.awaitAll()
            }
            accepted += checked.filterNotNull().take(MOOD_RESULTS - accepted.size)
            if (accepted.size == MOOD_RESULTS) break
        }
        return accepted
    }

    private suspend fun isEmbeddable(id: String): Boolean {
        val video = base.newBuilder().addPathSegment("watch").addQueryParameter("v", id).build()
        val lookup = base.newBuilder().addPathSegment("oembed")
            .addQueryParameter("url", video.toString()).addQueryParameter("format", "json").build()
        return readPreviewJson(client.newCall(Request.Builder().url(lookup).build()))
            ?.string("type") == "video"
    }
}

private suspend fun readMoodSearchPage(call: Call): String? = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = continuation.resume(null)

        override fun onResponse(call: Call, response: Response) {
            val html = response.use {
                try {
                    val source = it.body?.source()
                    if (it.isSuccessful && source != null && !source.request(MAX_SEARCH_PAGE_BYTES + 1)) source.readUtf8()
                    else null
                } catch (_: IOException) {
                    null
                }
            }
            continuation.resume(html)
        }
    })
}

private fun JsonObject.child(key: String): JsonObject? = get(key) as? JsonObject

internal fun moodVideoCandidates(html: String): List<String>? {
    val start = searchDataMarker.find(html)?.range?.last?.plus(1) ?: return null
    val payload = embeddedSearchData(html, start) ?: return null
    val search = runCatching { Json.parseToJsonElement(payload) as? JsonObject }.getOrNull()
        ?.child("contents")?.child("twoColumnSearchResultsRenderer")?.child("primaryContents")
        ?.child("sectionListRenderer") ?: return null

    fun videos(value: JsonElement): Sequence<JsonObject> = when (value) {
        is JsonObject -> value.child("videoRenderer")?.let { sequenceOf(it) }
            ?: (value["itemSectionRenderer"] as? JsonObject)?.get("contents")?.let(::videos)
            ?: emptySequence()
        is JsonArray -> value.asSequence().flatMap(::videos)
        else -> emptySequence()
    }

    return search["contents"]?.let(::videos).orEmpty().mapNotNull { video ->
        val id = video.string("videoId")?.takeIf(youtubeIdPattern::matches) ?: return@mapNotNull null
        // Live streams and Shorts use other renderers or omit a regular duration.
        val duration = video.child("lengthText")?.string("simpleText") ?: return@mapNotNull null
        val seconds = duration.split(':').fold(0L) { sum, segment ->
            sum * 60 + (segment.toIntOrNull() ?: return@mapNotNull null)
        }
        id to seconds
    }.distinctBy { it.first }
        .sortedByDescending { (_, seconds) -> seconds >= 20 * 60 }
        .map { it.first }.toList()
}

private fun embeddedSearchData(html: String, start: Int): String? {
    if (html.getOrNull(start) != '{') return null
    var depth = 0
    var quoted = false
    var escaped = false
    for (index in start until html.length) {
        val character = html[index]
        if (quoted) {
            when {
                escaped -> escaped = false
                character == '\\' -> escaped = true
                character == '"' -> quoted = false
            }
        } else when (character) {
            '"' -> quoted = true
            '{' -> depth++
            '}' -> if (--depth == 0) return html.substring(start, index + 1)
        }
    }
    return null
}
