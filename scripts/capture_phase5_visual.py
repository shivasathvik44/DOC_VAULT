#!/usr/bin/env python3
"""Capture ONLY com.vault.visual: separate UID, in-memory fictional data, no real vault access.

Build with -PvaultVisualHarness=true. Never alters the normal app's secure-window flags.
Only task-owned emulator serials are accepted. Android animations are explicitly enabled.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--serial', required=True)
p.add_argument('--adb', default='adb')
p.add_argument('--output', type=Path, required=True)
p.add_argument('--mode', choices=['screens', 'motion', 'reveal'], default='screens')
a = p.parse_args()
if not a.serial.startswith('emulator-'):
    p.error('Only a task-owned disposable emulator is supported.')
a.output.mkdir(parents=True, exist_ok=True)
package = 'com.vault.visual'
base = [a.adb, '-s', a.serial]


def run(*args):
    return subprocess.check_output(base + list(args), timeout=40).decode(errors='replace')


def tree():
    run('shell', 'uiautomator', 'dump', '/sdcard/vault-p5-visual.xml')
    return ET.fromstring(run('shell', 'cat', '/sdcard/vault-p5-visual.xml'))


def find(value, attribute='text'):
    for node in tree().iter('node'):
        if node.get(attribute) == value and node.get('package') == package:
            bounds = list(map(int, re.findall(r'\d+', node.get('bounds', ''))))
            if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                return node
    raise AssertionError(f'Expected synthetic UI {attribute}: {value}')


def center(node):
    l, t, r, b = map(int, re.findall(r'\d+', node.get('bounds')))
    return str((l+r)//2), str((t+b)//2)


def tap(value, attribute='text'):
    run('shell', 'input', 'tap', *center(find(value, attribute)))
    time.sleep(.45)  # Host demonstration pacing; no delay is added to the application.


def nav(route):
    tap('nav-' + route, 'resource-id')


def start(scene='app', dark=False, font=1):
    run('shell', 'am', 'force-stop', package)
    run('shell', 'am', 'start', '-W', '-n', package + '/com.vault.visual.VisualActivity',
        '--es', 'scene', scene, '--ez', 'dark', str(dark).lower(), '--ef', 'fontScale', str(font))
    time.sleep(.7)
    if scene == 'app':
        find('Your wallet')


def capture(name, include_xml=True):
    focus = run('shell', 'dumpsys', 'window', 'displays')
    assert any('mCurrentFocus=' in line and package in line for line in focus.splitlines()), 'Refusing capture outside synthetic app'
    if include_xml:
        root = tree()
        ET.ElementTree(root).write(a.output / (name + '.xml'), encoding='utf-8', xml_declaration=True)
    with (a.output / (name + '.png')).open('wb') as f:
        subprocess.run(base + ['exec-out', 'screencap', '-p'], stdout=f, check=True, timeout=30)
    print(name, flush=True)


def scroll_to(text):
    for _ in range(8):
        try:
            node = find(text)
            bottom = int(re.findall(r'\d+', node.get('bounds'))[-1])
            size = re.findall(r'(\d+)x(\d+)', run('shell', 'wm', 'size'))[-1]
            if bottom < int(size[1]) - 300:
                return node
        except AssertionError:
            pass
        run('shell', 'input', 'swipe', '540', '1750', '540', '850', '350')
    raise AssertionError('Synthetic item not reachable: ' + text)


def screens():
    start(); capture('wallet-light-collapsed')
    tap('Aadhaar Card'); capture('wallet-light-expanded')
    tap('Degree Certificate'); capture('wallet-switch-expanded')
    tap('Degree Certificate')
    scroll_to('Recently added'); run('shell', 'input', 'swipe', '540', '1750', '540', '1350', '350'); capture('recently-added')
    nav('library'); capture('library-grid')
    tap('Switch to list view', 'content-desc'); capture('library-list')
    tap('Switch to grid view', 'content-desc')
    tap('Education'); capture('education')
    tap('B.Tech'); capture('btech')
    nav('wallet'); nav('library')
    # The Library tab preserves nested navigation, so use the contextual parent action.
    tap('Back to parent collection', 'content-desc')
    tap('Back to parent collection', 'content-desc')
    scroll_to('Other Documents'); tap('Other Documents'); capture('other-documents')
    nav('settings'); capture('settings')
    scroll_to('App lock'); capture('settings-security')
    nav('wallet')
    tap('Open search', 'content-desc'); capture('search-expanded')
    run('shell', 'input', 'text', 'PAN'); capture('search-results')
    tap('Close search', 'content-desc')
    tap('nav-add-button', 'resource-id'); capture('quick-actions')
    tap('Import PDF'); tap('Select sample PDF'); capture('import-organization')
    start(); tap('Aadhaar Card'); tap('Show document'); capture('fictional-document-preview')
    start(dark=True); capture('wallet-dark-collapsed')
    tap('Aadhaar Card'); capture('wallet-dark-expanded')
    nav('library'); capture('library-dark')
    nav('settings'); capture('settings-dark')
    start('lock'); capture('lock-light')
    start('lock', dark=True); capture('lock-dark')
    for scene in ['wallet-skeleton', 'library-skeleton', 'settings-skeleton']:
        start(scene); capture(scene, include_xml=False)
    start(font=1.6); capture('wallet-large-font')
    nav('library'); capture('library-large-font')
    for size, suffix in [('945x1920', '360dp'), ('1024x2332', '390dp'), ('1920x1080', 'landscape')]:
        run('shell', 'wm', 'size', size)
        start(); capture('wallet-' + suffix)
        nav('library'); capture('library-' + suffix)
    run('shell', 'wm', 'size', '840x1920')
    try:
        start(); capture('wallet-narrow-320dp')
        nav('library'); capture('library-narrow-320dp')
    finally:
        run('shell', 'wm', 'size', '1080x2332')

    inventory = run('shell', 'cmd', 'overlay', 'list')
    original = re.findall(r'\[x\] (com\.android\.internal\.systemui\.navbar\.\S+)', inventory)
    result = dict(original_enabled=original, supported='com.android.internal.systemui.navbar.threebutton' in inventory)
    if result['supported'] and original:
        try:
            run('shell', 'cmd', 'overlay', 'enable-exclusive', '--category', 'com.android.internal.systemui.navbar.threebutton')
            start(); capture('wallet-three-button')
            result['navigation_mode'] = run('shell', 'settings', 'get', 'secure', 'navigation_mode').strip()
            result['enabled_overlay'] = re.findall(r'\[x\] (com\.android\.internal\.systemui\.navbar\.\S+)', run('shell', 'cmd', 'overlay', 'list'))
        finally:
            run('shell', 'cmd', 'overlay', 'enable-exclusive', '--category', original[0])
            result['restored_enabled'] = re.findall(r'\[x\] (com\.android\.internal\.systemui\.navbar\.\S+)', run('shell', 'cmd', 'overlay', 'list'))
    (a.output / 'three-button-verification.json').write_text(json.dumps(result, indent=2)+'\n')


def record(name, actions):
    remote = '/sdcard/vault-phase5-' + name + '.mp4'
    with (a.output / (name + '-screenrecord.log')).open('wb') as log:
        recorder = subprocess.Popen(base + ['shell', 'screenrecord', '--size', '540x1166', '--bit-rate', '5000000', '--time-limit', '80', remote], stdout=log, stderr=subprocess.STDOUT)
        began = time.monotonic()
        events = []
        time.sleep(1)
        def event(label, action):
            # Resolve geometry before noting the event; frame strips are indexed to input time.
            events.append(dict(label=label, seconds=time.monotonic()-began))
            action()
            time.sleep(.65)
        try:
            actions(event)
            time.sleep(1.5)  # Retain the settled state after the last transition.
        finally:
            pid = run('shell', 'pidof', 'screenrecord').strip()
            if pid and all(part.isdigit() for part in pid.split()):
                run('shell', 'kill', '-2', *pid.split())
            recorder.wait(timeout=20)
        subprocess.run(base + ['pull', remote, str(a.output / (name + '.mp4'))], check=True, stdout=subprocess.DEVNULL)
        run('shell', 'rm', '-f', remote)
        (a.output / (name + '-events.json')).write_text(json.dumps(events, indent=2)+'\n')


def motion():
    start()
    def journeys(event):
        for label, value, attr in [
            ('card-expand', 'Aadhaar Card', 'text'),
            ('card-collapse', 'Aadhaar Card', 'text'),
            ('card-expand-again', 'Aadhaar Card', 'text'),
            ('switch-expanded-card', 'Degree Certificate', 'text'),
            ('wallet-to-library', 'nav-library', 'resource-id'),
            ('library-to-settings', 'nav-settings', 'resource-id'),
            ('settings-to-wallet', 'nav-wallet', 'resource-id'),
            ('search-expand', 'Open search', 'content-desc'),
            ('search-collapse', 'Close search', 'content-desc'),
            ('quick-action-open', 'nav-add-button', 'resource-id'),
        ]:
            node = find(value, attr)
            event(label, lambda node=node: run('shell', 'input', 'tap', *center(node)))
        event('quick-action-dismiss', lambda: run('shell', 'input', 'keyevent', '4'))
        tap('Degree Certificate')  # Collapse before opening edit-order.
        tap('Edit order')
        handle = find('Drag to reorder Aadhaar Card', 'content-desc')
        x, y = map(int, center(handle))
        def drag():
            run('shell', 'input', 'motionevent', 'DOWN', str(x), str(y)); time.sleep(.75)
            for step in range(1, 16):
                run('shell', 'input', 'motionevent', 'MOVE', str(x), str(y + step*24))
                time.sleep(.016)
            run('shell', 'input', 'motionevent', 'UP', str(x), str(y+360))
        event('drag-reorder', drag)
        tap('Done')
        tap('Aadhaar Card')
        node = find('Show document')
        event('document-open', lambda: run('shell', 'input', 'tap', *center(node)))
        node = find('Close document preview', 'content-desc')
        event('document-close', lambda: run('shell', 'input', 'tap', *center(node)))
    run('shell', 'dumpsys', 'gfxinfo', package, 'reset')
    record('interactions', journeys)
    (a.output / 'gfxinfo-normal-animations.txt').write_text(run('shell', 'dumpsys', 'gfxinfo', package, 'framestats'))
    reveal()


def reveal():
    start('skeleton-transition')
    record('controlled-skeleton-reveal', lambda event: event('controlled-loading-release', lambda: run('shell', 'input', 'tap', '540', '600')))


ime_before = run('shell', 'settings', 'get', 'secure', 'show_ime_with_hard_keyboard').strip()
run('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', '1')
for key in ['window_animation_scale', 'transition_animation_scale', 'animator_duration_scale']:
    run('shell', 'settings', 'put', 'global', key, '1')
run('shell', 'wm', 'size', '1080x2332')
try:
    if a.mode == 'screens': screens()
    elif a.mode == 'reveal': reveal()
    else: motion()
    (a.output / ('capture-' + a.mode + '.json')).write_text(json.dumps(dict(
        application_id=package, synthetic_in_memory_only=True, source_set='app/src/visual',
        android_animation_scales={key: run("shell", "settings", "get", "global", key).strip() for key in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"]}, reference_aspect_display='1080x2332 at 420dpi',
        normal_vault_secure_flags_unchanged=True, mode=a.mode,
    ), indent=2)+'\n')
finally:
    run('shell', 'wm', 'size', 'reset')
    if ime_before == 'null':
        run('shell', 'settings', 'delete', 'secure', 'show_ime_with_hard_keyboard')
    else:
        run('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', ime_before)
    run('shell', 'rm', '-f', '/sdcard/vault-p5-visual.xml')
