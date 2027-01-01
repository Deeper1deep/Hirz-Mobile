#!/usr/bin/env python3
"""Photograph Habla: the Today screen and the appearance settings, light and dark,
and the launcher icon. Nothing is changed in the app; it is only opened and read.
"""
import os
import re
import subprocess
import time

PKG = 'com.deeper.habla'
OUT = 'gate/habla'


def adb(*args, timeout=120):
    return subprocess.run(['adb', *args], stdin=subprocess.DEVNULL,
                          capture_output=True, text=True, timeout=timeout).stdout


def sh(command, timeout=120):
    return adb('shell', command, timeout=timeout)


def dump():
    xml = ''
    for _ in range(3):
        sh('uiautomator dump /sdcard/ui.xml >/dev/null 2>&1')
        xml = sh('cat /sdcard/ui.xml')
        if "isn't responding" in xml:
            # The emulator's launcher is slow enough to be flagged: kill it so its
            # dialog goes away, then read again.
            sh('am force-stop com.google.android.apps.nexuslauncher')
            time.sleep(2)
            continue
        return xml
    return xml


def shot(name):
    os.makedirs(OUT, exist_ok=True)
    with open(f'{OUT}/{name}.png', 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'],
                               stdin=subprocess.DEVNULL, capture_output=True,
                               timeout=120).stdout)
    print('SHOT', name)


def tap(xml, pattern, scrolls=0):
    for attempt in range(scrolls + 1):
        for node in re.findall(r'<node[^>]*>', xml):
            text = re.search(r'text="([^"]*)"', node)
            desc = re.search(r'content-desc="([^"]*)"', node)
            label = (text.group(1) if text else '') + '|' + (desc.group(1) if desc else '')
            if re.search(pattern, label, re.IGNORECASE):
                bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
                if not bounds:
                    continue
                left, top, right, bottom = (int(bounds.group(i)) for i in range(1, 5))
                sh(f'input tap {(left + right) // 2} {(top + bottom) // 2}')
                time.sleep(2.5)
                return True
        sh('input swipe 540 1500 540 700 300')
        time.sleep(1.5)
        xml = dump()
    return False


def texts(xml):
    return re.findall(r'(?:text|content-desc)="([^"]+)"', xml)


def launch():
    sh(f'am force-stop {PKG}')
    sh(f'am start -W -n {PKG}/.app.MainActivity')
    time.sleep(7)


def main():
    adb('root')
    adb('wait-for-device', timeout=180)
    time.sleep(4)
    sh(f'cmd locale set-app-locales {PKG} --locales ar')
    time.sleep(2)

    print('=== light ===')
    sh('cmd uimode night no')
    time.sleep(3)
    launch()
    xml = dump()
    print('TODAY-LIGHT texts:', texts(xml)[:24])
    shot('today-light')

    print('=== settings, light ===')
    if tap(xml, '^(إعدادات|الإعدادات|Ajustes|Settings|⚙)\\|'):
        xml = dump()
        print('SETTINGS-LIGHT texts:', texts(xml)[:30])
        shot('settings-light')
    else:
        print('SETTINGS: no settings entry found on the Today screen')

    print('=== dark ===')
    sh('cmd uimode night yes')
    time.sleep(4)
    launch()
    xml = dump()
    print('TODAY-DARK texts:', texts(xml)[:24])
    shot('today-dark')

    print('=== settings, dark ===')
    if tap(xml, '^(إعدادات|الإعدادات|Ajustes|Settings|⚙)\\|'):
        xml = dump()
        print('SETTINGS-DARK texts:', texts(xml)[:30])
        shot('settings-dark')

    print('=== the launcher icon ===')
    sh('cmd uimode night no')
    time.sleep(2)
    sh('input keyevent KEYCODE_HOME')
    time.sleep(3)
    # The app drawer, where the icon can actually be seen on a fresh install.
    sh('input keyevent 246')          # KEYCODE_ALL_APPS
    time.sleep(4)
    xml = dump()
    if 'Habla' not in ' '.join(texts(xml)):
        sh('input swipe 540 2000 540 300 400')
        time.sleep(4)
        xml = dump()
    print('DRAWER texts:', texts(xml)[:30])
    shot('launcher')


main()
