package com.gymdays.app.domain

import java.net.URI
import java.net.URISyntaxException

object ImageUrlPolicy {
    private const val HOST = "raw.githubusercontent.com"
    private const val FREE_EXERCISE_DB = "/yuhonas/free-exercise-db/"
    private const val ILLUSTRATIONS = "/hitmanrepo/open-exercise-illustrations/"

    fun isAllowedRemote(url: String): Boolean {
        val uri =
            try {
                URI(url)
            } catch (_: URISyntaxException) {
                return false
            }
        if (!uri.scheme.equals("https", true) || !uri.host.equals(HOST, true) || uri.userInfo != null || uri.port !in listOf(-1, 443)) {
            return false
        }
        val path = uri.path
        if (path.any { it == '\\' || it == '%' || it.isISOControl() } || path.split('/').any { it == ".." || it == "." }) return false
        return uri.rawPath.startsWith(FREE_EXERCISE_DB) || uri.rawPath.startsWith(ILLUSTRATIONS)
    }

    fun freeExerciseDbUrl(imagePath: String): String {
        require(imagePath.split('/').all { it.isNotEmpty() && it != "." && it != ".." })
        val url = URI("https", HOST, FREE_EXERCISE_DB + "main/exercises/" + imagePath, null).toASCIIString()
        require(isAllowedRemote(url))
        return url
    }
}
