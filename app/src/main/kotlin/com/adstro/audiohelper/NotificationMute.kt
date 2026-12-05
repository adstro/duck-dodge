package com.adstro.audiohelper

import android.content.Context
import android.media.AudioManager
import androidx.core.content.edit

/**
 * Owns the notification stream mute. The system only requests audio focus (and so ducks media)
 * when it actually plays a notification sound, and it skips the sound when the stream is muted.
 */
object NotificationMute {
  private const val PREFS = "notification_mute"
  private const val KEY_MUTED_BY_US = "muted_by_us"
  private const val STREAM = AudioManager.STREAM_NOTIFICATION

  fun isHeld(context: Context): Boolean = prefs(context).getBoolean(KEY_MUTED_BY_US, false)

  /** Converges the stream to the wanted state. Safe to call any number of times, including after a crash. */
  fun reconcile(context: Context, mediaPlaying: Boolean) {
    val audio = context.getSystemService(AudioManager::class.java)
    val held = isHeld(context)
    when {
      // A stream the user muted themselves is never ours to unmute later.
      mediaPlaying && !held && !audio.isStreamMute(STREAM) -> {
        prefs(context).edit(commit = true) { putBoolean(KEY_MUTED_BY_US, true) }
        audio.adjustStreamVolume(STREAM, AudioManager.ADJUST_MUTE, 0)
      }
      !mediaPlaying && held -> {
        audio.adjustStreamVolume(STREAM, AudioManager.ADJUST_UNMUTE, 0)
        prefs(context).edit(commit = true) { putBoolean(KEY_MUTED_BY_US, false) }
      }
    }
  }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
