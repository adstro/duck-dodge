#!/bin/zsh
# Posts one sounding notification while <package> plays and reports whether it was ducked or paused.
# usage: scripts/media_trial.sh <serial> off|on <package>
S=$1; MODE=$2; PKG=$3
LISTENER=com.adstro.audiohelper/com.adstro.audiohelper.DuckGuardService
a() { adb -s $S shell "$@"; }
APP_UID=$(a dumpsys package $PKG | grep -m1 -o "appId=[0-9]*" | cut -d= -f2)

if [[ $MODE == on ]]; then a cmd notification allow_listener $LISTENER; else a cmd notification disallow_listener $LISTENER; fi
sleep 3
echo "focus owner: $(a dumpsys audio | grep -A1 'Audio Focus stack entries' | tail -1 | grep -o 'pack: [^ ]*')"
echo "notification stream muted: $(a dumpsys audio | grep -A1 '^- STREAM_NOTIFICATION:' | tail -1 | tr -d ' ')"
echo "ringer mode: $(a settings get global mode_ringer)"

a service call notification 1 s16 com.android.shell i32 0 >/dev/null
START=$(a date +%m-%d\\ %H:%M:%S)
a cmd notification post trial$RANDOM "audio helper test" >/dev/null
sleep 5
LOG=$(a dumpsys audio | awk -v s="$START" 'substr($0,1,14) >= s')
echo "system notification focus requests: $(print -r -- $LOG | grep -c 'requestAudioFocus.*USAGE_NOTIFICATION')"
echo "app ducked: $(print -r -- $LOG | grep 'ducking player' | grep -v unducking | grep -c "uid/pid:$APP_UID/")"
echo "app told to duck or pause: $(print -r -- $LOG | grep -c "pack: $PKG code: -[0-9]* event: handleLoss")"
echo "audio helper chime: $(print -r -- $LOG | grep -c 'new AudioAttributes.*usage=USAGE_MEDIA content=CONTENT_TYPE_SONIFICATION')"
echo "app still focus owner: $(a dumpsys audio | grep -A1 'Audio Focus stack entries' | tail -1 | grep -c "$PKG")"
a service call notification 1 s16 com.android.shell i32 0 >/dev/null
