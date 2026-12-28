#!/usr/bin/env python3
"""Synthetic, out-of-process Overview check. Never run against a personal device.

Requires the normal debug APK on a disposable emulator with Android PIN 246810.
No authenticator double or app bypass is used. The fixed PIN is a test fixture,
not a credential in the application. The script refuses physical-device serials.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--serial', required=True)
parser.add_argument('--adb', default='adb')
parser.add_argument('--output', type=Path, required=True)
args = parser.parse_args()
if not args.serial.startswith('emulator-'):
    parser.error('Only a disposable emulator serial is accepted.')
args.output.parent.mkdir(parents=True, exist_ok=True)


def run(*command):
    return subprocess.check_output([args.adb, '-s', args.serial, *command], timeout=30).decode(errors='replace')


def tree():
    for attempt in range(3):
        try:
            run('shell', 'uiautomator', 'dump', '/sdcard/vault-phase4-ui.xml')
            return ET.fromstring(run('shell', 'cat', '/sdcard/vault-phase4-ui.xml'))
        except (subprocess.SubprocessError, ET.ParseError):
            if attempt == 2:
                raise
            time.sleep(1)


def tap(node):
    left, top, right, bottom = map(int, re.findall(r'\d+', node.attrib['bounds']))
    run('shell', 'input', 'tap', str((left + right) // 2), str((top + bottom) // 2))


def await_text(text):
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline:
        root = tree()
        for node in root.iter('node'):
            if node.attrib.get('text') == text:
                return root, node
    raise AssertionError(f'Expected public UI label: {text}')


def screenshot(path):
    with path.open('wb') as output:
        subprocess.run([args.adb, '-s', args.serial, 'exec-out', 'screencap', '-p'], stdout=output, check=True, timeout=30)


run('shell', 'am', 'force-stop', 'com.vault.prototype')
run('shell', 'am', 'start', '-W', '-n', 'com.vault.prototype/com.vault.MainActivity')
_, button = await_text('Use device screen lock')
tap(button)
time.sleep(.5)
root = tree()
enter = next((n for n in root.iter('node') if n.attrib.get('resource-id') == 'com.android.systemui:id/key_enter'), None)
if enter is not None:
    for digit in '246810':
        tap(next(n for n in root.iter('node') if n.attrib.get('text') == digit and n.attrib.get('package') == 'com.android.systemui'))
    tap(enter)
else:
    field = next(n for n in root.iter('node') if n.attrib.get('resource-id') in ('com.android.systemui:id/lockPassword', 'com.android.settings:id/password_entry'))
    tap(field)
    run('shell', 'input', 'text', '246810')
    run('shell', 'input', 'keyevent', '66')
await_text('Your wallet')
run('shell', 'input', 'keyevent', '187')
time.sleep(1)
focus = run('shell', 'dumpsys', 'window', 'displays')
assert any('mCurrentFocus=' in line and 'launcher' in line for line in focus.splitlines())
# The previous instrumentation task can initially be centered on API37. Identify the actual
# Vault task, then scroll Overview rather than treating an unrelated blank task as evidence.
centered_vault_task = False
for attempt in range(12):
    root = tree()
    screen = list(map(int, re.findall(r'\d+', next(root.iter('node')).attrib['bounds'])))
    width = screen[2]
    snapshots = [n for n in root.iter('node') if n.attrib.get('resource-id', '').endswith(':id/snapshot')]
    vault = next((n for n in snapshots if n.attrib.get('content-desc') == 'Vault.'), None)
    if vault is None:
        # Overview can begin on the oldest retained instrumentation task. Move toward newer tasks.
        run('shell', 'input', 'swipe', str(int(width*.8)), '800', str(int(width*.2)), '800', '350')
        time.sleep(.6)
        continue
    left, top, right, bottom = map(int, re.findall(r'\d+', vault.attrib['bounds']))
    center = (left + right) / 2
    if 0 <= left < right <= width and abs(center - width / 2) < width * .2:
        centered_vault_task = True
        break
    start, end = ((.8, .2) if center > width / 2 else (.2, .8))
    run('shell', 'input', 'swipe', str(int(width*start)), str((top+bottom)//2), str(int(width*end)), str((top+bottom)//2), '350')
    time.sleep(.6)
assert centered_vault_task, 'Vault task must be centered before recording the snapshot'
screenshot(args.output.with_suffix('.png'))
run('shell', 'am', 'start', '-n', 'com.vault.prototype/com.vault.MainActivity')
root, _ = await_text('Your vault is locked')
assert not any(n.attrib.get('text') == 'Your wallet' for n in root.iter('node'))
result = dict(native_device_credential_unlock=True, launcher_focused_in_overview=True, fresh_vault_unlock_required_on_return=True, normal_application_without_instrumentation=True, centered_actual_vault_task=True)
args.output.write_text(json.dumps(result, indent=2) + '\n')
run('shell', 'rm', '-f', '/sdcard/vault-phase4-ui.xml')
print(json.dumps(result))
