/*
 * Copyright 2026 Adam Stroud
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.adstro.duckdodge

import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Mutes notification sounds while media plays so the system never ducks or pauses it, and replays
 * each alerting notification's channel sound over the media without taking audio focus.
 */
class DuckGuardService : NotificationListenerService() {
  private val audio by lazy { getSystemService(AudioManager::class.java) }
  private val handler = Handler(Looper.getMainLooper())
  private val recheck = Runnable(::reconcile)
  private val alertedKeys = mutableSetOf<String>()
  private var chime: Ringtone? = null

  private val playbackCallback =
    object : AudioManager.AudioPlaybackCallback() {
      override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
        reconcile()
        // isMusicActive() can still report a just-paused player; look again once it settles.
        handler.removeCallbacks(recheck)
        handler.postDelayed(recheck, 1_000)
      }
    }

  override fun onListenerConnected() {
    activeNotifications.mapTo(alertedKeys) { it.key }
    audio.registerAudioPlaybackCallback(playbackCallback, handler)
    reconcile()
  }

  override fun onListenerDisconnected() {
    audio.unregisterAudioPlaybackCallback(playbackCallback)
    handler.removeCallbacks(recheck)
    NotificationMute.reconcile(this, mediaPlaying = false)
  }

  override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
    val isFirstPost = alertedKeys.add(sbn.key)
    if (!NotificationMute.isHeld(this) || chime?.isPlaying == true) return
    if (!isFirstPost && sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0) return
    if (sbn.notification.isAlertSuppressedByGroup()) return
    val ranking = Ranking().takeIf { rankingMap.getRanking(sbn.key, it) } ?: return
    if (ranking.importance < NotificationManager.IMPORTANCE_DEFAULT || !ranking.matchesInterruptionFilter()) return
    ranking.channel?.sound?.let(::playChime)
  }

  private fun Notification.isAlertSuppressedByGroup(): Boolean {
    if (group == null) return false
    val isSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0
    return when (groupAlertBehavior) {
      Notification.GROUP_ALERT_CHILDREN -> isSummary
      Notification.GROUP_ALERT_SUMMARY -> !isSummary
      else -> false
    }
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification) {
    alertedKeys.remove(sbn.key)
  }

  private fun reconcile() = NotificationMute.reconcile(this, audio.isMusicActive)

  private fun playChime(sound: Uri) {
    chime?.stop()
    chime =
      RingtoneManager.getRingtone(this, sound)?.apply {
        // Media usage plays at media volume without requesting focus, so nothing ducks.
        audioAttributes =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        play()
      }
  }
}
