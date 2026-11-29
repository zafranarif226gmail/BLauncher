/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.components

import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R

private const val YOUTUBE_VIDEO_URL = "https://www.youtube.com/watch?v=TCUQjATDOwE"
private const val YOUTUBE_EMBED_BASE_URL = "https://blauncher-beta-download.vercel.app/"
private val YOUTUBE_EMBED_HTML = """
    <!doctype html>
    <html lang="en">
    <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
            html, body { width: 100%; height: 100%; margin: 0; overflow: hidden; background: #000; }
            iframe { position: absolute; inset: 0; width: 100%; height: 100%; border: 0; }
        </style>
    </head>
    <body>
        <iframe
            src="https://www.youtube.com/embed/TCUQjATDOwE?autoplay=1&amp;playsinline=1&amp;controls=1&amp;rel=0"
            title="BLauncher first launch walkthrough"
            allow="autoplay; encrypted-media; picture-in-picture; web-share"
            referrerpolicy="origin"
            allowfullscreen>
        </iframe>
    </body>
    </html>
""".trimIndent()

/** Shows the requested BLauncher walkthrough automatically, with an explicit skip action. */
@Composable
fun YouTubeIntroDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            loadDataWithBaseURL(
                YOUTUBE_EMBED_BASE_URL,
                YOUTUBE_EMBED_HTML,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize(),
                update = { it.visibility = View.VISIBLE }
            )

            TextButton(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(YOUTUBE_VIDEO_URL)))
                    }
                }
            ) {
                Text(
                    text = stringResource(R.string.intro_video_open_youtube),
                    color = Color.White
                )
            }

            TextButton(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                onClick = onDismiss
            ) {
                Text(
                    text = stringResource(R.string.intro_video_skip),
                    color = Color.White
                )
            }
        }
    }
}
