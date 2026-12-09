package com.conreo.couchytv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TopShelfArtworkTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun refreshKeepsSevenExistingFilesAndRemovesOnlyThreeStaleOnes() {
        val app = temporary.newFolder("app")
        val other = temporary.newFolder("other")
        (1..10).forEach { app.resolve("$it.webp").writeText("existing $it") }
        other.resolve("1.webp").writeText("other app")
        val current = (4..13).map(Int::toString).toSet()
        retainTopShelfFiles(app, current)
        assertEquals((4..10).map { "$it.webp" }.toSet(), app.list().orEmpty().toSet())
        assertEquals("existing 4", app.resolve("4.webp").readText())
        (11..13).forEach { app.resolve("$it.webp").writeText("new $it") }
        assertEquals(current, app.list().orEmpty().map { it.substringBefore('.') }.toSet())
        assertEquals("other app", other.resolve("1.webp").readText())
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
