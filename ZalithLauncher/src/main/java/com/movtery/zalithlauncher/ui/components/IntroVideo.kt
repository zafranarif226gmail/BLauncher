package com.movtery.zalithlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import kotlinx.coroutines.delay

/** Offline, non-looping, skippable. Errors/timeouts never block navigation. */
@Composable
fun IntroVideo(asset: String, onFinished: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val finish by rememberUpdatedState(onFinished)
    val player = remember(asset) {
        runCatching {
            ExoPlayer.Builder(context).build().apply {
                volume = 0.5f
                setMediaItem(MediaItem.fromUri("asset:///intro/$asset"))
            }
        }.getOrNull()
    }
    LaunchedEffect(player) { if (player == null) finish() }
    LaunchedEffect(asset) { delay(30_000); finish() }
    DisposableEffect(player, owner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) finish()
            }
            override fun onPlayerError(error: PlaybackException) { finish() }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player?.play()
                Lifecycle.Event.ON_PAUSE -> player?.pause()
                else -> Unit
            }
        }
        player?.addListener(listener)
        owner.lifecycle.addObserver(observer)
        runCatching {
            player?.prepare()
            player?.playWhenReady = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }.onFailure { finish() }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player?.removeListener(listener)
            player?.release()
        }
    }
    Dialog(onDismissRequest = { finish() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (player != null) AndroidView(
                factory = { PlayerView(it).apply { this.player = player; useController = false } },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize()
            )
            Button(onClick = { finish() }, modifier = Modifier.align(Alignment.TopEnd).padding(20.dp)) {
                Text(stringResource(R.string.intro_skip))
            }
        }
    }
}

/** No BLauncher video exists in the supplied repository: use an honest branded intro. */
@Composable
fun StartupIntro() {
    var finished by rememberSaveable { mutableStateOf(false) }
    if (AllSettings.startupIntro.state && !finished) {
        LaunchedEffect(Unit) { delay(1800); finished = true }
        Dialog(onDismissRequest = { finished = true }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BLauncher", style = MaterialTheme.typography.displayLarge)
                    Spacer(Modifier.height(20.dp))
                    LinearProgressIndicator()
                }
                TextButton(onClick = { finished = true }, modifier = Modifier.align(Alignment.TopEnd).padding(20.dp)) {
                    Text(stringResource(R.string.intro_skip))
                }
            }
        }
    }
}
