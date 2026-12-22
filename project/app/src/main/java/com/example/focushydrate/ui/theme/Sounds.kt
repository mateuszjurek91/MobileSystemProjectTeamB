package com.example.focushydrate.ui.theme

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.focushydrate.R

internal val LocalSounds = staticCompositionLocalOf<AppSounds?> { null }

internal class AppSounds(context: android.content.Context) {
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val tap = pool.load(context, R.raw.tap, 1)
    private val goal = pool.load(context, R.raw.goal, 1)
    fun click() { pool.play(tap, .45f, .45f, 1, 0, 1f) }
    fun celebrate() { pool.play(goal, .8f, .8f, 2, 0, 1f) }
    fun release() = pool.release()
}

@Composable
internal fun WithSounds(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val sounds = remember(context) { AppSounds(context) }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    CompositionLocalProvider(LocalSounds provides sounds, content = content)
}

@Composable
internal fun audible(action: () -> Unit): () -> Unit {
    val sounds = LocalSounds.current
    return { sounds?.click(); action() }
}
