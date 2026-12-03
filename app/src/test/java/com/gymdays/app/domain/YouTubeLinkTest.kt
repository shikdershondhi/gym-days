package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeLinkTest {
    @Test fun unparseableStartIsIgnoredNotRejected() {
        for (start in listOf("1h2m3s", "")) {
            assertEquals(YouTubeLink("UFs6E3Ti1jg", null), YouTubeLinks.parse("https://youtu.be/UFs6E3Ti1jg?t=$start"))
        }
    }

    @Test fun parsesWatchWithStart() {
        assertEquals(YouTubeLink("UFs6E3Ti1jg", 569), YouTubeLinks.parse("https://www.youtube.com/watch?v=UFs6E3Ti1jg&t=569s"))
    }

    @Test fun parsesShortLink() {
        assertEquals(YouTubeLink("O2OxhEcpxmw", null), YouTubeLinks.parse("https://youtu.be/O2OxhEcpxmw?si=abc"))
    }

    @Test fun parsesShorts() {
        assertEquals(YouTubeLink("O2OxhEcpxmw", null), YouTubeLinks.parse("https://youtube.com/shorts/O2OxhEcpxmw"))
    }

    @Test fun parsesMobile() {
        assertEquals(YouTubeLink("O2OxhEcpxmw", null), YouTubeLinks.parse("https://m.youtube.com/watch?v=O2OxhEcpxmw"))
    }

    @Test fun parsesMinuteFormat() {
        assertEquals(YouTubeLink("O2OxhEcpxmw", 569), YouTubeLinks.parse("https://youtube.com/embed/O2OxhEcpxmw?t=9m29s"))
    }

    @Test fun rejectsHttp() {
        assertNull(YouTubeLinks.parse("http://youtu.be/O2OxhEcpxmw"))
    }

    @Test fun rejectsOtherHost() {
        assertNull(YouTubeLinks.parse("https://evil.com/watch?v=O2OxhEcpxmw"))
    }

    @Test fun rejectsLookalikeHost() {
        assertNull(YouTubeLinks.parse("https://youtube.com.evil.com/watch?v=O2OxhEcpxmw"))
    }

    @Test fun rejectsBadId() {
        assertNull(YouTubeLinks.parse("https://youtu.be/bad"))
    }

    @Test fun rejectsJavascriptScheme() {
        assertNull(YouTubeLinks.parse("javascript:alert(1)"))
    }

    @Test fun canonicalUrlFormat() {
        assertEquals("https://www.youtube.com/watch?v=UFs6E3Ti1jg&t=569s", YouTubeLink("UFs6E3Ti1jg", 569).canonicalUrl)
    }

    @Test fun searchUrlEncodesName() {
        assertEquals("https://www.youtube.com/results?search_query=Pec+Deck+Fly+proper+form", YouTubeLinks.searchUrl("Pec Deck Fly"))
    }
}
