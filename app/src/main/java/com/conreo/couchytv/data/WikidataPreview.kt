package com.conreo.couchytv.data

import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit

private val entityId = Regex("Q[1-9][0-9]{0,12}")
private val languageCode = Regex("[a-z]{2,3}")
private val datedYear = Regex("^\\+([0-9]{4})-")
private val layoutMarks = Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]")
private val hebrewPoints = Regex("[\u0591-\u05BD\u05BF\u05C1\u05C2\u05C4\u05C5\u05C7]")
private val titleSpacing = Regex("\\s+")

private val filmClasses = setOf("Q11424", "Q202866", "Q93204") // Film, animated film, documentary film.
private val seriesClasses = setOf("Q5398426", "Q1259759", "Q526877") // TV series, miniseries, web series.

internal fun wikidataSearchLanguage(title: String, localeLanguage: String): String =
    if (title.any { it in '\u05D0'..'\u05EA' }) "he"
    else localeLanguage.lowercase(Locale.ROOT).takeIf(languageCode::matches) ?: "en"

private fun normalizedTitle(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replace(layoutMarks, "").replace(hebrewPoints, "")
        .trim().replace(titleSpacing, " ").lowercase(Locale.ROOT)

/** Resolves preview identifiers and finds eligible Commons artwork for verified matches. */
internal object WikidataPreview {
    private val base = "https://www.wikidata.org/w/api.php".toHttpUrl()
    private val commons = "https://commons.wikimedia.org/w/api.php".toHttpUrl()
    private val client = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = 2 })
        .followRedirects(false)
        .callTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun findImdbId(title: String, year: Int?, film: Boolean, language: String): String? =
        withTimeoutOrNull(5_000L) {
            val search = request(
                "action" to "wbsearchentities", "search" to title, "language" to language,
                "strictlanguage" to "1", "type" to "item", "limit" to "6",
            )
            val name = normalizedTitle(title)
            val ids = search?.items("search").orEmpty().filter { result ->
                val matched = (result["match"] as? JsonObject)?.string("text")
                listOfNotNull(matched, result.string("label")).any { normalizedTitle(it) == name }
            }.mapNotNull { it.string("id")?.takeIf(entityId::matches) }.distinct()
            if (ids.isEmpty()) return@withTimeoutOrNull null
            val response = request(
                "action" to "wbgetentities", "ids" to ids.joinToString("|"),
                "props" to "labels|aliases|claims", "languages" to language,
            )
            matchWikidataImdbId(response, ids, title, year, film, language)
        }

    suspend fun findImdbIdByTmdb(id: Int, film: Boolean): String? = withTimeoutOrNull(5_000L) {
        val property = tmdbIdProperty(film)
        val search = request(
            "action" to "query", "list" to "search", "srsearch" to "haswbstatement:$property=$id",
            "srnamespace" to "0", "srlimit" to "6",
        )
        val query = search?.get("query") as? JsonObject
        val ids = query?.items("search").orEmpty().mapNotNull {
            it.string("title")?.takeIf(entityId::matches)
        }.distinct()
        if (ids.isEmpty()) return@withTimeoutOrNull null
        val response = request("action" to "wbgetentities", "ids" to ids.joinToString("|"), "props" to "claims")
        matchWikidataTmdbImdbId(response, ids, id, film)
    }

    private data class Backdrops(val links: List<String>, val expires: Long)
    private val backdropCache = LruCache<Pair<String, Boolean>, Backdrops>(48)
    private var cacheRevision = 0L

    fun clearArtworkCache() = synchronized(backdropCache) {
        backdropCache.evictAll()
        cacheRevision++
    }

    suspend fun backdropUrls(imdbId: String, film: Boolean): List<String> {
        val key = imdbId to film
        val revision = synchronized(backdropCache) {
            backdropCache.get(key)?.takeIf { SystemClock.elapsedRealtime() < it.expires }?.let { return it.links }
            cacheRevision
        }
        val links = findBackdropUrls(imdbId, film).orEmpty()
        synchronized(backdropCache) {
            if (revision == cacheRevision) {
                val ttl = if (links.isEmpty()) 60_000L else 600_000L
                backdropCache.put(key, Backdrops(links, SystemClock.elapsedRealtime() + ttl))
            }
        }
        return links
    }

    private suspend fun findBackdropUrls(imdbId: String, film: Boolean): List<String>? = withTimeoutOrNull(6_000L) {
        if (!catalogId.matches(imdbId)) return@withTimeoutOrNull emptyList()
        val search = request(
            "action" to "query", "list" to "search", "srsearch" to "haswbstatement:P345=$imdbId",
            "srnamespace" to "0", "srlimit" to "6",
        )
        val ids = (search?.get("query") as? JsonObject)?.items("search").orEmpty()
            .mapNotNull { it.string("title")?.takeIf(entityId::matches) }.distinct()
        if (ids.isEmpty()) return@withTimeoutOrNull emptyList()
        val response = request("action" to "wbgetentities", "ids" to ids.joinToString("|"), "props" to "claims")
        val images = wikidataBackdropFiles(response, ids, imdbId, film)
        if (images.isEmpty()) return@withTimeoutOrNull emptyList()
        val url = commons.newBuilder()
            .addQueryParameter("format", "json").addQueryParameter("formatversion", "2")
            .addQueryParameter("action", "query").addQueryParameter("prop", "imageinfo")
            .addQueryParameter("iiprop", "url|size|extmetadata")
            .addQueryParameter("iiurlwidth", "1920")
            .addQueryParameter("titles", images.joinToString("|") { "File:$it" })
            .build()
        commonsPreviewBackdrops(request(url))
    }

    private suspend fun request(vararg parameters: Pair<String, String>): JsonObject? {
        val url = base.newBuilder().addQueryParameter("format", "json")
        parameters.forEach { (key, value) -> url.addQueryParameter(key, value) }
        return request(url.build())
    }

    private suspend fun request(url: HttpUrl): JsonObject? =
        readPreviewJson(client.newCall(Request.Builder().url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "CouchyLauncher/1.0 (https://github.com/dikodahan/couchy-launcher)")
            .build()))
}

