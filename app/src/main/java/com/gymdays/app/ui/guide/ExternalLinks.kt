package com.gymdays.app.ui.guide

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** The only intent this screen fires: ACTION_VIEW on an https URL. Anything else yields null. */
internal fun viewIntent(url: String): Intent? {
    val uri = Uri.parse(url)
    if (!"https".equals(uri.scheme, ignoreCase = true) || uri.host.isNullOrEmpty()) return null
    return Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
}

internal fun openExternally(
    context: Context,
    url: String,
): Boolean {
    val intent = viewIntent(url) ?: return false
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
