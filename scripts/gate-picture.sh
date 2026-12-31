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
