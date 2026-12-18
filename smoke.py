import pathlib, subprocess, time, re, xml.etree.ElementTree as ET
screens = pathlib.Path('screens')
screens.mkdir(exist_ok=True)
pkg = 'io.github.theraghavraman.stillspace'
def adb(*args):
    return subprocess.check_output(['adb', *args])
def shell(cmd):
    return adb('shell', cmd).decode()
def launch():
    print(shell('am start -W -n '+pkg+'/.Main'))
    time.sleep(8)
def label(n):
    return n['text'] or n['content-desc']
def dump(name):
    (screens/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    shell('uiautomator dump /sdcard/window.xml')
    xml=adb('exec-out','cat','/sdcard/window.xml')
    (screens/(name+'.xml')).write_bytes(xml)
    return [n.attrib for n in ET.fromstring(xml).iter('node')]
def inspect(name):
    time.sleep(1)
    nodes=dump(name)
    # A freshly booted emulator sometimes shows "<app> isn't responding" for a system app.
    # It is not ours; wait it out so the test sees Stillspace instead of the dialog.
    for i in range(3):
        if not any("isn't responding" in label(n) for n in nodes): break
        print(name, 'dismissing system ANR dialog', flush=True)
        tap(nodes,'Wait')
        time.sleep(3)
        nodes=dump(name)
    print(name, [label(n) for n in nodes if label(n)],flush=True)
    return nodes
def has(nodes,text):
    return any(label(n)==text for n in nodes)
def on_screen(n,limit=2280):
    # Off-screen WebView nodes report empty bounds; content taps stay above the bottom nav (limit 2080).
    x,y,r,b=map(int,re.findall(r'\d+',n['bounds']))
    return b>y and r>x and (y+b)//2 < limit
def tap(nodes,text,prefix=False,limit=2280):
    n=next(n for n in nodes if on_screen(n,limit) and (label(n)==text or prefix and label(n).startswith(text+' ')))
    x,y,r,b=map(int,re.findall(r'\d+',n['bounds']))
    shell(f'input tap {(x+r)//2} {(y+b)//2}')
print(adb('install','Stillspace.apk'))
shell('logcat -c')
try:
    launch()
    nodes=inspect('launch')
    shell('input swipe 500 1600 500 650 500')
    nodes=inspect('setup')
    for i in range(3):
        if any(n['text']=='Skip for now' and on_screen(n) for n in nodes):
            tap(nodes,'Skip for now')
            break
        shell('input swipe 500 1600 500 600 400')
        nodes=inspect('scroll'+str(i))
    assert i < 3 and any(n['text']=='Skip for now' for n in nodes)
    nodes=inspect('today')
    assert any(n['text']=='Make time for you' for n in nodes)
    assert not any(n['text']=='Make it yours' for n in nodes)
    tap(nodes,'Breathe')
    nodes=inspect('breathing')
    tap(nodes,'Start')
    nodes=inspect('running')
    assert any(n['text'] in ('Stop','Pause') for n in nodes)
    tap(nodes,'Stop')
    # Sounds: reach it through the More menu, play a quick mix, stop it, then toggle one tile.
    nodes=inspect('stopped')
    tap(nodes,'More')
    nodes=inspect('more')
    tap(nodes,'Sounds',prefix=True)
    nodes=inspect('sounds')
    assert has(nodes,'Sounds for any moment') and has(nodes,'Silence')
    tap(nodes,'Thunderstorm')
    nodes=inspect('mix')
    assert has(nodes,'3 sounds playing') and has(nodes,'Thunderstorm')
    tap(nodes,'Stop all')
    nodes=inspect('stopall')
    assert has(nodes,'Silence') and has(nodes,'Tap any sound below to begin')
    shell('input swipe 500 1500 500 1000 400')
    nodes=inspect('tiles')
    tap(nodes,'Rain Steady and soft',limit=2080)
    nodes=inspect('rain')
    assert has(nodes,'1 sound playing')
    tap(nodes,'Rain Steady and soft',limit=2080)
    nodes=inspect('rainoff')
    assert not has(nodes,'1 sound playing')
    # Back from Sounds returns to Today instead of closing the app.
    shell('input keyevent KEYCODE_BACK')
    nodes=inspect('back')
    assert has(nodes,'Make time for you')
    shell('am force-stop '+pkg)
    launch()
    nodes=inspect('restarted')
    for i in range(5):
        if any(n['text']=='Today' for n in nodes): break
        nodes=inspect('retry'+str(i))
    assert not any(n['text']=='Make it yours' for n in nodes)
    assert any(n['text']=='Today' for n in nodes)
    assert not any(n['text']=='Skip for now' for n in nodes)
finally:
    log=shell("logcat -d -s AndroidRuntime:E chromium:E")
    print(log[-2500:])
assert 'FATAL EXCEPTION' not in log
