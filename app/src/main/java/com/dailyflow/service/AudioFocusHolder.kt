package com.dailyflow.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Silences the app hidden behind the full-screen block.
 *
 * Android has no way to mute one specific app. The supported mechanism is AUDIO FOCUS: while we hold it,
 * well-behaved media apps (Instagram Reels, YouTube, ...) pause their own playback. It needs no
 * permission and touches no other app. It is released shortly AFTER the block goes away, so an app that
 * we sent to the background has already stopped its own playback instead of resuming behind the launcher.
 * Main thread only.
 */
@Singleton
class AudioFocusHolder @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var request: AudioFocusRequest? = null
    private val releaseTask = Runnable { abandon() }

    fun acquire() {
        handler.removeCallbacks(releaseTask)
        if (request != null) return
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { change -> DfLog.d(LogTags.AUDIO, "Audio focus change: $change") }
            .build()
        val result = audio.requestAudioFocus(focusRequest)
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            request = focusRequest
            DfLog.i(LogTags.AUDIO, "Audio focus taken: media in the covered app should pause")
        } else {
            // e.g. during a phone call. The block still shows; the app below may keep playing.
            DfLog.w(LogTags.AUDIO, "Audio focus NOT granted (result=$result); covered app may keep playing")
        }
    }

    /** Release after a short grace period (see class doc). */
    fun releaseSoon() {
        if (request == null) return
        handler.removeCallbacks(releaseTask)
        handler.postDelayed(releaseTask, RELEASE_DELAY_MS)
    }

    private fun abandon() {
        val r = request ?: return
        request = null
        audio.abandonAudioFocusRequest(r)
        DfLog.i(LogTags.AUDIO, "Audio focus released")
    }

    private companion object {
        const val RELEASE_DELAY_MS = 3_000L
    }
}
