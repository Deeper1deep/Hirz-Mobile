#!/usr/bin/env python3
"""Does the screen sleep while the lock is up, and does the keyguard stay lit?

The phone's own screen timeout is set to fifteen seconds on the emulator. Then, in
order: the lock activity started by hand; the lock raised by the accessibility
service when a locked app comes forward; the phone switched off with the power key
while the lock is up; and the same switch-off with nothing locked in front, as a
control. The system's own wakefulness is read after each, which is what tells
whether a window is turning the display back on.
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


def wakefulness():
    for line in sh('dumpsys power').splitlines():
        if 'mWakefulness=' in line:
            return line.strip().split('mWakefulness=')[1].split()[0]
    return '?'


def keyguard():
    text = sh('dumpsys window')
    shown = 'mDreamingLockscreen=true' in text or 'showing=true' in text
    return 'shown' if shown else 'not-shown'


def sample(label, shoot=True):
    wake = wakefulness()
    top = sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()
    if shoot:
        os.makedirs(OUT, exist_ok=True)
        with open(f'{OUT}/{label}-screencap.png', 'wb') as f:
            f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'],
                                   stdin=subprocess.DEVNULL, capture_output=True,
                                   timeout=90).stdout)
    print(f'SAMPLE {label}: wakefulness={wake} keyguard={keyguard()} top={top[:110]}')
    return wake


def hirz_log():
    return sh(f'logcat -d | grep -iE "hirz|CrashGuard|AndroidRuntime" | tail -30')


def trace():
    return sh(f'cat /data/data/{PKG}/files/camera-log/intruder-camera.txt 2>/dev/null | tail -25')


def lock_starts():
    log = adb('logcat', '-d')
    return sum(1 for line in log.splitlines()
               if 'cmp=com.deeper.hirz/.lock.' in line and 'START u0' in line)


def seed():
    salt = bytes(range(16))
    key = hashlib.pbkdf2_hmac('sha256', PIN.encode(), salt, 120000, 32).hex()
    state = {
        'locked': ['com.android.settings', 'com.android.chrome'],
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
    ui = ('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
          '<int name="onboardingStep" value="-1" />\n</map>\n')
    open(f'{OUT}/ui.xml', 'w').write(ui)
    adb('push', f'{OUT}/ui.xml', '/data/local/tmp/ui.xml')
    sh(f'cp /data/local/tmp/ui.xml {prefs}/hirz.ui.xml && chown -R {owner}:{owner} {prefs} && '
       f'restorecon -R {prefs}')


def screen_on():
    sh('input keyevent KEYCODE_WAKEUP')
    time.sleep(2)
    sh('wm dismiss-keyguard')
    time.sleep(2)


def switch_off_and_watch(name, waits=(5, 15, 30)):
    """Turns the screen off with the power key, then reads whether it stays off."""
    sh('input keyevent KEYCODE_SLEEP')
    time.sleep(2)
    seen = [sample(f'{name}-at-2s', shoot=False)]
    spent = 2
    for wait in waits:
        time.sleep(wait - spent if wait > spent else 0)
        spent = wait
        seen.append(sample(f'{name}-at-{wait}s', shoot=False))
    print(f'VERDICT {name}: wakefulness after switch-off {seen} '
          f'(timeout {TIMEOUT_MS // 1000}s), lock launches: {lock_starts()}')
    return seen


def main():
    adb('root')
    adb('wait-for-device', timeout=120)
    time.sleep(4)
    sh(f'pm clear {PKG}')
    sh(f'cmd locale set-app-locales {PKG} --locales ar')
    seed()
    sh(f'settings --user 0 put secure enabled_accessibility_services {SERVICE}')
    sh('settings --user 0 put secure accessibility_enabled 1')
    time.sleep(2)
    sh(f'settings put system screen_off_timeout {TIMEOUT_MS}')
    sh('svc power stayon false')
    print('setup: timeout', sh('settings get system screen_off_timeout').strip(),
          '| service', sh('settings get secure enabled_accessibility_services').strip())
    print('seeded state:', sh(f'cat /data/data/{PKG}/shared_prefs/hirz.state.xml').strip()[:220])
    print('seeded ui:', sh(f'cat /data/data/{PKG}/shared_prefs/hirz.ui.xml').strip()[:160])

    # 1. The lock activity started by hand, as the picture job starts it.
    print('=== 1: lock activity started by hand ===')
    sh('am start -W -a android.settings.SETTINGS')
    time.sleep(3)
    adb('logcat', '-c')
    start = sh(f'am start -W -n {PKG}/.lock.LockGateActivity '
               f'--es {PKG}.extra.PACKAGE com.android.settings --eia {PKG}.extra.BOX {BOX}')
    print('am start said:', start.strip().replace('\n', ' | ')[:300])
    time.sleep(5)
    print('top now:', sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[:140])
    print('app log:', hirz_log().replace('\n', ' | ')[:600])
    print('trace:', trace().replace('\n', ' | ')[:600])
    print('VERDICT 1:', [sample('case1-at-5s', shoot=False)], end=' then ')
    time.sleep(20)
    print([sample('case1-at-25s', shoot=False)], end=' then ')
    time.sleep(15)
    print([sample('case1-at-40s', shoot=False)], f'lock launches {lock_starts()}')

    # 2. The service raises the lock when a locked app comes forward.
    print('=== 2: the service raises the lock ===')
    sh(f'am force-stop {PKG}')
    time.sleep(2)
    screen_on()
    sh(f'am start -W -n {PKG}/.MainActivity')
    time.sleep(6)
    adb('logcat', '-c')
    sh('am start -W -a android.settings.SETTINGS')
    time.sleep(8)
    print('service state:', sh(f'dumpsys accessibility | grep -iE "hirz|enabled" | head -5').replace('\n', ' | ')[:400])
    print('top after opening the locked app:',
          sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[:130])
    print('VERDICT 2:', [sample('case2-at-8s', shoot=False)], end=' then ')
    time.sleep(20)
    print([sample('case2-at-28s', shoot=False)], end=' then ')
    time.sleep(15)
    print([sample('case2-at-43s', shoot=False)], f'lock launches {lock_starts()}')

    # 3. The power key with the lock up: does the display stay off?
    print('=== 3: power key with the lock up ===')
    screen_on()
    sh('am start -W -a android.settings.SETTINGS')
    time.sleep(6)
    adb('logcat', '-c')
    switch_off_and_watch('case3')

    # 4. Control: the power key with nothing locked in front.
    print('=== 4: power key with the home screen in front (control) ===')
    screen_on()
    sh('input keyevent KEYCODE_HOME')
    time.sleep(3)
    sh(f'am force-stop {PKG}')
    time.sleep(2)
    adb('logcat', '-c')
    switch_off_and_watch('case4')

    print(sh(f'logcat -d | grep -E "START u0.*{PKG}" | tail -20'))


main()
