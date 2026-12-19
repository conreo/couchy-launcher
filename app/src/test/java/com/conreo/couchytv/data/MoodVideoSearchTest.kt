package com.conreo.couchytv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoodVideoSearchTest {
    @Test
    fun prefersLongVideosWithinThePrimaryResultsAndDeduplicates() {
        val html = """
            <script>var ytInitialData = {
              "contents":{"twoColumnSearchResultsRenderer":{
                "primaryContents":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[
                  {"videoRenderer":{"videoId":"12345678901","lengthText":{"simpleText":"2:00"},"title":"Close } quote \""}},
                  {"videoRenderer":{"videoId":"12345678902","lengthText":{"simpleText":"40:00"}}},
                  {"videoRenderer":{"videoId":"12345678901","lengthText":{"simpleText":"2:00"}}},
                  {"videoRenderer":{"videoId":"12345678903","lengthText":{"simpleText":"1:20:00"}}},
                  {"videoRenderer":{"videoId":"12345678904"}},
                  {"videoRenderer":{"videoId":"bad","lengthText":{"simpleText":"20:00"}}},
                  {"adRenderer":{"videoRenderer":{"videoId":"12345678905","lengthText":{"simpleText":"20:00"}}}}
                ]}}]}},
                "secondaryContents":{"videoRenderer":{"videoId":"12345678906","lengthText":{"simpleText":"20:00"}}}
              }}
            };</script>
        """.trimIndent()

        assertEquals(listOf("12345678902", "12345678903", "12345678901"), moodVideoCandidates(html))
    }

    @Test
    fun distinguishesNoVideosFromAnUnavailableResultPage() {
        assertEquals(
            emptyList<String>(),
            moodVideoCandidates("""<script>window["ytInitialData"] = {"contents":{"twoColumnSearchResultsRenderer":
                {"primaryContents":{"sectionListRenderer":{"contents":[]}}}}};</script>"""),
        )
        assertNull(moodVideoCandidates("<html>Before you continue to YouTube</html>"))
        assertNull(moodVideoCandidates("<script>var ytInitialData = {"))
    }
}
