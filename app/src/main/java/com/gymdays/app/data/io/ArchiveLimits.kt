package com.gymdays.app.data.io

import java.time.LocalDate

internal const val MAX_NAME = 100
internal const val MAX_TEXT = 2000
internal const val MAX_LIST = 200
internal const val MAX_EXERCISES = 500
internal const val MAX_IMAGES = 4
internal const val MAX_ROWS = 50_000
internal const val MAX_PROFILE_NAME = 40
internal const val MAX_ID = 64
internal const val MAX_WEEK_INDEX = 520
internal val MIN_DATE = LocalDate.of(2000, 1, 1)
internal val MAX_DATE = LocalDate.of(2100, 12, 31)
internal val SAFE_ID = Regex("[A-Za-z0-9_-]{1,$MAX_ID}")
internal const val MAX_ARCHIVE_BYTES = 25L * 1024 * 1024
internal const val MAX_TOTAL_BYTES = 60L * 1024 * 1024
internal const val MAX_ENTRY_BYTES = 10L * 1024 * 1024
internal const val MAX_MANIFEST_BYTES = 64L * 1024
internal const val MAX_ENTRIES = 500
internal const val MAX_RATIO = 100
internal const val RATIO_FLOOR_BYTES = 1024L * 1024
