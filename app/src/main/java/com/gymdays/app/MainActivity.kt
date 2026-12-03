package com.gymdays.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.gymdays.app.ui.nav.GymDaysNavHost
import com.gymdays.app.ui.onboarding.OnboardingViewModel
import com.gymdays.app.ui.theme.GymDaysTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val onboarding: OnboardingViewModel by viewModels()
    private var incoming by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only a fresh launch carries a new file; a rotation or a relaunch from recents re-delivers the old intent.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) incoming = importUri(intent)
        setContent { GymDaysTheme { GymDaysNavHost(onboarding, incoming) { incoming = null } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        importUri(intent)?.let { incoming = it }
    }
}

/**
 * The document handed to us by `ACTION_VIEW` or `ACTION_SEND`, or null. Any scheme is passed on as-is: the import
 * screen refuses everything except `content://`, so a hostile `file://` URI is never opened.
 */
internal fun importUri(intent: Intent): Uri? =
    when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND ->
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.clipData
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.uri
        else -> null
    }
