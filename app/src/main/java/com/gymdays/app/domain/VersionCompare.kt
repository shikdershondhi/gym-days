package com.gymdays.app.domain

private const val NUMBER = "(0|[1-9][0-9]*)"
private const val IDENTIFIERS = "[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*"
private val semVer = Regex("v?$NUMBER\\.$NUMBER\\.$NUMBER(?:-($IDENTIFIERS))?(?:\\+$IDENTIFIERS)?")

/** Returns null when either version is malformed. Build metadata is ignored for precedence. */
internal fun compareVersions(
    left: String,
    right: String,
): Int? {
    val first = parseVersion(left) ?: return null
    val second = parseVersion(right) ?: return null
    for ((a, b) in first.first.zip(second.first)) {
        val result = compareNumbers(a, b)
        if (result != 0) return result
    }

    val a = first.second
    val b = second.second
    if (a.isEmpty() || b.isEmpty()) return a.isEmpty().compareTo(b.isEmpty())
    for ((x, y) in a.zip(b)) {
        val result =
            when {
                x.isNumeric() && y.isNumeric() -> compareNumbers(x, y)
                x.isNumeric() -> -1
                y.isNumeric() -> 1
                else -> x.compareTo(y)
            }
        if (result != 0) return result
    }
    return a.size.compareTo(b.size)
}

private fun parseVersion(version: String): Pair<List<String>, List<String>>? {
    val match = semVer.matchEntire(version) ?: return null
    val preRelease =
        match.groups[4]
            ?.value
            ?.split('.')
            .orEmpty()
    if (preRelease.any { it.length > 1 && it.startsWith('0') && it.isNumeric() }) return null
    return match.groupValues.subList(1, 4) to preRelease
}

private fun String.isNumeric() = all { it in '0'..'9' }

private fun compareNumbers(
    left: String,
    right: String,
): Int = if (left.length == right.length) left.compareTo(right) else left.length.compareTo(right.length)
