#!/usr/bin/env python3
"""Photograph the About page, where he is named as the developer.

Run after scripts/app-pictures.py, which sets the app up and leaves it open.
The proof is the page's own text: the developer row and the handle beside it.
"""
import os
import re
import subprocess
import time

PKG = 'com.deeper.hirz'
OUT = 'gate/about'
PIN = '1234'


def adb(*args, timeout=90):
    return subprocess.run(['adb', *args], stdin=subprocess.DEVNULL,
                          capture_output=True, text=True, timeout=timeout).stdout


def sh(command, timeout=90):
    return adb('shell', command, timeout=timeout)


def dump():
    sh('uiautomator dump /sdcard/ui.xml >/dev/null 2>&1')
    return sh('cat /sdcard/ui.xml')


def tap(xml, pattern, scrolls=3):
    for attempt in range(scrolls + 1):
        for node in re.findall(r'<node[^>]*>', xml):
            text = re.search(r'text="([^"]*)"', node)
            desc = re.search(r'content-desc="([^"]*)"', node)
            label = (text.group(1) if text else '') + '|' + (desc.group(1) if desc else '')
            if re.search(pattern, label):
                bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
                if not bounds:
                    continue
                left, top_y, right, bottom = (int(bounds.group(i)) for i in range(1, 5))
                sh(f'input tap {(left + right) // 2} {(top_y + bottom) // 2}')
                time.sleep(2)
                return True
        sh('input swipe 540 1500 540 700 300')
        time.sleep(1.5)
        xml = dump()
    return False


def main():
    adb('root')
    adb('wait-for-device', timeout=120)
    time.sleep(3)
    sh(f'am force-stop {PKG}')
    sh(f'am start -W -n {PKG}/.MainActivity')
    time.sleep(7)
    xml = dump()
    if 'تأكيد الرمز' in xml or 'الرمز' in xml:
        for digit in PIN:
            tap(xml, f'^{digit}\\|', scrolls=0)
            xml = dump()
        tap(xml, 'تأكيد الرمز', scrolls=0)
        time.sleep(4)
        xml = dump()
    print('ABOUT: first screen texts:', re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:20])
    if not tap(xml, 'الأمان'):
        print('ABOUT: could not reach the security page; on screen:',
              re.findall(r'(?:text|content-desc)="([^"]+)"', dump())[:20])
        return
    if not tap(dump(), 'عن حِرز'):
        print('ABOUT: could not reach the About page; on screen:',
              re.findall(r'(?:text|content-desc)="([^"]+)"', dump())[:20])
        return
    xml = dump()
    texts = re.findall(r'(?:text|content-desc)="([^"]+)"', xml)
    print('ABOUT texts:', texts[:24])
    print('ABOUT has the developer row:', any('المطوّر' in t for t in texts))
    print('ABOUT shows the handle:', any('@llil7y' in t for t in texts))
    os.makedirs(OUT, exist_ok=True)
    with open(f'{OUT}/about.png', 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'],
                               stdin=subprocess.DEVNULL, capture_output=True, timeout=90).stdout)


main()
