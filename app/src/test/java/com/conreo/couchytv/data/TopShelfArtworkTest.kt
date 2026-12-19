package com.conreo.couchytv.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopShelfArtworkTest {
    @Test fun commonsBackdropsRequireAFullHdLandscapeAndEligibleLicense() {
        val eligible = "https://upload.wikimedia.org/wikipedia/commons/a/ab/eligible.jpg"
        fun page(url: String, width: Int = 1920, height: Int = 1080, license: String = "CC0 1.0") =
            """{"imageinfo":[{"url":"$url","width":$width,"height":$height,
                "extmetadata":{"LicenseShortName":{"value":"$license"}}}]}"""
        val pages = listOf(
            page(eligible),
            page("https://upload.wikimedia.org/wikipedia/commons/a/ab/small.jpg", height = 720),
            page("https://upload.wikimedia.org/wikipedia/commons/a/ab/portrait.jpg", width = 2000, height = 3000),
            page("https://upload.wikimedia.org/wikipedia/commons/a/ab/licensed.jpg", license = "CC BY-SA 4.0"),
            page("https://upload.wikimedia.org.example.net/wikipedia/commons/other.jpg"),
        )
        val response = Json.parseToJsonElement("""{"query":{"pages":[${pages.joinToString(",")}]}}""").jsonObject
        assertEquals(listOf(eligible), commonsPreviewBackdrops(response))
    }

    @Test fun upgradesTheExactPublicTmdbAsset() {
        assertEquals("https://image.tmdb.org/t/p/w1280/abCD_123.jpg",
            tmdbArtworkVariant("https://image.tmdb.org/t/p/w500/abCD_123.jpg", "w1280"))
        assertEquals("https://image.tmdb.org/t/p/original/abCD_123.jpg",
            tmdbArtworkVariant("https://image.tmdb.org/t/p/w1280/abCD_123.jpg", "original"))
    }

    @Test fun leavesFullSizeAndUnrelatedUrlsAlone() {
        val excluded = listOf(
            "https://image.tmdb.org/t/p/w1280/image.jpg",
            "https://image.tmdb.org/t/p/original/image.jpg",
            "https://image.tmdb.org.example.net/t/p/w500/image.jpg",
            "https://user@image.tmdb.org/t/p/w500/image.jpg",
            "http://image.tmdb.org/t/p/w500/image.jpg",
            "https://image.tmdb.org:8443/t/p/w500/image.jpg",
        )
        excluded.forEach { assertNull(it, tmdbArtworkVariant(it, "w1280")) }
    }
}
