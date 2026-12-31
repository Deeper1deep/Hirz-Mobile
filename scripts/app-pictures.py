"""Drives Hirz itself on a rooted emulator and photographs the screens a change touched.

The app window is FLAG_SECURE, so pictures come from the emulator's own camera. The saved
state is written directly, so each run starts from the same place.
"""
import base64, glob, hashlib, io, json, os, re, shutil, subprocess, time
import xml.etree.ElementTree as ET
from html import escape
from PIL import Image

PKG = 'com.deeper.hirz'
PIN = '4826'
OUT = 'gate/app'


def adb(*args, timeout=30):
    try:
        return subprocess.run(['adb', *args], capture_output=True, text=True, timeout=timeout,
                              stdin=subprocess.DEVNULL).stdout
    except subprocess.TimeoutExpired:
        return ''


def sh(command):
    return adb('shell', command)


strings = {e.get('name'): (e.text or '').replace('\\', '')
           for e in ET.parse('app/src/main/res/values-ar/strings.xml').getroot() if e.tag == 'string'}


def nodes():
    sh('rm -f /sdcard/ui.xml')
    sh('uiautomator dump /sdcard/ui.xml')
    try:
        return list(ET.fromstring(sh('cat /sdcard/ui.xml')).iter('node'))
    except ET.ParseError:
        return []


def find(label):
    for node in nodes():
        if label in (node.get('text'), node.get('content-desc')):
            left, top, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
            return (left + right) // 2, (top + bottom) // 2
    return None


def tap(label, scrolls=4, wait=2.5):
    for attempt in range(scrolls + 1):
        at = find(label)
        if at:
            sh('input tap %d %d' % at)
            time.sleep(wait)
            return True
        sh('input swipe 540 1700 540 900 300')
        time.sleep(1)
    print('NOT FOUND:', label)
    return False


def shoot(name):
    host = os.path.abspath(OUT + '/host')
    shutil.rmtree(host, ignore_errors=True)
    os.makedirs(host)
    adb('emu', 'screenrecord', 'screenshot', host)
    time.sleep(2)
    files = glob.glob(host + '/*.png')
    texts = [n.get('text') or n.get('content-desc') for n in nodes()]
    print(name, 'texts:', ' | '.join(t for t in texts if t))
    if not files:
        print(name, 'no host screenshot')
        return
    full = Image.open(files[0]).convert('RGB')
    out = io.BytesIO()
    full.resize((360, round(360 * full.height / full.width))).quantize(64).save(out, 'PNG', optimize=True)
    data = out.getvalue()
    open(f'{OUT}/{name}.png', 'wb').write(data)
    text = base64.b64encode(data).decode()
    for i in range(0, len(text), 4000):
        print(f'PNG:{name}:{text[i:i + 4000]}')


def seed(state):
    salt = bytes(range(16))
    key = hashlib.pbkdf2_hmac('sha256', PIN.encode(), salt, 120000, 32).hex()
    state = dict(state, pinHash=f'pbkdf2$120000${base64.b64encode(salt).decode()}${key}')
    xml = ('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
           f'<string name="state">{escape(json.dumps(state), quote=True)}</string>\n</map>\n')
    open(f'{OUT}/state.xml', 'w').write(xml)
    sh(f'am force-stop {PKG}')
    adb('push', f'{OUT}/state.xml', '/data/local/tmp/state.xml')
    owner = sh(f'stat -c %U /data/data/{PKG}').strip()
    prefs = f'/data/data/{PKG}/shared_prefs'
    sh(f'mkdir -p {prefs} && cp /data/local/tmp/state.xml {prefs}/hirz.state.xml && '
       f'chown -R {owner}:{owner} {prefs} && restorecon -R {prefs}')


def open_app():
    sh(f'am force-stop {PKG}')
    sh(f'am start -W -n {PKG}/.MainActivity')
    time.sleep(6)
    for digit in PIN:
        tap(digit, scrolls=0, wait=0.5)
    tap(strings['pin_confirm'] if 'pin_confirm' in strings else 'تأكيد الرمز', scrolls=0)
    time.sleep(4)


def state():
    return sh(f'cat /data/data/{PKG}/shared_prefs/hirz.state.xml').replace('&quot;', '"')


os.makedirs(OUT, exist_ok=True)
adb('root')
adb('wait-for-device', timeout=60)
sh(f'pm clear {PKG}')
for permission in ('ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION'):
    sh(f'pm grant {PKG} android.permission.{permission}')
sh('cmd location set-location-enabled true')
sh(f'cmd locale set-app-locales {PKG} --locales ar')
adb('emu', 'geo', 'fix', '31.2357', '30.0444')

seed({
    'locked': ['com.android.chrome', 'com.google.android.youtube'],
    # As an older version saved it: a bare name.
    'trustedWifi': ['Old network'],
    'places': [
        {'label': 'المكتب', 'lat': 30.0444, 'lng': 31.2357, 'radius': 150},
        {'label': 'البيت', 'lat': 30.1, 'lng': 31.3, 'radius': 200, 'apps': ['com.android.chrome']},
    ],
})
open_app()
tap(strings['nav_security'])
tap(strings['wifi_title'])
shoot('wifi-1-before')
if tap(strings['wifi_verify_current']):
    shoot('wifi-2-picker')
    tap('Chrome')
    tap(strings['save'])
shoot('wifi-3-verified')
print('saved wifi:', re.search(r'"trustedWifi":(\[.*?\]),"places"', state()) and
      re.search(r'"trustedWifi":(\[.*?\]),"places"', state()).group(1))

sh('input keyevent 4')
time.sleep(2)
tap(strings['places_title'])
shoot('places-1-list')
if tap(strings['trust_apps_named'].replace('%1$s', 'المكتب')):
    shoot('places-2-picker')
    tap(strings['cancel'])

# A made-up position from a test provider: the app must refuse to save it.
sh('appops set com.android.shell android:mock_location allow')
sh('cmd location providers add-test-provider network')
sh('cmd location providers set-test-provider-enabled network true')
feed = ('for i in $(seq 1 40); do cmd location providers set-test-provider-location network '
        '--location 30.2,31.4 --accuracy 5; sleep 0.5; done')
feeding = subprocess.Popen(['adb', 'shell', feed], stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL)
if tap(strings['place_add'], wait=4):
    sh('input swipe 540 900 540 1700 300')
    time.sleep(2)
    shoot('places-3-mock')
print('places saved:', state().count('"label"'), '(2 expected)')
feeding.kill()
sh('cmd location providers remove-test-provider network')
print(sh(f'logcat -d | grep -E "AndroidRuntime|{PKG}.*Exception" | tail -15'))