internal fun wikidataBackdropFiles(
    response: JsonObject?, ids: List<String>, imdbId: String, film: Boolean,
): List<String> {
    val entities = response?.get("entities") as? JsonObject ?: return emptyList()
    val classes = if (film) filmClasses else seriesClasses
    val claims = ids.mapNotNull { (entities[it] as? JsonObject)?.get("claims") as? JsonObject }
        .singleOrNull { entry ->
            imdbId in entry.imdbIds() &&
                entry.valuesFor("P31").any { (it as? JsonObject)?.string("id") in classes }
        } ?: return emptyList()
    return claims.valuesFor("P18").mapNotNull { (it as? JsonPrimitive)?.content }
        .filter { it.length in 1..240 && '|' !in it && it.none(Char::isISOControl) &&
            it.substringAfterLast('.').lowercase(Locale.ROOT) in setOf("jpg", "jpeg", "png", "webp") }
        .distinct().take(2)
}

internal fun commonsPreviewBackdrops(response: JsonObject?): List<String> =
    (response?.get("query") as? JsonObject)?.items("pages").orEmpty().mapNotNull { page ->
        val image = page.items("imageinfo").firstOrNull() ?: return@mapNotNull null
        val metadata = image["extmetadata"] as? JsonObject ?: return@mapNotNull null
        val license = (metadata["LicenseShortName"] as? JsonObject)?.string("value")
        // The carousel has no attribution surface.
        if (license !in setOf("Public domain", "CC0", "CC0 1.0")) return@mapNotNull null
        val width = (image["width"] as? JsonPrimitive)?.intOrNull ?: 0
        val height = (image["height"] as? JsonPrimitive)?.intOrNull ?: 0
        if (width < 1920 || height < 1080 || width <= height) return@mapNotNull null
        val link = image.string("thumburl") ?: image.string("url") ?: return@mapNotNull null
        val uri = runCatching { java.net.URI(link) }.getOrNull() ?: return@mapNotNull null
        link.takeIf { uri.scheme == "https" && uri.host == "upload.wikimedia.org" && uri.userInfo == null &&
            uri.port in listOf(-1, 443) && uri.rawPath.orEmpty().startsWith("/wikipedia/commons/") }
    }.distinct()

private fun tmdbIdProperty(film: Boolean): String = if (film) "P4947" else "P4983"

internal fun matchWikidataTmdbImdbId(
    response: JsonObject?, ids: List<String>, tmdbId: Int, film: Boolean,
): String? {
    val entities = response?.get("entities") as? JsonObject ?: return null
    val mediaClasses = if (film) filmClasses else seriesClasses
    return ids.mapNotNull { (entities[it] as? JsonObject)?.get("claims") as? JsonObject }
        .filter { claims ->
            claims.valuesFor("P31").any { (it as? JsonObject)?.string("id") in mediaClasses } &&
                claims.valuesFor(tmdbIdProperty(film)).any { (it as? JsonPrimitive)?.content == tmdbId.toString() }
        }
        .flatMap { it.imdbIds() }
        .distinct()
        .singleOrNull()
}

internal fun matchWikidataImdbId(
    response: JsonObject?, ids: List<String>, title: String, year: Int?, film: Boolean, language: String,
): String? {
    val entities = response?.get("entities") as? JsonObject ?: return null
    val name = normalizedTitle(title).takeIf(String::isNotEmpty) ?: return null
    val mediaClasses = if (film) filmClasses else seriesClasses
    val dateProperties = if (film) listOf("P577") else listOf("P580", "P577", "P571")
    return ids.mapNotNull { entities[it] as? JsonObject }.flatMap { entity ->
        val claims = entity["claims"] as? JsonObject ?: return@flatMap emptyList()
        if (claims.valuesFor("P31").none { (it as? JsonObject)?.string("id") in mediaClasses }) {
            return@flatMap emptyList()
        }
        val label = ((entity["labels"] as? JsonObject)?.get(language) as? JsonObject)?.string("value")
        val aliases = (entity["aliases"] as? JsonObject)?.items(language).orEmpty().mapNotNull { it.string("value") }
        val titles = claims.valuesFor("P1476").mapNotNull { (it as? JsonObject)?.string("text") }
        if ((listOfNotNull(label) + aliases + titles).none { normalizedTitle(it) == name }) {
            return@flatMap emptyList()
        }
        val dates = dateProperties.flatMap(claims::valuesFor)
        if (year != null && dates.none { date ->
                val time = date as? JsonObject ?: return@none false
                val precision = (time["precision"] as? JsonPrimitive)?.intOrNull ?: return@none false
                precision >= 9 && datedYear.find(time.string("time").orEmpty())
                    ?.groupValues?.get(1)?.toIntOrNull() == year
            }) return@flatMap emptyList()
        claims.imdbIds()
    }.distinct().singleOrNull()
}

private fun JsonObject.imdbIds(): List<String> =
    valuesFor("P345").mapNotNull { (it as? JsonPrimitive)?.content?.takeIf(catalogId::matches) }

private fun JsonObject.valuesFor(property: String): List<JsonElement> =
    items(property).filter { it.string("rank") != "deprecated" }.mapNotNull { claim ->
        val snak = claim["mainsnak"] as? JsonObject
        (snak?.get("datavalue") as? JsonObject)?.get("value")
    }
