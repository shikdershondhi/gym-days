package com.gymdays.app.domain

import java.net.URI
import java.net.URLEncoder

data class YouTubeLink(
    val videoId: String,
    val startSeconds: Int?,
) {
    val canonicalUrl: String
        get() = "https://www.youtube.com/watch?v=$videoId" + (startSeconds?.let { "&t=${it}s" } ?: "")
}

object YouTubeLinks {
    private val videoId = Regex("[A-Za-z0-9_-]{11}")
    private val timestamp = Regex("""(?:(\d+)m)?(\d+)s?""")

    fun parse(raw: String): YouTubeLink? {
        val uri =
            try {
                URI(raw.trim())
            } catch (_: java.net.URISyntaxException) {
                return null
            }
        if (!uri.scheme.equals("https", true) || uri.userInfo != null || uri.port !in listOf(-1, 443)) return null
        val query =
            uri.rawQuery
                .orEmpty()
                .split('&')
                .associate { it.substringBefore('=') to it.substringAfter('=', "") }
        val path = uri.rawPath ?: return null
        val id =
            when (uri.host?.lowercase()) {
                "youtu.be" -> path.removePrefix("/")
                "youtube.com", "www.youtube.com", "m.youtube.com" ->
                    when {
                        path == "/watch" -> query["v"]
                        path.startsWith("/shorts/") -> path.removePrefix("/shorts/")
                        path.startsWith("/embed/") -> path.removePrefix("/embed/")
                        else -> null
                    }
                else -> null
            }
        if (id == null || !videoId.matches(id)) return null
        val start = query["t"]?.let { parseSeconds(it) ?: return null }
        return YouTubeLink(id, start)
    }

    private fun parseSeconds(raw: String): Int? {
        val match = timestamp.matchEntire(raw) ?: return null
        val minutes = match.groups[1]?.value?.let { it.toIntOrNull() ?: return null } ?: 0
        val seconds = match.groupValues[2].toIntOrNull() ?: return null
        val total = minutes * 60L + seconds
        return total.takeIf { it <= Int.MAX_VALUE }?.toInt()
    }

    fun searchUrl(exerciseName: String): String =
        "https://www.youtube.com/results?search_query=" + URLEncoder.encode("$exerciseName proper form", "UTF-8")
}
