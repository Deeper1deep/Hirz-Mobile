#!/usr/bin/env python3
"""Does starting Hirz's lock screen wake a phone that is switched off?

That is the whole question. If the display comes on when the lock activity is
started while the phone is asleep, then every start of the lock screen lights the
phone, and anything that starts it again while the phone is off keeps the keyguard
up and lit.

No app state is needed for this: the activity is started directly, as root.
The control is the same start with an ordinary app, which must not wake anything.
"""
import os
import subprocess
import time

PKG = 'com.deeper.hirz'
GATE = f'{PKG}/.lock.LockGateActivity'
LOCK = f'{PKG}/.lock.LockActivity'
BOX = '60,420,1020,1780'
OUT = 'gate/sleep'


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


def shot(name):
    os.makedirs(OUT, exist_ok=True)
    with open(f'{OUT}/{name}.png', 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'],
                               stdin=subprocess.DEVNULL, capture_output=True,
                               timeout=90).stdout)


def asleep():
    sh('input keyevent KEYCODE_SLEEP')
    time.sleep(3)
    state = wakefulness()
    print('  after the power key:', state)
    return state


def main():
    adb('root')
    adb('wait-for-device', timeout=120)
    time.sleep(4)
    sh(f'settings put system screen_off_timeout 15000')
    sh('svc power stayon false')

    print('=== control: an ordinary app started while the phone is off ===')
    before = asleep()
    sh('am start -W -a android.settings.SETTINGS')
    time.sleep(4)
    after = wakefulness()
    print(f'CONTROL: asleep before={before} after starting Settings={after}')
    shot('control-after-settings-start')

    print('=== the gate started while the phone is off ===')
    before = asleep()
    start = sh(f'am start -W -n {GATE} --es {PKG}.extra.PACKAGE com.android.settings '
               f'--eia {PKG}.extra.BOX {BOX}')
    time.sleep(4)
    after = wakefulness()
    print(f'GATE: asleep before={before} after starting the gate={after}')
    print('  am start said:', start.strip().replace('\n', ' | ')[:200])
    shot('gate-after-start')

    print('=== the full-screen lock started while the phone is off ===')
    before = asleep()
    start = sh(f'am start -W -n {LOCK} --es {PKG}.extra.PACKAGE com.android.settings')
    time.sleep(4)
    after = wakefulness()
    print(f'LOCK: asleep before={before} after starting the lock={after}')
    print('  am start said:', start.strip().replace('\n', ' | ')[:200])
    shot('lock-after-start')

    print('=== the lock still shows when the screen is on ===')
    sh('input keyevent KEYCODE_WAKEUP')
    time.sleep(2)
    sh('wm dismiss-keyguard')
    time.sleep(2)
    sh(f'am start -W -n {GATE} --es {PKG}.extra.PACKAGE com.android.settings '
       f'--eia {PKG}.extra.BOX {BOX}')
    time.sleep(4)
    sh('uiautomator dump /sdcard/ui.xml >/dev/null 2>&1')
    import re
    found = re.findall(r'(?:text|content-desc)="([^"]+)"', sh('cat /sdcard/ui.xml'))[:16]
    print('AWAKE: in front', wakefulness(), 'top',
          sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[:110])
    print('AWAKE: lock screen texts', found)
    shot('awake-with-lock')

    print('=== a second gate start, to show a repeat ===')
    before = asleep()
    sh(f'am start -W -n {GATE} --es {PKG}.extra.PACKAGE com.android.settings '
       f'--eia {PKG}.extra.BOX {BOX}')
    time.sleep(4)
    print(f'REPEAT: asleep before={before} after the second start={wakefulness()}')
    print(sh(f'logcat -d | grep -E "START u0.*{PKG}" | tail -10'))


main()
