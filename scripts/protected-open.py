#!/usr/bin/env python3
"""Open a protected app from cold and see whether the owner lands in it.

The report from his phone: the first open throws him out, and the second one works.
This walks that path once, slowly, printing what is in front at each step, so the
answer is either "he lands in the app" or the exact moment he does not.

Run after scripts/app-pictures.py, which sets the app up and locks Chrome.
"""
import re
import subprocess
import time

PKG = 'com.deeper.hirz'
TARGETS = ['com.android.settings', 'com.google.android.youtube']
PIN = '1234'


def adb(*args, timeout=90):
    return subprocess.run(['adb', *args], stdin=subprocess.DEVNULL,
                          capture_output=True, text=True, timeout=timeout).stdout


def sh(command, timeout=90):
    return adb('shell', command, timeout=timeout)


def top():
    line = sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()
    found = re.search(r'[a-z][a-z0-9_.]+/[A-Za-z0-9_.]+', line)
    return found.group(0) if found else line[:80]


def dump():
    """The page as it stands, with the emulator's own 'isn't responding' box out of the way."""
    for _ in range(3):
        sh('uiautomator dump /sdcard/ui.xml >/dev/null 2>&1')
        xml = sh('cat /sdcard/ui.xml')
        if "isn't responding" in xml or 'Wait' in xml:
            tap_node(xml, '^Wait\\|')
            time.sleep(2)
            continue
        return xml
    return xml


def tap_node(xml, pattern):
    """Taps the centre of the first node whose text or description matches."""
    for node in re.findall(r'<node[^>]*>', xml):
        text = re.search(r'text="([^"]*)"', node)
        desc = re.search(r'content-desc="([^"]*)"', node)
        label = (text.group(1) if text else '') + '|' + (desc.group(1) if desc else '')
        if re.search(pattern, label):
            bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if not bounds:
                continue
            left, top_y, right, bottom = (int(bounds.group(i)) for i in range(1, 5))
            x, y = (left + right) // 2, (top_y + bottom) // 2
            sh(f'input tap {x} {y}')
            return True
    return False


def open_once(target):
    sh(f'am force-stop {target}')
    time.sleep(2)
    print(f'--- {target}: before the open, in front:', top())
    sh(f'monkey -p {target} -c android.intent.category.LAUNCHER 1')
    seen = []
    for _ in range(12):
        time.sleep(1)
        seen.append(top())
        if any('hirz' in item for item in seen):
            break
    print(f'{target}: in front after the cold open, second by second:', seen)
    if not any('hirz' in item for item in seen):
        print(f'VERDICT {target}: no lock screen appeared')
        return
    xml = dump()
    print(f'{target}: lock screen texts:', re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:16])
    # The disguise is the first screen: a long press on its title reveals the pad.
    for node in re.findall(r'<node[^>]*>', xml):
        label = re.search(r'text="([^"]*)"', node)
        if label and 'تعذّر فتح هذا' in label.group(1):
            bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if bounds:
                left, top_y, right, bottom = (int(bounds.group(i)) for i in range(1, 5))
                x, y = (left + right) // 2, (top_y + bottom) // 2
                sh(f'input swipe {x} {y} {x} {y} 1200')
                time.sleep(4)
                xml = dump()
                print(f'{target}: texts after the long press:',
                      re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:16])
            break
    for digit in PIN:
        tap_node(xml, f'^{digit}\\|')
        time.sleep(0.4)
    tap_node(dump(), 'تأكيد الرمز')
    time.sleep(3)
    after = top()
    print(f'{target}: in front after the code:', after)
    if target in after:
        print(f'VERDICT {target}: PASS - opened once, landed in the app')
    else:
        print(f'VERDICT {target}: FAIL - after the code he is not in the app')


def main():
    adb('root')
    adb('wait-for-device', timeout=120)
    time.sleep(3)
    # The lock is raised by the service, so it has to be on before anything is opened.
    sh(f'settings --user 0 put secure enabled_accessibility_services {PKG}/{PKG}.service.HirzAccessibilityService')
    sh('settings --user 0 put secure accessibility_enabled 1')
    time.sleep(3)
    print('service enabled:', sh('settings get secure enabled_accessibility_services').strip())
    for target in TARGETS:
        open_once(target)
    print('TRACE ' + sh(f'cat /data/data/{PKG}/files/camera-log/intruder-camera.txt 2>/dev/null '
                        f'| tail -14').replace('\n', ' | ')[:1400])


main()
