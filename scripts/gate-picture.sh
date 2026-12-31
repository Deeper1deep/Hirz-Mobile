#!/bin/bash
# Opens the lock dialog over Settings on a rooted emulator and records what is on screen.
# Root is needed because the dialog activity is not exported.
set -u
BOX=60,420,1020,1780
PKG=com.deeper.hirz
adb root >/dev/null; adb wait-for-device; sleep 3
for build in secure capture; do
  echo "=== $build ==="
  adb install -r "gate/$build.apk"
  adb shell am force-stop $PKG
  adb logcat -c
  adb shell am start -W -a android.settings.SETTINGS >/dev/null
  sleep 3
  adb shell am start -W -n $PKG/.lock.LockGateActivity \
    --es com.deeper.hirz.extra.PACKAGE com.android.settings \
    --eia com.deeper.hirz.extra.BOX $BOX
  sleep 12
  adb exec-out screencap -p > "gate/$build-screencap.png"
  # The emulator's own camera, which reads the display from outside Android.
  mkdir -p "gate/host-$build"
  adb emu screenrecord screenshot "$PWD/gate/host-$build"
  sleep 2
  cp gate/host-$build/*.png "gate/$build-host.png" 2>/dev/null || echo "no host screenshot"
  adb shell dumpsys activity activities | grep -m3 -i "ResumedActivity"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  echo "texts on screen: $(adb shell cat /sdcard/ui.xml | grep -oE '(text|content-desc)="[^"]+"' | tr '\n' ' ')"
  adb shell "cat \$(find /data/data/$PKG /sdcard/Android/data/$PKG -type f -name '*.log' -o -type f -name '*diag*' 2>/dev/null)" | tail -8
  adb logcat -d | grep -E "AndroidRuntime|CrashGuard|$PKG.*Exception" | tail -20
done
python3 - <<'PY'
import base64, io, os
from PIL import Image
for name in ('secure-screencap', 'secure-host', 'capture-screencap', 'capture-host'):
    path = f'gate/{name}.png'
    if not os.path.exists(path):
        print(name, 'missing'); continue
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
