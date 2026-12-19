package com.conreo.couchytv.data

import okhttp3.HttpUrl.Companion.toHttpUrl

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class CinemetaTest {
    @Test fun confirmsTitleOnlyMatchesAcrossBothCatalogs() {
        val imdbId = "tt39149971"
        assertEquals(imdbId, resolvePreviewTitleId(imdbId, imdbId, year = null))
        assertNull(resolvePreviewTitleId(imdbId, null, year = null))
        assertNull(resolvePreviewTitleId(null, imdbId, year = null))
        assertNull(resolvePreviewTitleId(imdbId, "tt1000000", year = null))
        assertEquals(imdbId, resolvePreviewTitleId(null, imdbId, year = 2026))
    }

    @Test fun followsCinemetaMigrationForTheSameRequest() {
        val path = "/meta/series/tt43364795.json"
        val original = "https://v3-cinemeta.strem.io$path".toHttpUrl()
        val target = "https://cinemeta-live.strem.io$path"
        assertEquals(target, cinemetaRedirect(original, 307, target)?.toString())
        assertNull(cinemetaRedirect(original, 200, target))
        listOf(
            "https://example.com$path",
            "http://cinemeta-live.strem.io$path",
            "https://user@cinemeta-live.strem.io$path",
            "https://cinemeta-live.strem.io:8443$path",
            "https://cinemeta-live.strem.io/meta/series/tt0000000.json",
            "https://cinemeta-live.strem.io$path?extra=1",
        ).forEach { assertNull(cinemetaRedirect(original, 307, it)) }
        assertNull(cinemetaRedirect(target.toHttpUrl(), 307, target))
    }


    @Test fun requestsTheLargeVariantOnlyForRecognizedMetaHubBackdrops() {
        assertEquals("https://images.metahub.space/background/large/tt0000001/img",
            cinemetaLargeBackdrop("https://images.metahub.space/background/medium/tt0000001/img"))
        assertEquals("https://live.metahub.space/background/large/tt0000001/img",
            cinemetaLargeBackdrop("https://live.metahub.space/background/medium/tt0000001/img"))
        assertNull(cinemetaLargeBackdrop("https://images.metahub.space.example.org/background/medium/tt0000001/img"))
        assertNull(cinemetaLargeBackdrop("https://images.metahub.space/logo/medium/tt0000001/img"))
    }

    @Test fun titleSearchRequiresOneExactMatchForTypeAndYear() {
        val response = Json.parseToJsonElement("""{"metas":[
            {"id":"tt0000001","type":"movie","name":"Example","releaseInfo":"2010"},
            {"id":"tt0000002","type":"movie","name":"Example","releaseInfo":"2019"},
            {"id":"tt0000003","type":"series","name":"Example","releaseInfo":"2019–2020"},
            {"id":"tt0000004","type":"movie","name":"Example One","releaseInfo":"2019"}
        ]}""").jsonObject
        assertEquals("tt0000002", matchCinemetaId(response, "Example", 2019, "movie"))
        assertEquals("tt0000003", matchCinemetaId(response, "Example", 2019, "series"))
        assertNull(matchCinemetaId(response, "Example", 2001, "movie"))
    }

    @Test fun verifiesMetadataAndAcceptsOnlyRecognizedArtworkHostsAndYouTubeIds() {
        val response = Json.parseToJsonElement("""{
            "id":"tt0000001","type":"movie",
            "background":"https://images.metahub.space/background/medium/tt0000001/img",
            "logo":"https://images.metahub.space.example.org/logo.png",
            "trailerStreams":[{"ytId":"pXJLYH_SDUA"},{"ytId":"invalid"}]
        }""").jsonObject
        val lookup = requireNotNull(cinemetaPreview(response, "tt0000001", "movie"))
        assertNotNull(lookup.artwork)
        assertNull(lookup.artwork?.logo)
        assertEquals(listOf("pXJLYH_SDUA"), lookup.trailers)
        assertNull(cinemetaPreview(response, "tt0000002", "movie"))
    }

    @Test fun readsImdbIdFromNuvioEpisodeKey() {
        val lookup = trailerLookup("com.nuvio.tv", false, true, null, "Example", null, "tt0000001_s2e4")
        assertEquals("tt0000001", lookup?.imdbId)
    }
}
