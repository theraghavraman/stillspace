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
def inspect(name):
    time.sleep(1)
    (screens/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    shell('uiautomator dump /sdcard/window.xml')
    xml=adb('exec-out','cat','/sdcard/window.xml')
    (screens/(name+'.xml')).write_bytes(xml)
    nodes=[n.attrib for n in ET.fromstring(xml).iter('node')]
    print(name, [n['text'] or n['content-desc'] for n in nodes if n['text'] or n['content-desc']],flush=True)
    return nodes
def tap(nodes,label):
    n=next(n for n in nodes if label in (n['text'],n['content-desc']))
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
        if any(n['text']=='Skip for now' for n in nodes):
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
    print(shell("logcat -d -s AndroidRuntime:E chromium:E")[-2500:])
