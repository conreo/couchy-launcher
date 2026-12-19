package com.conreo.couchytv.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WikidataPreviewTest {
    private fun entity(type: String, year: Int, id: String, dateProperty: String, precision: Int = 9) = """{
        "aliases":{"he":[{"language":"he","value":"הערת שוליים"}]},
        "claims":{
            "P31":[{"mainsnak":{"datavalue":{"value":{"id":"$type"}}}}],
            "$dateProperty":[{"mainsnak":{"datavalue":{"value":{"time":"+$year-00-00T00:00:00Z","precision":$precision}}}}],
            "P345":[
                {"rank":"deprecated","mainsnak":{"datavalue":{"value":"tt9999999"}}},
                {"mainsnak":{"datavalue":{"value":"$id"}}}
            ]
        }
    }"""

    private fun response(vararg entities: Pair<String, String>) =
        Json.parseToJsonElement(
            entities.joinToString(",", "{\"entities\":{", "}}") { (id, entry) -> "\"$id\":$entry" },
        ).jsonObject

    @Test fun matchesLocalizedAliasAndReleaseYear() {
        val sample = response("Q1" to entity("Q11424", 2011, "tt1445520", "P577"))
        assertEquals("he", wikidataSearchLanguage("הערת שוליים", "en"))
        assertEquals("fr", wikidataSearchLanguage("Intouchables", "FR"))
        assertEquals("tt1445520", matchWikidataImdbId(sample, listOf("Q1"), "\u200Fהֶעָרַת שוליים", 2011, true, "he"))
        assertNull(matchWikidataImdbId(sample, listOf("Q1"), "שם שונה", 2011, true, "he"))
        assertNull(matchWikidataImdbId(sample, listOf("Q1"), "הערת שוליים", 2008, true, "he"))
        assertNull(matchWikidataImdbId(sample, listOf("Q1"), "הערת שוליים", 2011, false, "he"))
    }

    @Test fun acceptsSeriesStartDatesAndRejectsAmbiguityAndImpreciseYears() {
        val series = entity("Q5398426", 2015, "tt4565380", "P580")
        val vague = entity("Q5398426", 2015, "tt1000000", "P580", precision = 8)
        val second = entity("Q5398426", 2015, "tt1000001", "P580")
        assertEquals("tt4565380",
            matchWikidataImdbId(response("Q1" to series, "Q2" to vague), listOf("Q1", "Q2"), "הערת שוליים", 2015, false, "he"))
        assertNull(matchWikidataImdbId(response("Q1" to series, "Q2" to second),
            listOf("Q1", "Q2"), "הערת שוליים", 2015, false, "he"))
    }

    @Test fun resolvesAnExactTmdbFilmIdWithoutATitleOrReleaseYear() {
        fun film(id: String, imdb: String, tmdbRank: String = "normal") = """{
            "claims":{
                "P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q11424"}}}}],
                "P4947":[{"rank":"$tmdbRank","mainsnak":{"datavalue":{"value":"$id"}}}],
                "P345":[{"mainsnak":{"datavalue":{"value":"$imdb"}}}]
            }
        }"""
        val correct = film("1404400", "tt39149971")
        val wrong = film("1404401", "tt1000000")
        val deprecated = film("1404400", "tt1000001", "deprecated")
        val records = response("Q1" to correct, "Q2" to wrong, "Q3" to deprecated)
        assertEquals("tt39149971", matchWikidataTmdbImdbId(records, listOf("Q1", "Q2", "Q3"), 1404400, true))
        assertNull(matchWikidataTmdbImdbId(records, listOf("Q1"), 1404400, false))
        val conflicting = response("Q1" to correct, "Q2" to film("1404400", "tt1000000"))
        assertNull(matchWikidataTmdbImdbId(conflicting, listOf("Q1", "Q2"), 1404400, true))
    }

    @Test fun tmdbCanUseTheResolvedIdEvenWhenCinemetaHasNoPreview() = runBlocking {
        val lookup = TrailerLookup(film = true, tmdbId = null, imdbId = null, title = "הערת שוליים", year = 2011)
        val resolved = lookup.withCinemetaMatch(CinemetaMatch("tt1445520", preview = null))
        val paths = mutableListOf<String>()
        val trailers = matchYouTubeTrailers(resolved) { path, _ ->
            paths += path
            Json.parseToJsonElement(when (path) {
                "find/tt1445520" -> """{"movie_results":[{"id":1234}]}"""
                "movie/1234/videos" -> """{"results":[{"key":"pXJLYH_SDUA","site":"YouTube","type":"Trailer","official":true}]}"""
                else -> error("Unexpected TMDB route: $path")
            }).jsonObject
        }
        assertEquals(listOf("find/tt1445520", "movie/1234/videos"), paths)
        assertEquals(listOf("pXJLYH_SDUA"), trailers)
        val provided = lookup.copy(imdbId = "tt1000000", tmdbId = 128)
        assertEquals(provided, provided.withCinemetaMatch(CinemetaMatch("tt1445520", null)))
    }
}
