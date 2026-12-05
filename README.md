# Duck Dodge

Duck Dodge keeps your music, videos, and podcasts at full volume when a notification arrives on Android. You still hear the notification's sound. It plays over your media instead of interrupting it.

## Why it exists

When a notification plays a sound, Android briefly takes audio focus. Media apps then step aside. Spotify lowers its own volume, and podcast apps such as Snipd pause for about 2 seconds, so you miss part of what was said.

## How it works

Android only takes audio focus when it plays a notification sound, and it skips the sound when notification volume is muted. Duck Dodge uses that:

1. While media plays, Duck Dodge mutes notification sounds.
2. When a notification arrives, Android stays silent, so your media app is never told to step aside.
3. Duck Dodge plays that notification's own sound as media audio. Media audio does not take focus, so the sound mixes over your media.
4. When your media stops, Duck Dodge unmutes notification sounds.

Duck Dodge only unmutes what it muted. If you muted notifications yourself, it leaves them alone.

## Install and turn it on

Duck Dodge is not on Google Play. Build and install it from source:

```sh
./gradlew :app:installDebug
```

Then open **Duck Dodge** on your phone, tap **Grant notification access**, and allow access. The app's screen shows **Active** when it is working. To turn Duck Dodge off, revoke its notification access.

Duck Dodge needs Android 10 (API 29) or later.

## Known limits

- The notification sound plays at your media volume, not your notification volume.
- Any media playback turns Duck Dodge on, including games.
- If a second notification arrives while a sound is still playing, the second one makes no sound.
- On phones where one slider controls both ringer and notification volume, muting notifications might also silence incoming calls while media plays. This case is untested.
- Tested on the Android 16 emulator and a Pixel 9 Pro XL on Android 17, with Spotify, Snipd, and Ring notifications.

## Test it

The instrumented test plays a tone that holds audio focus, posts a notification with sound, and reads `dumpsys audio` to check whether the tone was ducked:

```sh
./gradlew :app:connectedDebugAndroidTest
```

To check a real media app on a connected phone, start playback in the app, then compare a run without Duck Dodge to a run with it:

```sh
scripts/media_trial.sh <device-serial> off <package>
scripts/media_trial.sh <device-serial> on <package>
```

For example, `com.spotify.music` is Spotify. With Duck Dodge off, the script reports that Android told the app to duck or pause. With it on, the script reports no duck and one replayed sound.

## License

Copyright 2026 Adam Stroud. Licensed under the [Apache License, Version 2.0](LICENSE). See [NOTICE](NOTICE) for attributions.
