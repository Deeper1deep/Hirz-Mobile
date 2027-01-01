#!/bin/bash
# Opens the lock dialog over Settings on a rooted emulator and records what is on screen.
# Root is needed because the dialog activity is not exported.
set -u
BOX=60,420,1020,1780
PKG=com.deeper.hirz
adb root >/dev/null; adb wait-for-device; sleep 3
shoot() {
  timeout 30 adb exec-out screencap -p > "gate/$1-screencap.png"
  # The emulator's own camera, which reads the display from outside Android.
  rm -rf gate/host; mkdir -p gate/host
  timeout 30 adb emu screenrecord screenshot "$PWD/gate/host" </dev/null
  sleep 2
  cp gate/host/*.png "gate/$1-host.png" 2>/dev/null || echo "no host screenshot"
  rm -f gate/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml </dev/null >/dev/null
  timeout 30 adb pull /sdcard/ui.xml gate/ui.xml >/dev/null
  echo "$1 texts: $(grep -oE '(text|content-desc)="[^"]+"' gate/ui.xml | tr '\n' ' ')"
}
for build in secure capture; do
  echo "=== $build ==="
  adb install -r "gate/$build.apk"
  adb shell am force-stop $PKG </dev/null
  adb logcat -c
  adb shell am start -W -a android.settings.SETTINGS >/dev/null
  sleep 3
  adb shell am start -W -n $PKG/.lock.LockGateActivity \
    --es com.deeper.hirz.extra.PACKAGE com.android.settings \
    --eia com.deeper.hirz.extra.BOX $BOX
  sleep 12
  adb shell dumpsys activity activities </dev/null | grep -m1 -i "topResumedActivity"
  shoot "$build-1"
  # A new install has the disguise on: an app-failed screen, keypad after a long press on its title.
  at=$(tr '>' '\n' < gate/ui.xml | grep -m1 'تعذّر فتح هذا\|This app' | grep -oE 'bounds="[^"]+"' | grep -oE '[0-9]+' | tr '\n' ' ')
  if [ -n "$at" ]; then
    read -r left top right bottom <<< "$at"
    x=$(( (left + right) / 2 )); y=$(( (top + bottom) / 2 ))
    adb shell input swipe $x $y $x $y 1200 </dev/null
    sleep 5
    shoot "$build-2-revealed"
  else
    echo "no disguise title found"
  fi
  adb shell cat /data/data/$PKG/files/camera-log/intruder-camera.txt </dev/null | grep -E "gate|lock" | tail -6
  adb logcat -d | grep -E "AndroidRuntime|CrashGuard|$PKG.*Exception" | tail -20
done
# The fingerprint: enrol the emulator's simulated finger, open the dialog, touch the sensor.
# The capture build is the one installed now.
echo "=== fingerprint ==="
sh_() { timeout 30 adb shell "$@" </dev/null; }
top() { sh_ dumpsys activity activities | grep -m1 -i "topResumedActivity" | grep -oE '[a-z][a-z0-9_.]+/[A-Za-z0-9_.]+' | head -1; }
dump() { rm -f gate/ui.xml; sh_ uiautomator dump /sdcard/ui.xml >/dev/null; timeout 30 adb pull /sdcard/ui.xml gate/ui.xml >/dev/null; }
# Taps the centre of the first node whose line matches.
tap() {
  at=$(tr '>' '\n' < gate/ui.xml | grep -m1 -iE "$1" | grep -oE 'bounds="[^"]+"' | grep -oE '[0-9]+' | tr '\n' ' ')
  [ -n "$at" ] || return 1
  read -r left top_ right bottom <<< "$at"
  sh_ input tap $(( (left + right) / 2 )) $(( (top_ + bottom) / 2 ))
}
enrolled() { sh_ dumpsys fingerprint | grep -qE '"count":[1-9]'; }

sh_ locksettings set-pin 1111
sh_ am start -a android.settings.FINGERPRINT_ENROLL >/dev/null
for step in $(seq 1 40); do
  sleep 2
  enrolled && break
  dump
  if grep -q 'password="true"' gate/ui.xml; then
    sh_ input text 1111; sh_ input keyevent 66
  elif ! tap 'text="(More|I agree|Agree|Start|Next|Continue)"'; then
    sh_ input swipe 540 1800 540 600 300
  fi
  timeout 10 adb emu finger touch 1 </dev/null >/dev/null
  sleep 1
done
if enrolled; then echo "finger enrolled"; else echo "finger NOT enrolled: $(grep -oE 'text="[^"]+"' gate/ui.xml | tr '\n' ' ')"; fi

sh_ am force-stop $PKG
sh_ am start -W -a android.settings.SETTINGS >/dev/null
sleep 3
sh_ am start -W -n $PKG/.lock.LockGateActivity \
  --es com.deeper.hirz.extra.PACKAGE com.android.settings \
  --eia com.deeper.hirz.extra.BOX $BOX
sleep 8
dump
at=$(tr '>' '\n' < gate/ui.xml | grep -m1 'تعذّر فتح هذا' | grep -oE 'bounds="[^"]+"' | grep -oE '[0-9]+' | tr '\n' ' ')
if [ -n "$at" ]; then
  read -r left top_ right bottom <<< "$at"
  x=$(( (left + right) / 2 )); y=$(( (top_ + bottom) / 2 ))
  sh_ input swipe $x $y $x $y 1200
  sleep 6
fi
shoot finger-1-prompt
echo "prompt on top of: $(top)"
timeout 10 adb emu finger touch 2 </dev/null >/dev/null; sleep 4
echo "after a finger that is not enrolled: $(top)"
shoot finger-2-wrong
timeout 10 adb emu finger touch 1 </dev/null >/dev/null; sleep 5
echo "after the enrolled finger: $(top)"
shoot finger-3-unlocked
sh_ cat /data/data/$PKG/files/camera-log/intruder-camera.txt | grep -E "gate|finger|lock" | tail -4
python3 - <<'PY'
import base64, glob, io, os
from PIL import Image
for path in sorted(glob.glob('gate/*-screencap.png') + glob.glob('gate/*-host.png')):
    name = os.path.basename(path)[:-4]
    full = Image.open(path).convert('RGB')
    box = full.crop((60, 420, 1020, 1780))
    colours = sorted(box.getcolors(box.width * box.height), reverse=True)
    print(name, full.size, 'colours in box:', len(colours), 'commonest:', colours[0][1])
    out = io.BytesIO()
    full.resize((360, round(360 * full.height / full.width))).quantize(64).save(out, 'PNG', optimize=True)
    text = base64.b64encode(out.getvalue()).decode()
    for i in range(0, len(text), 4000):
        print(f'PNG:{name}:{text[i:i+4000]}')
PY
