package com.gymdays.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.ui.nav.GymDaysNavHost
import com.gymdays.app.ui.onboarding.OnboardingViewModel
import com.gymdays.app.ui.theme.GymDaysTheme
import com.gymdays.app.ui.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val onboarding: OnboardingViewModel by viewModels()
    private val theme: ThemeViewModel by viewModels()
    private var incoming by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the launch window until the first frame can use the persisted theme.
        var themeReady = false
        val decor = window.decorView
        decor.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!themeReady) return false
                    decor.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
        // Only a fresh launch carries a new file; a rotation or a relaunch from recents re-delivers the old intent.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) incoming = importUri(intent)
        setContent {
            val mode = theme.mode.collectAsState().value ?: return@setContent
            val darkTheme =
                when (mode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            SideEffect {
                val style =
                    if (darkTheme) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                themeReady = true
            }
            GymDaysTheme(darkTheme = darkTheme) {
                Surface(Modifier.fillMaxSize()) {
                    GymDaysNavHost(onboarding, incoming) { incoming = null }
                }
            }
        }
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
