#!/usr/bin/env python3
"""Emulator smoke test of the actual Rust NativeActivity APK, not a UI mock.
Checks launch, screen rendering, touch navigation, rotation, pause/resume and restart.
"""
from pathlib import Path
import json
import subprocess
import time
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'artifacts/independent-android'
PACKAGE='com.blauncher.rust.preview'
COMPONENT=PACKAGE+'/android.app.NativeActivity'


def adb(*args):return subprocess.check_output(['adb',*map(str,args)],text=True)
def log():return adb('logcat','-d','-s','BLauncherRust:I','AndroidRuntime:E','libc:F')

def wait_for(predicate,timeout=20):
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        if predicate():return
        time.sleep(.25)
    raise AssertionError('emulator condition timed out\n'+log()[-8000:])


def screenshot(name):
    path=OUT/f'emulator-{name}.png'
    raw=subprocess.check_output(['adb','exec-out','screencap','-p']);path.write_bytes(raw)
    image=Image.open(path).convert('RGB')
    # A blank/black launch surface must not pass. Approved cream and green colors exist.
    colors=image.getdata()
    cream=sum(r>225 and g>220 and b>180 for r,g,b in colors)
    green=sum(g>90 and g>r*1.8 and g>b*1.1 for r,g,b in colors)
    assert cream>300 and green>300,(name,cream,green)
    return image.size


def navigate(target,x_fraction):
    adb('logcat','-c')
    # Derive the emulator's dimensions; try a bounded range within the button row
    # to account for API-specific status/navigation insets. Require native page log.
    size=adb('shell','wm','size').strip().split()[-1]
    w,h=map(int,size.split('x'))
    candidates=(.67,.69,.65,.71) if target=='HOME' else (.84,.86,.82,.88,.80)
    for fraction in candidates:
        adb('shell','input','tap',round(w*x_fraction),round(h*fraction))
        time.sleep(.2)
        if f'Rust shell page {target}' in log():return
    raise AssertionError('touch navigation failed for '+target+'\n'+log())


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    adb('install','-r',OUT/'BLauncher-Rust-shell-preview.apk')
    adb('logcat','-c');adb('shell','am','start','-W','-n',COMPONENT)
    wait_for(lambda:'Rust shell window initialized' in log())
    portrait=screenshot('startup')
    navigate('HOME',.5);screenshot('home')
    navigate('STATUS',.5);screenshot('status')
    navigate('ABOUT',.78);screenshot('about')
    adb('shell','input','keyevent','4');screenshot('back-home')
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','1')
    wait_for(lambda: Image.open(__import__('io').BytesIO(subprocess.check_output(['adb','exec-out','screencap','-p']))).width>portrait[0])
    screenshot('landscape')
    adb('shell','settings','put','system','user_rotation','0')
    wait_for(lambda: Image.open(__import__('io').BytesIO(subprocess.check_output(['adb','exec-out','screencap','-p']))).size==portrait)
    adb('shell','input','keyevent','3');adb('shell','am','start','-W','-n',COMPONENT);screenshot('resumed')
    adb('shell','am','force-stop',PACKAGE);adb('logcat','-c');adb('shell','am','start','-W','-n',COMPONENT)
    wait_for(lambda:'Rust shell window initialized' in log());screenshot('restarted')
    adb('shell','am','send-trim-memory',PACKAGE,'RUNNING_LOW')
    assert adb('shell','pidof',PACKAGE).strip()
    crash=adb('logcat','-d','-b','crash')
    assert PACKAGE not in crash,'native/Java crash detected\n'+crash
    (OUT/'emulator-log.txt').write_text(log())
    (OUT/'emulator-verification.json').write_text(json.dumps({'device':'Android API 29 x86_64 emulator','installLaunchRender':True,'touchNavigation':['home','status','about'],'rotation':True,'pauseResume':True,'coldRestart':True,'physicalDeviceTested':False,'gameLaunchTested':False},indent=2)+'\n')

if __name__=='__main__':main()
