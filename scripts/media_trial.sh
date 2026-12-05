#!/bin/zsh
# Copyright 2026 Adam Stroud
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# Posts one sounding notification while <package> plays and reports whether it was ducked or paused.
# usage: scripts/media_trial.sh <serial> off|on <package>
S=$1; MODE=$2; PKG=$3
LISTENER=dev.adstro.duckdodge/dev.adstro.duckdodge.DuckGuardService
a() { adb -s $S shell "$@"; }
APP_UID=$(a dumpsys package $PKG | grep -m1 -o "appId=[0-9]*" | cut -d= -f2)

if [[ $MODE == on ]]; then a cmd notification allow_listener $LISTENER; else a cmd notification disallow_listener $LISTENER; fi
sleep 3
echo "focus owner: $(a dumpsys audio | grep -A1 'Audio Focus stack entries' | tail -1 | grep -o 'pack: [^ ]*')"
echo "notification stream muted: $(a dumpsys audio | grep -A1 '^- STREAM_NOTIFICATION:' | tail -1 | tr -d ' ')"
echo "ringer mode: $(a settings get global mode_ringer)"

a service call notification 1 s16 com.android.shell i32 0 >/dev/null
START=$(a date +%m-%d\\ %H:%M:%S)
a cmd notification post trial$RANDOM "duck dodge test" >/dev/null
sleep 5
LOG=$(a dumpsys audio | awk -v s="$START" 'substr($0,1,14) >= s')
echo "system notification focus requests: $(print -r -- $LOG | grep -c 'requestAudioFocus.*USAGE_NOTIFICATION')"
echo "app ducked: $(print -r -- $LOG | grep 'ducking player' | grep -v unducking | grep -c "uid/pid:$APP_UID/")"
echo "app told to duck or pause: $(print -r -- $LOG | grep -c "pack: $PKG code: -[0-9]* event: handleLoss")"
echo "duck dodge chime: $(print -r -- $LOG | grep -c 'new AudioAttributes.*usage=USAGE_MEDIA content=CONTENT_TYPE_SONIFICATION')"
echo "app still focus owner: $(a dumpsys audio | grep -A1 'Audio Focus stack entries' | tail -1 | grep -c "$PKG")"
a service call notification 1 s16 com.android.shell i32 0 >/dev/null
