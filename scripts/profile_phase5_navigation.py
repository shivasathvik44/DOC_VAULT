#!/usr/bin/env python3
"""Profile normal Vault after real Android PIN verification on a disposable emulator.

Synthetic emulator PIN 246810 only. No app authenticator double or FLAG_SECURE change.
No screen recording runs during measurement. UI automation polling is not tap latency.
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
    parser.error('Only a task-owned disposable emulator is supported.')
args.output.mkdir(parents=True, exist_ok=True)
base = [args.adb, '-s', args.serial]
package = 'com.vault.prototype'


def run(*command):
    return subprocess.check_output(base + list(command), timeout=30).decode(errors='replace')


def tree():
    run('shell', 'uiautomator', 'dump', '/sdcard/vault-p5-profile.xml')
    return ET.fromstring(run('shell', 'cat', '/sdcard/vault-p5-profile.xml'))


def bounds(node):
    return list(map(int, re.findall(r'\d+', node.get('bounds', ''))))


def tap(node):
    l, t, r, b = bounds(node)
    run('shell', 'input', 'tap', str((l+r)//2), str((t+b)//2))


def await_text(text):
    until = time.monotonic()+25
    while time.monotonic() < until:
        root = tree()
        nodes = [n for n in root.iter('node') if n.get('text') == text]
        if nodes:
            return root, nodes[0]
    raise AssertionError('Expected normal-app UI: '+text)


for key in ['window_animation_scale', 'transition_animation_scale', 'animator_duration_scale']:
    run('shell', 'settings', 'put', 'global', key, '1')
run('shell', 'am', 'force-stop', package)
launch = run('shell', 'am', 'start', '-W', '-n', package+'/com.vault.MainActivity')
(args.output/'launch.txt').write_text(launch)
_, unlock = await_text('Use device screen lock')
tap(unlock)
root = tree()
enter = next((n for n in root.iter('node') if n.get('resource-id') == 'com.android.systemui:id/key_enter'), None)
if enter is not None:
    for digit in '246810':
        tap(next(n for n in root.iter('node') if n.get('text') == digit and n.get('package') == 'com.android.systemui'))
    tap(enter)
else:
    field = next(n for n in root.iter('node') if n.get('resource-id') in ['com.android.systemui:id/lockPassword', 'com.android.settings:id/password_entry'])
    tap(field)
    run('shell', 'input', 'text', '246810'); run('shell', 'input', 'keyevent', '66')
await_text('Your wallet')

def navigation(label):
    nodes = [n for n in tree().iter('node') if n.get('text') == label and n.get('package') == package and len(bounds(n)) == 4]
    assert nodes, 'Missing native floating tab: '+label
    tap(max(nodes, key=lambda n: bounds(n)[3]))
    time.sleep(.5)

# Exercise the requested normal-motion path and restore the synthetic vault's original preference.
navigation('Settings')
root, animation = await_text('Animation')
was_reduced = any(n.get('text') == 'Reduced motion' for n in root.iter('node'))
if was_reduced:
    tap(animation)
    await_text('Follow device settings')
navigation('Wallet')
run('shell', 'dumpsys', 'gfxinfo', package, 'reset')
for _ in range(4):
    for label in ['Library', 'Settings', 'Wallet']:
        navigation(label)
raw = run('shell', 'dumpsys', 'gfxinfo', package, 'framestats')
(args.output/'gfxinfo.txt').write_text(raw)
metrics = dict(application_id=package, genuine_android_device_credential=True, test_authenticator=False,
               screen_recording=False, application_motion_during_measurement='System', original_application_motion='Reduced' if was_reduced else 'System', navigation_switches=12, display=run('shell','wm','size').strip(),
               density=run('shell','wm','density').strip(), animation_scales={key: run('shell','settings','get','global',key).strip()
               for key in ['window_animation_scale','transition_animation_scale','animator_duration_scale']})
for name, pattern in [('frames',r'Total frames rendered: (\d+)'),('deadline_misses',r'Janky frames: (\d+)'),
                      ('p50_ms',r'50th percentile: (\d+)ms'),('p95_ms',r'95th percentile: (\d+)ms')]:
    match=re.search(pattern,raw)
    if match: metrics[name]=int(match.group(1))
header=None; samples=[]
for line in raw.splitlines():
    if line.startswith('Flags,'):header=line.rstrip(',').split(',');continue
    if header and re.match(r'^\d+,',line):
        values=line.rstrip(',').split(',')
        if len(values)!=len(header):continue
        row=dict(zip(header,map(int,values)))
        if row['Flags']==0 and 0<row.get('HandleInputStart',0)<row.get('SyncQueued',0):
            samples.append((row['SyncQueued']-row['HandleInputStart'])/1e6)
if samples:
    samples.sort();metrics['ui_prepare_ring_samples']=len(samples)
    metrics['ui_prepare_ring_p50_ms']=round(samples[len(samples)//2],3)
    metrics['ui_prepare_ring_p95_ms']=round(samples[int((len(samples)-1)*.95)],3)
metrics['measurement_limits']='Debug emulator; framestats is a bounded recent ring; UI automation polling is excluded from latency claims; no physical FPS claim.'
if was_reduced:
    navigation('Settings')
    _, animation = await_text('Animation')
    tap(animation)
    await_text('Reduced motion')
metrics['original_motion_restored'] = True
(args.output/'summary.json').write_text(json.dumps(metrics,indent=2)+'\n')
run('shell','am','force-stop',package)
run('shell','rm','-f','/sdcard/vault-p5-profile.xml')
print(json.dumps(metrics))
