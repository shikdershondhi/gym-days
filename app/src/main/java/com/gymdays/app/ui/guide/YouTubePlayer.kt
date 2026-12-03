package com.gymdays.app.ui.guide

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gymdays.app.R
import com.gymdays.app.domain.YouTubeLink
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

private fun findWebView(view: View): WebView? {
    if (view is WebView) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) findWebView(view.getChildAt(i))?.let { return it }
    }
    return null
}

/**
 * Security-sensitive: the library WebView keeps its defaults except that file and content access are
 * switched off before the player page loads. No JavaScript interface is added here; navigation away from
 * the embed page is left to the library (no WebViewClient, so the system handles it outside the app).
 */
internal fun hardenPlayerWebView(webView: WebView) {
    webView.settings.allowContentAccess = false
    webView.settings.allowFileAccess = false
}

/** Lifecycle-aware embedded player that cues (never autoplays) [link]. Fails closed if the WebView cannot be hardened. */
@Composable
fun YouTubePlayer(
    link: YouTubeLink,
    onNotPlayable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    val notPlayable by rememberUpdatedState(onNotPlayable)
    key(link) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                val view = LayoutInflater.from(context).inflate(R.layout.youtube_player_view, null, false) as YouTubePlayerView
                val webView = findWebView(view)
                if (webView == null) {
                    view.post { notPlayable() }
                } else {
                    hardenPlayerWebView(webView)
                    lifecycleOwner.lifecycle.addObserver(view)
                    view.initialize(
                        object : AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                youTubePlayer.cueVideo(link.videoId, (link.startSeconds ?: 0).toFloat())
                            }

                            override fun onError(
                                youTubePlayer: YouTubePlayer,
                                error: PlayerConstants.PlayerError,
                            ) {
                                if (error == PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER) notPlayable()
                            }
                        },
                        false,
                        IFramePlayerOptions.Builder(context).controls(1).build(),
                    )
                }
                view
            },
            onRelease = {
                lifecycleOwner.lifecycle.removeObserver(it)
                it.release()
            },
        )
    }
}
