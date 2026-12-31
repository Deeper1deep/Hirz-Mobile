#!/usr/bin/env python3
"""Does the screen sleep while the lock is up?

Sets the emulator's screen timeout to fifteen seconds, puts the lock on the glass,
and then leaves it alone. If the system is still awake well past the timeout, the
app is turning the display back on; if it is asleep, the app is not the cause.

Two cases: the lock activity started directly, and the lock raised by the
accessibility service when a locked app comes to the front.
"""
import base64
import hashlib
import json
import os
import subprocess
import time
from html import escape

PKG = 'com.deeper.hirz'
SERVICE = f'{PKG}/{PKG}.service.HirzAccessibilityService'
PIN = '1234'
OUT = 'gate/sleep'
BOX = '60,420,1020,1780'
TIMEOUT_MS = 15000


def adb(*args, timeout=90):
    return subprocess.run(['adb', *args], stdin=subprocess.DEVNULL,
                          capture_output=True, text=True, timeout=timeout).stdout


def sh(command, timeout=90):
    return adb('shell', command, timeout=timeout)


def sample(label):
    power = sh('dumpsys power')
    wake = ''
    for line in power.splitlines():
        if 'mWakefulness=' in line:
            wake = line.strip().split('mWakefulness=')[1].split()[0]
            break
    display = sh('dumpsys display | grep -m1 -E "mScreenState|state="')
    top = sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()
    os.makedirs(OUT, exist_ok=True)
    with open(f'{OUT}/{label}-screencap.png', 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'],
                               stdin=subprocess.DEVNULL, capture_output=True, timeout=90).stdout)
    print(f'SAMPLE {label}: wakefulness={wake} display={display.strip()} top={top[:120]}')
    return wake


def launches():
    log = adb('logcat', '-d')
    return sum(1 for line in log.splitlines()
               if 'cmp=com.deeper.hirz/.lock.' in line and 'START u0' in line)


def seed():
    salt = bytes(range(16))
    key = hashlib.pbkdf2_hmac('sha256', PIN.encode(), salt, 120000, 32).hex()
    state = {
        'lockedApps': ['com.android.settings', 'com.android.chrome'],
        'pinHash': f'pbkdf2$120000${base64.b64encode(salt).decode()}${key}',
        'deadMode': False,
    }
    xml = ('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
           f'<string name="state">{escape(json.dumps(state), quote=True)}</string>\n</map>\n')
    os.makedirs(OUT, exist_ok=True)
    open(f'{OUT}/state.xml', 'w').write(xml)
    adb('push', f'{OUT}/state.xml', '/data/local/tmp/state.xml')
    owner = sh(f'stat -c %U /data/data/{PKG}').strip()
    prefs = f'/data/data/{PKG}/shared_prefs'
    sh(f'mkdir -p {prefs} && cp /data/local/tmp/state.xml {prefs}/hirz.state.xml && '
       f'chown -R {owner}:{owner} {prefs} && restorecon -R {prefs}')
    # Onboarding finished, in the app's own ui prefs.
    ui = ('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
          '<int name="onboardingStep" value="-1" />\n</map>\n')
    open(f'{OUT}/ui.xml', 'w').write(ui)
    adb('push', f'{OUT}/ui.xml', '/data/local/tmp/ui.xml')
    sh(f'cp /data/local/tmp/ui.xml {prefs}/hirz.ui.xml && chown -R {owner}:{owner} {prefs} && '
       f'restorecon -R {prefs}')


def screen_ready():
    sh('input keyevent KEYCODE_WAKEUP')
    time.sleep(2)
    sh('wm dismiss-keyguard')
    time.sleep(2)


def main():
    adb('root')
    adb('wait-for-device', timeout=120)
    time.sleep(4)
    sh(f'pm clear {PKG}')
    sh(f'cmd locale set-app-locales {PKG} --locales ar')
    seed()
    sh(f'settings put secure enabled_accessibility_services {SERVICE}')
    sh('settings put secure accessibility_enabled 1')
    sh(f'settings put system screen_off_timeout {TIMEOUT_MS}')
    sh('svc power stayon false')
    sh('settings put system screen_brightness_mode 0')
    print('setup:', sh('settings get system screen_off_timeout').strip(),
          sh('settings get secure enabled_accessibility_services').strip())

    # Case 1: the lock activity started directly, as the picture job starts it.
    print('=== case 1: lock activity started by hand ===')
    sh(f'am start -W -a android.settings.SETTINGS')
    time.sleep(3)
    sh(f'am start -W -n {PKG}/.lock.LockGateActivity '
       f'--es {PKG}.extra.PACKAGE com.android.settings --eia {PKG}.extra.BOX {BOX}')
    time.sleep(5)
    adb('logcat', '-c')
    first = sample('case1-at-5s')
    time.sleep(20)
    middle = sample('case1-at-25s')
    time.sleep(15)
    late = sample('case1-at-40s')
    print(f'VERDICT case1: wakefulness {first} / {middle} / {late} '
          f'(timeout {TIMEOUT_MS // 1000}s), lock launches seen: {launches()}')

    # Case 2: the accessibility service raises the lock when a locked app comes forward.
    print('=== case 2: the service raises the lock ===')
    sh(f'am force-stop {PKG}')
    time.sleep(2)
    screen_ready()
    adb('logcat', '-c')
    sh('am start -W -a android.settings.SETTINGS')
    time.sleep(8)
    top = sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()
    print('top after opening the locked app:', top[:140])
    first = sample('case2-at-8s')
    time.sleep(20)
    middle = sample('case2-at-28s')
    time.sleep(15)
    late = sample('case2-at-43s')
    print(f'VERDICT case2: wakefulness {first} / {middle} / {late} '
          f'(timeout {TIMEOUT_MS // 1000}s), lock launches seen: {launches()}')
    print(sh(f'logcat -d | grep -E "START u0.*{PKG}|gate|front" | tail -25'))


main()
