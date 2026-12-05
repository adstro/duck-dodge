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

import android.content.ComponentName
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.PI
import kotlin.math.sin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Plays a tone holding audio focus, like Spotify or YouTube would, then posts a sounding notification. */
@RunWith(AndroidJUnit4::class)
class DuckGuardTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val context = instrumentation.targetContext
  private val audio = context.getSystemService(AudioManager::class.java)
  private val listener = ComponentName(context, DuckGuardService::class.java).flattenToString()
  private val mediaAttributes =
    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
  private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(mediaAttributes).build()
  private var tone: AudioTrack? = null

  @After
  fun tearDown() {
    stopMedia()
    clearShellNotifications()
    shell("cmd notification disallow_listener $listener")
    waitFor("stream restored after listener removed") { !audio.isStreamMute(AudioManager.STREAM_NOTIFICATION) }
  }

  @Test
  fun withoutGuard_notificationDucksMedia() {
    shell("cmd notification disallow_listener $listener")
    startMedia()
    val start = now()
    postNotification()
    waitFor("system ducked the media player") { duckEventsSince(start) > 0 }
  }

  @Test
  fun withGuard_mediaIsNotDuckedAndStreamIsRestored() {
    val ringerMode = audio.ringerMode
    shell("cmd notification allow_listener $listener")
    startMedia()
    waitFor("notification stream muted while media plays") { audio.isStreamMute(AudioManager.STREAM_NOTIFICATION) }
    assertEquals("muting notifications changed the ringer mode", ringerMode, audio.ringerMode)
    val start = now()
    postNotification()
    waitFor("notification sound replayed over the media") { chimesSince(start) > 0 }
    SystemClock.sleep(3_000)
    assertEquals("media player was ducked", 0, duckEventsSince(start))
    stopMedia()
    waitFor("notification stream unmuted after media stops") { !audio.isStreamMute(AudioManager.STREAM_NOTIFICATION) }
  }

  private fun startMedia() {
    val rate = 44_100
    val samples = ShortArray(rate) { (sin(2 * PI * 440 * it / rate) * Short.MAX_VALUE / 8).toInt().toShort() }
    tone =
      AudioTrack.Builder()
        .setAudioAttributes(mediaAttributes)
        .setAudioFormat(
          AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply {
          write(samples, 0, samples.size)
          setLoopPoints(0, samples.size, -1)
        }
    assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(focus))
    tone!!.play()
  }

  private fun stopMedia() {
    tone?.run { stop(); release() }
    tone = null
    audio.abandonAudioFocusRequest(focus)
  }

  private fun postNotification() {
    clearShellNotifications()
    // The shell's channel has default importance and the default notification sound.
    shell("cmd notification post guard${SystemClock.uptimeMillis()} hello")
  }

  // Android 16 force-groups an app's piled-up notifications, and grouped ones stop alerting.
  private fun clearShellNotifications() = shell("service call notification 1 s16 com.android.shell i32 0")

  // dumpsys audio keeps short ring buffers of events, so match by timestamp rather than by count.
  private fun now(): String = SimpleDateFormat("MM-dd HH:mm:ss:SSS", Locale.US).format(Date())

  private fun audioEventsSince(start: String, match: (String) -> Boolean): Int =
    shell("dumpsys audio").lineSequence().count { it.take(start.length) >= start && match(it) }

  private fun duckEventsSince(start: String): Int =
    audioEventsSince(start) { "ducking player" in it && "unducking" !in it && "uid/pid:${Process.myUid()}" in it }

  private fun chimesSince(start: String): Int =
    audioEventsSince(start) { "new AudioAttributes" in it && "usage=USAGE_MEDIA content=CONTENT_TYPE_SONIFICATION" in it }

  private fun waitFor(what: String, condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + 8_000
    while (!condition()) {
      assertTrue("timed out: $what", SystemClock.uptimeMillis() < deadline)
      SystemClock.sleep(200)
    }
  }

  private fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
}
