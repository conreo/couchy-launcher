package com.conreo.couchytv.data

import android.os.SystemClock
import android.util.LruCache
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

internal data class PreviewArtworkLinks(val backdrop: String, val logo: String?)
internal data class CinemetaPreview(val artwork: PreviewArtworkLinks?, val trailers: List<String>)
internal data class CinemetaMatch(val imdbId: String, val preview: CinemetaPreview?)

internal fun TrailerLookup.withCinemetaMatch(match: CinemetaMatch?): TrailerLookup =
    if (imdbId == null && match != null) copy(imdbId = match.imdbId) else this

internal val catalogId = Regex("tt[0-9]{7,12}")
private val metaHubImageHosts = setOf("images.metahub.space", "live.metahub.space")
private val mediumBackdrop = Regex("/background/medium/(tt[0-9]{7,12})/img")

/** Cinemeta is used only while a preview needs metadata, never to fetch playback streams. */
internal object Cinemeta {
    private val base = "https://v3-cinemeta.strem.io/".toHttpUrl()
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(5, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            val response = chain.proceed(request)
            val target = cinemetaRedirect(request.url, response.code, response.header("Location"))
            if (target == null) {
                response
            } else {
                response.close()
                chain.proceed(request.newBuilder().url(target).build())
            }
        }
        .build()
    private data class Key(
        val film: Boolean, val imdbId: String?, val tmdbId: Int?, val title: String?, val year: Int?, val language: String?,
    )
    private data class Cached(val match: CinemetaMatch?, val expiresAt: Long)
    private val results = LruCache<Key, Cached>(48)

    private var cacheRevision = 0L

    fun clearCache() = synchronized(results) {
        results.evictAll()
        cacheRevision += 1
    }

    suspend fun lookup(lookup: TrailerLookup, language: String): CinemetaMatch? {
        val id = lookup.imdbId?.takeIf(catalogId::matches)
        val title = lookup.title?.takeIf { id == null }
        val tmdbId = lookup.tmdbId?.takeIf { id == null }
        if (id == null && tmdbId == null && title == null) return null
        val searchLanguage = title?.let { wikidataSearchLanguage(it, language) }
        val key = Key(lookup.film, id, tmdbId, title, lookup.year.takeIf { title != null }, searchLanguage)
        val revisionAtLookup = synchronized(results) {
            results.get(key)?.takeIf { SystemClock.elapsedRealtime() < it.expiresAt }?.let { return it.match }
            cacheRevision
        }
        val type = if (lookup.film) "movie" else "series"
        val resolved = id ?: tmdbId?.let { WikidataPreview.findImdbIdByTmdb(it, lookup.film) } ?: title?.let { name ->
            val year = lookup.year
            val url = base.newBuilder().addPathSegment("catalog").addPathSegment(type)
                .addPathSegment("top").addPathSegment("search=$name.json").build()
            val catalogMatch = matchCinemetaId(request(url), name, year, type)
            val wikidataMatch = if (catalogMatch == null || year == null) {
                WikidataPreview.findImdbId(name, year, lookup.film, searchLanguage ?: "en")
            } else null
            resolvePreviewTitleId(catalogMatch, wikidataMatch, year)
        }
        // Keep the ID even if Cinemeta has no assets, so TMDB can look up the same work.
        val match = resolved?.let {
            val url = base.newBuilder().addPathSegment("meta").addPathSegment(type)
                .addPathSegment("$it.json").build()
            val meta = request(url)?.get("meta") as? JsonObject
            CinemetaMatch(it, cinemetaPreview(meta, it, type))
        }
        val ttl = if (match?.preview == null) 60_000L else 600_000L
        synchronized(results) {
            if (revisionAtLookup == cacheRevision) {
                results.put(key, Cached(match, SystemClock.elapsedRealtime() + ttl))
            }
        }
        return match
    }

    private suspend fun request(url: HttpUrl): JsonObject? =
        readPreviewJson(client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()))
}

internal fun cinemetaRedirect(original: HttpUrl, status: Int, location: String?): HttpUrl? {
    if (status !in 301..302 && status !in 307..308) return null
    val target = location?.let(original::resolve) ?: return null
    return target.takeIf {
        original.isHttps && original.host == "v3-cinemeta.strem.io" && original.port == 443 &&
            it.isHttps && it.host == "cinemeta-live.strem.io" && it.port == 443 &&
            it.username.isEmpty() && it.password.isEmpty() &&
            it.encodedPath == original.encodedPath && it.encodedQuery == original.encodedQuery
    }
}

// A title without a year can identify unrelated works. Require both catalogs to agree.
internal fun resolvePreviewTitleId(cinemeta: String?, wikidata: String?, year: Int?): String? =
    if (year == null) cinemeta?.takeIf { it == wikidata } else cinemeta ?: wikidata

internal fun matchCinemetaId(response: JsonObject?, title: String, year: Int?, type: String): String? =
    response?.items("metas").orEmpty().filter { item ->
        item.string("type") == type && item.string("name").equals(title, ignoreCase = true) &&
            (year == null || (item.string("releaseInfo") ?: item.string("year"))?.take(4)?.toIntOrNull() == year)
    }.mapNotNull { it.string("id")?.takeIf(catalogId::matches) }.distinct().singleOrNull()

internal fun cinemetaPreview(meta: JsonObject?, id: String, type: String): CinemetaPreview? {
    if (meta == null || meta.string("id") != id || meta.string("type") != type) return null
    val art = meta.string("background")?.takeIf(::catalogArtworkUrl)?.let { backdrop ->
        PreviewArtworkLinks(backdrop, meta.string("logo")?.takeIf(::catalogArtworkUrl))
    }
    val trailers = (meta.items("trailers").filter { it.string("type").equals("Trailer", ignoreCase = true) }
        .mapNotNull { it.string("source") } + meta.items("trailerStreams").mapNotNull { it.string("ytId") })
        .filter(youtubeIdPattern::matches).distinct().take(2)
    return CinemetaPreview(art, trailers)
}

private fun catalogArtworkUrl(value: String): Boolean {
    val url = runCatching { URI(value) }.getOrNull() ?: return false
    return url.scheme == "https" && (url.host in metaHubImageHosts || url.host == "image.tmdb.org") &&
        url.userInfo == null && (url.port == -1 || url.port == 443)
}


/** MetaHub's large variant may expose a higher-resolution copy of the same backdrop. */
internal fun cinemetaLargeBackdrop(link: String): String? {
    val url = runCatching { URI(link) }.getOrNull() ?: return null
    if (url.host !in metaHubImageHosts || !catalogArtworkUrl(link)) return null
    val id = mediumBackdrop.matchEntire(url.rawPath.orEmpty())?.groupValues?.get(1) ?: return null
    return "https://${url.host}/background/large/$id/img"
}
