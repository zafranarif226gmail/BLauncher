#!/usr/bin/env python3
"""Original 9-minute chaptered motion film; AI narration, score, captions, verified QR.
Python 3.11; pillow 11.3.0, numpy 2.3.3, imageio-ffmpeg 0.6.0,
qrcode 8.2, zxing-cpp 2.3.0. Existing source-informed UI illustrations reused;
this does NOT run Android or fabricate gameplay measurements.
"""
from pathlib import Path
from functools import lru_cache
import argparse
import hashlib
import json
import math
import re
import struct
import subprocess
import wave
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from PIL import Image, ImageDraw
import imageio_ffmpeg
import qrcode
import zxingcpp
from make_trailer import font, phone_frame, ease, wrapped

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'promotional-media/extended'
FF=imageio_ffmpeg.get_ffmpeg_exe()
SITE='https://blauncher-beta-download.vercel.app/'
NAME='BLauncher-extended-trailer-9min-synced.mp4'
W,H,FPS,SECONDS,RATE=1280,720,24,540,32000
BG,WHITE,ACCENT,MUTED='#090d1d','#f2efff','#bfb0ff','#b9c4dd'
# Each minute has five distinct twelve-second visual beats, not a stretched 75s loop.
CHAPTERS=[
 ('WELCOME TO YOUR LAUNCHPAD','Small screen. / Big worlds.', 'boot',[
  ('SCREEN ON','BLauncher artwork appears on an illustrated phone.'),
  ('YOUR LAUNCHPAD','Versions, accounts, discovery and launch controls.'),
  ('KNOW WHAT YOU SEE','Illustrated UI, not Android gameplay footage.'),
  ('READY TO EXPLORE','Nine chapters. One Android launcher. Your setup.')]),
 ('HOME / START WITH YOUR SETUP','Your home. / Your next world.','home',[
  ('OPEN THE LAUNCHER','Optional startup intro. Skip when you are ready.'),
  ('VERSION CARDS','Organize the games you have installed.'),
  ('ACCOUNT TOOLS','Minecraft ownership and account requirements apply.'),
  ('LAUNCH CONTROLS','Files + compatible runtime + appropriate account.'),
  ('CREATOR CREDIT','Made by Arif the gamer and other developer.')]),
 ('VERSIONS / BUILD A FOUNDATION','Choose a version. / Build a setup.','versions',[
  ('INSTALLED VERSIONS','Know which game you are about to launch.'),
  ('INSTALL WHAT YOU NEED','Required game and runtime downloads must finish.'),
  ('PROFILES WITH PURPOSE','Keep track of each world and setup.'),
  ('CHECK COMPATIBILITY','Minecraft version and mod loader must match.'),
  ('ONE STEP AT A TIME','Test a simple setup before adding more changes.')]),
 ('DISCOVER / EXPLORE THE POSSIBILITIES','A mod away / from something new.','mods',[
  ('TWO PROVIDERS','Modrinth + CurseForge integrations.'),
  ('READ THE REQUIREMENTS','Check game version, loader and dependencies.'),
  ('PROVIDER PERMISSIONS','Not every project allows automatic downloads.'),
  ('START SMALL','More mods do not guarantee a better phone experience.'),
  ('KEEP TRACK','This animation is not a live provider search.')]),
 ('FPS / KNOW THE DIFFERENCE','A target is / not a benchmark.','fps',[
  ('YOUR CONFIGURED LIMIT','An animated slider changes a target, not output.'),
  ('NO EXTRA FRAMES','A higher limit cannot create hardware capacity.'),
  ('MEASURED OUTPUT','Successful renderer submissions over elapsed time.'),
  ('UNKNOWN STAYS UNKNOWN','FPS: — means no measured number is shown.'),
  ('COMPARE FAIRLY','Same device, same setup, similar conditions.')]),
 ('DEVICE / WORK WITH YOUR LIMITS','Your phone. / Your limits.','protection',[
  ('PROTECTION IS ADVISORY','It cannot cool a phone or guarantee hardware safety.'),
  ('ANDROID INFORMATION','Battery and thermal data can be unavailable.'),
  ('STORAGE MATTERS','Leave space for game files and independent backups.'),
  ('PAUSE WHEN NEEDED','Respect system warnings and uncomfortable heat.'),
  ('RUST STAGE ONE','Partial migration. Not a proven FPS boost.')]),
 ('PERSONALIZE / MAKE IT FEEL LIKE YOU','Your colours. / Your controls.','themes',[
  ('COLOUR + WALLPAPER','An illustrated palette, not a device recording.'),
  ('CONTROLS WITH PURPOSE','Prioritize readable controls and comfortable reach.'),
  ('CHANGE THEN TEST','Keep a working layout while experimenting.'),
  ('BLAUNCHER AT HEART','Updated Zalith 2.9.2 foundation. Creator credit stays.'),
  ('APPEARANCE IS NOT FPS','A visual change is not a performance benchmark.')]),
 ('OFFLINE + BACKUP / KEEP WHAT MATTERS','Prepare first. / Keep your worlds.','backup',[
  ('PREPARE FOR OFFLINE','Required files and valid account conditions still apply.'),
  ('SOME THINGS NEED INTERNET','First downloads and online servers need connectivity.'),
  ('SETTINGS → OTHER → BACKUP','Find Backup below the creator credit.'),
  ('ENCRYPTED ZIP','Keep your password and an independent copy.'),
  ('RESTORE CAREFULLY','Illustration only. No real export or restore is performed.')]),
 ('NEXT STOP / THE BLAUNCHER WEBSITE','Scan the code. / Make it yours.','qr',[
  ('OPEN THE WEBSITE','The QR opens a website, not an automatic installation.'),
  ('THE BETA DOWNLOAD','Look for BlauncherBeta_1.0.apk.'),
  ('VERIFY IF YOU WISH','Compare the published SHA-256 with your download.'),
  ('KEEP YOUR WORLDS','Android 8+ preview. Compatibility needs device testing.'),
  ('YOUR NEXT ADVENTURE','Small screen. Big worlds. Thank you for watching.')]),
]
TEXTS=json.loads((ROOT/'trailer-assets/extended-narration/transcript.json').read_text())


def run(args):
    subprocess.run([FF,'-v','error','-y',*map(str,args)],check=True)


def audio_and_captions():
    """Original synthesized 108-BPM score with nine evolving arrangements."""
    OUT.mkdir(parents=True,exist_ok=True)
    music=np.zeros((RATE*SECONDS,2),dtype=np.float32)
    rng=np.random.default_rng(81023)
    beat=60/108
    chords=[(45,52,57),(41,48,53),(48,55,60),(43,50,55)]
    def note(start,duration,midi,gain,pan=0,kind='pluck'):
        n=int(duration*RATE);t=np.arange(n,dtype=np.float32)/RATE
        if kind=='hat':
            noise=rng.normal(0,1,n).astype(np.float32)
            y=(noise-np.roll(noise,1))*.2*np.exp(-t*65)
        elif kind=='kick':
            y=np.sin(2*np.pi*(43*t+6*(1-np.exp(-t*24))))*np.exp(-t*14)
        else:
            hz=440*2**((midi-69)/12)
            y=(np.sin(2*np.pi*hz*t)+.2*np.sin(2*np.pi*hz*2.002*t))*.7
            if kind=='pad':y*=np.minimum(t/.5,1)*np.minimum((duration-t)/.65,1)
            else:y*=np.minimum(t/.012,1)*np.exp(-t*4.5)
        a=int(start*RATE);b=min(len(music),a+n)
        if a>=b:return
        y=y[:b-a]*gain
        music[a:b,0]+=y*math.sqrt((1-pan)/2)
        music[a:b,1]+=y*math.sqrt((1+pan)/2)
    for bar in range(math.ceil(SECONDS/(4*beat))):
        start=bar*4*beat;chapter=min(8,int(start//60));chord=chords[(bar+chapter)%4]
        for key in chord:note(start,4*beat+.2,key+12,.018,kind='pad')
        for step in range(8 if chapter%3!=1 else 4):
            gap=beat/2 if chapter%3!=1 else beat
            note(start+step*gap,.75,chord[(step+chapter)%3]+24,.027,pan=.45 if step%2 else -.45)
        if chapter not in (0,5,7):
            for step in (0,2):note(start+step*beat,.4,0,.05,kind='kick')
            for step in (1,3):note(start+step*beat,.13,0,.02,pan=.2,kind='hat')
        note(start,3*beat,chord[0],.025,kind='pad')
    fade=np.minimum(np.arange(len(music))/RATE/3,1)*np.minimum((len(music)-np.arange(len(music)))/RATE/5,1)
    music*=fade[:,None]
    voice=np.zeros(len(music),dtype=np.float32)
    cues=[];clips=[]
    for index,text in enumerate(TEXTS):
        path=ROOT/f'trailer-assets/extended-narration/chapter-{index+1:02d}.mp3'
        raw=subprocess.check_output([FF,'-v','error','-i',str(path),'-f','f32le','-ac','1','-ar',str(RATE),'-'])
        duration=len(raw)/4/RATE
        speed=max(1.0,duration/53.5)
        assert speed<1.65, 'Narration should remain intelligible'
        data=subprocess.check_output([FF,'-v','error','-i',str(path),'-af',f'atempo={speed:.7f},highpass=f=80',
            '-f','f32le','-ac','1','-ar',str(RATE),'-'])
        samples=np.frombuffer(data,dtype='<f4').copy();peak=float(np.max(np.abs(samples)))
        if peak:samples*=.63/peak
        begin=index*60+4.0;a=int(begin*RATE);b=a+len(samples)
        assert b<(index+1)*60*RATE
        voice[a:b]=samples
        # Smooth 180ms music duck-in and 350ms release, not abrupt gain steps.
        lo=max(0,a-int(.18*RATE));hi=min(len(music),b+int(.35*RATE))
        music[lo:a]*=np.linspace(1,.34,a-lo)[:,None]
        music[a:b]*=.34
        music[b:hi]*=np.linspace(.34,1,hi-b)[:,None]
        spoken=len(samples)/RATE
        clips.append({'chapter':index+1,'start':begin,'spokenSeconds':spoken,'tempo':speed,'sourceSeconds':duration})
    music+=voice[:,None]
    peak=float(np.max(np.abs(music)));assert peak<.95
    with wave.open(str(OUT/'soundtrack.wav'),'wb') as w:
        w.setnchannels(2);w.setsampwidth(2);w.setframerate(RATE)
        w.writeframes((np.clip(music,-1,1)*32767).astype('<i2').tobytes())
    alignment=json.loads((ROOT/'trailer-assets/extended-narration/alignment.json').read_text())
    cues=alignment['cues']
    assert len(alignment['chapters'])==len(TEXTS)
    for actual,aligned in zip(clips,alignment['chapters']):
        assert actual['start']==aligned['voiceStart'] and abs(actual['tempo']-aligned['tempo'])<1e-6
    assert all(a[1]<=b[0] for a,b in zip(cues,cues[1:]))
    (OUT/'cues.json').write_text(json.dumps(cues))
    (OUT/'BLauncher-9min-caption-alignment.json').write_text(json.dumps(alignment,indent=2)+'\n')
    (OUT/'voice-timing.json').write_text(json.dumps({'clips':clips,'peak':peak},indent=2)+'\n')
    def stamp(t):
        ms=round(t*1000);return f'{ms//3600000:02d}:{ms//60000%60:02d}:{ms//1000%60:02d},{ms%1000:03d}'
    (OUT/'BLauncher-9min-English-synced.srt').write_text('\n\n'.join(f'{i}\n{stamp(a)} --> {stamp(b)}\n{t}' for i,(a,b,t) in enumerate(cues,1))+'\n')
    (OUT/'BLauncher-9min-script.txt').write_text('BLAUNCHER — NINE-MINUTE EXTENDED TOUR\nAI narration + original score. Illustrated UI, not actual app footage.\nWebsite: '+SITE+'\n\n'+'\n\n'.join(f'{i:02d}:00 — {CHAPTERS[i][0]}\n{text}' for i,text in enumerate(TEXTS))+'\n')


@lru_cache(maxsize=1)
def qr_image():
    qr=qrcode.QRCode(error_correction=qrcode.constants.ERROR_CORRECT_M,box_size=12,border=4)
    qr.add_data(SITE);qr.make(fit=True)
    return qr.make_image(fill_color='black',back_color='white').convert('RGB')


@lru_cache(maxsize=4)
def base_image(palette):
    im=Image.new('RGB',(W,H),BG);d=ImageDraw.Draw(im)
    # Cached vertical night-sky gradient, no expensive full-frame blur each frame.
    for y in range(H):
        v=math.sin(y/H*math.pi)
        d.line((0,y,W,y),fill=(int(9+8*v),int(13+9*v),int(29+palette*2+17*v)))
    return im


@lru_cache(maxsize=220)
def phone_cached(kind,tick):
    # Discrete 12fps UI motion is placed on a 24fps camera path.
    return phone_frame(10+tick/12,tick/12,kind)


def visual_state(t):
    chapter=min(8,int(t//60));local=t-chapter*60
    intro=6.0 if chapter<8 else 0.0
    if local<intro:return chapter,True,None,local,intro
    count=len(CHAPTERS[chapter][3]);length=(60-intro)/count
    elapsed=local-intro;step=min(count-1,int(elapsed/length))
    return chapter,False,step,elapsed-step*length,length


def loading_frame(t,captions):
    """Dedicated full-frame interstitial: deliberately no chapter/step labels."""
    im=base_image(1).copy();d=ImageDraw.Draw(im);cx,cy=640,298
    local=t%60
    for i in range(38):
        angle=i*.7+t*.25;radius=240+(i%5)*16
        x=cx+math.cos(angle)*radius*1.6;y=cy+math.sin(angle)*radius*.7
        d.ellipse((x-1,y-1,x+1,y+1),fill='#4c5779')
    for j,r in enumerate((151,191,229)):
        angle=int(t*(38+j*19))%360
        d.arc((cx-r,cy-r,cx+r,cy+r),angle,angle+245,fill=['#c5afff','#75e6d4','#756a9c'][j],width=4)
        rad=math.radians(angle);x=cx+r*math.cos(rad);y=cy+r*math.sin(rad)
        d.ellipse((x-7,y-7,x+7,y+7),fill=WHITE)
    for row,col in [(0,0),(0,1),(1,0),(1,2),(2,0),(2,1),(3,0),(3,2),(4,0),(4,1)]:
        off=5*math.sin(t*2+row*.7+col)
        x=cx-55+col*38;y=cy-92+row*38+off
        d.rounded_rectangle((x,y,x+31,y+31),radius=6,fill=ACCENT)
    title='BLAUNCHER'
    d.text(((W-d.textlength(title,font=font(38,True)))/2,30),title,font=font(38,True),fill=WHITE)
    title='LOADING YOUR NEXT ADVENTURE'
    d.text(((W-d.textlength(title,font=font(17,True)))/2,540),title,font=font(17,True),fill=WHITE)
    for n in range(24):
        x=354+n*24
        color='#81dfd5' if (n+int(t*7))%24<9 else '#37334e'
        d.rounded_rectangle((x,510,x+16,515),radius=2,fill=color)
    label='Custom animation · not actual app loading time'
    d.text(((W-d.textlength(label,font=font(13)))/2,570),label,font=font(13),fill=MUTED)
    for a,b,tile in captions:
        if a<=t<b:im.paste(tile,(0,0),tile);break
    d=ImageDraw.Draw(im);x=48
    for text,color in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((x,667),text,font=font(13,True),fill=color);x+=d.textlength(text,font=font(13,True))
    return im


def caption_tile(text):
    tile=Image.new('RGBA',(W,H),(0,0,0,0));d=ImageDraw.Draw(tile);f=font(22,True)
    lines=['']
    for word in text.split():
        trial=(lines[-1]+' '+word).strip()
        if d.textlength(trial,font=f)>1120:lines.append(word)
        else:lines[-1]=trial
    assert len(lines)<=2
    top=643-len(lines)*29-12
    d.rounded_rectangle((48,top,1232,647),radius=12,fill=(0,0,0,225))
    for i,line in enumerate(lines):d.text(((W-d.textlength(line,font=f))/2,top+6+i*29),line,font=f,fill=WHITE)
    return tile


def render_frame(t,captions):
    chapter,loading,beat,bt,beat_length=visual_state(t)
    if loading:return loading_frame(t,captions)
    local=t-chapter*60
    title,head,kind,beats=CHAPTERS[chapter]
    label,detail=beats[beat]
    im=base_image(chapter%3).copy();d=ImageDraw.Draw(im)
    for i in range(32):
        x=int((i*149+t*(8+i%4))%W);y=100+(i*83)%465
        d.line((x,y,x+5,y),fill='#54627b',width=1)
    for i in range(7):
        x=(i*210+int(t*11))%1500-100
        d.line((640,565,x,90),fill='#242944')
    for r in (168,210,252):
        d.arc((960-r,310-r,960+r,310+r),int(t*8)%360,int(t*8)%360+100,fill='#363054',width=2)
    d.text((48,30),'B / BLAUNCHER',font=font(21,True),fill=WHITE)
    d.text((830,36),'EXTENDED TOUR / AI VOICE + ORIGINAL SCORE',font=font(11,mono=True),fill=MUTED)
    d.line((48,75,1232,75),fill='#47405e')
    d.text((48,101),f'{chapter+1:02d} / {title}',font=font(12,mono=True),fill='#83e6d4')
    # Every chapter and every beat has a fresh eased title/step transition.
    offset=int((1-ease(bt/.6))*22)
    # Main headings are explicitly marked as section titles, not subtitles.
    d.text((50,145),'CHAPTER OVERVIEW',font=font(10,mono=True),fill=MUTED)
    if chapter==0 and t>=6.99:head='Welcome to / BLauncher.'
    lines=head.split(' / ');size=48
    while any(d.textlength(line,font=font(size,True))>570 for line in lines):size-=1
    for j,line in enumerate(lines):d.text((46+offset,170+j*(size+10)),line,font=font(size,True),fill=WHITE if j==0 else ACCENT)
    d.text((50,329),f'{beat+1:02d}  {label}',font=font(17,True),fill='#8ee9dc')
    wrapped(d,detail,50,369,515,font(22),leading=1.5)
    # Loading is separate; only actual content appears in the step ladder.
    for n in range(len(beats)):
        x=50+n*99
        d.rounded_rectangle((x,489,x+80,494),radius=2,fill=ACCENT if n<=beat else '#3a3653')
        d.text((x,509),f'STEP {n+1}',font=font(10,mono=True),fill=MUTED)
    if chapter==8:
        qr=qr_image().resize((320,320),Image.Resampling.NEAREST)
        im.paste(qr,(831,178));d=ImageDraw.Draw(im)
        d.text((840,513),'SCAN TO OPEN THE WEBSITE',font=font(16,True),fill='#9be9d9')
        d.text((50,552),'blauncher-beta-download.vercel.app',font=font(20,True),fill=WHITE)
    else:
        active=kind
        if chapter==0:active='boot' if beat==0 else ('home' if beat%2 else 'versions')
        if chapter==4 and beat>=2:active='measure'
        if chapter==7:active='offline' if beat<2 else 'backup'
        tick=int((bt%12)*12)
        p=phone_cached(active,tick)
        # A new camera move: lateral dolly + gentle scale + tilt on beat transitions.
        scale=.90+.045*math.sin(t*.5)
        p=p.resize((int(p.width*scale),int(p.height*scale)),Image.Resampling.BICUBIC)
        tilt=2.2*math.sin(local*.35)
        p=p.rotate(tilt,resample=Image.Resampling.BICUBIC,expand=True)
        cx=954+int(12*math.sin(t*.28));cy=324+int(11*math.sin(t*.7))
        im.paste(p,(cx-p.width//2,cy-p.height//2),p)
        d=ImageDraw.Draw(im)
        d.text((716,552),'ILLUSTRATED UI · NOT A DEVICE RECORDING',font=font(11,mono=True),fill=MUTED)
        # A scan sweep stops outside subtitles and never obscures screen text.
        d.line((714,567,714+int(485*(bt/beat_length)),567),fill='#7de8d5',width=2)
    # Captions are pre-rendered and keep clear of QR and permanent credits.
    for a,b,tile in captions:
        if a<=t<b:im.paste(tile,(0,0),tile);break
    d=ImageDraw.Draw(im);x=48
    for text,color in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((x,667),text,font=font(13,True),fill=color);x+=d.textlength(text,font=font(13,True))
    d.text((773,670),'Unofficial · GPL-3.0 · Not affiliated with Mojang or Microsoft',font=font(10),fill=MUTED)
    d.text((1120,105),f'{int(t)//60:02d}:{int(t)%60:02d} / 09:00',font=font(10,mono=True),fill=MUTED)
    d.rectangle((48,707,1232,710),fill='#34334d')
    d.rectangle((48,707,48+int(1184*t/SECONDS),710),fill=ACCENT)
    if bt<.28:
        # Low-contrast cinematic fade, not a white flash or strobe.
        im=Image.blend(Image.new('RGB',(W,H),BG),im,.65+.35*ease(bt/.28))
    return im


def render_chapter(index):
    rows=json.loads((OUT/'cues.json').read_text())
    captions=[(a,b,caption_tile(text)) for a,b,text in rows if index*60<=a<(index+1)*60]
    path=OUT/f'chapter-{index+1:02d}.mp4'
    args=[FF,'-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-',
          '-an','-c:v','libx264','-threads','2','-preset','veryfast','-crf','22','-pix_fmt','yuv420p',str(path)]
    with subprocess.Popen(args,stdin=subprocess.PIPE) as encoder:
        for frame in range(60*FPS):
            t=index*60+frame/FPS;image=render_frame(t,captions)
            if frame in (2*FPS,18*FPS,43*FPS):image.save(OUT/f'preview-{int(t):03d}.png')
            encoder.stdin.write(image.tobytes())
        encoder.stdin.close()
        assert encoder.wait()==0
    print(f'Chapter {index+1}/9 encoded: {path.stat().st_size} bytes',flush=True)
    return path


def verify():
    path=OUT/NAME
    run(['-i',path,'-f','null','-'])
    data=path.read_bytes();pos=data.index(b'mvhd');version=data[pos+4];offset=pos+(24 if version==1 else 16)
    scale=struct.unpack_from('>I',data,offset)[0]
    ticks=struct.unpack_from('>Q' if version==1 else '>I',data,offset+4)[0]
    assert abs(ticks/scale-540)<.05
    decodes=[]
    for second in (485,510,537):
        raw=subprocess.check_output([FF,'-v','error','-ss',str(second),'-i',str(path),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
        frame=Image.frombytes('RGB',(W,H),raw)
        code=zxingcpp.read_barcode(frame)
        assert code and code.text==SITE,f'Final QR failed at {second}s'
        decodes.append(second)
    probe=subprocess.run([FF,'-i',str(path)],capture_output=True,text=True).stderr
    assert 'Audio: aac' in probe and 'Video: h264' in probe
    report={'file':NAME,'durationSeconds':540,'fps':FPS,'frames':12960,'width':W,'height':H,
        'chapters':9,'distinctVisualBeats':sum(len(c[3]) for c in CHAPTERS),'loadingIsANumberedStep':False,'loadingPresentation':'dedicated full-screen interstitial; first content step follows loading','audio':'selected AI narrator + original synthesized 108-BPM score',
        'captions':'burned-in English + SRT; acoustic forced alignment of actual narration, short spoken phrases',
        'captionTimingMethod':'PocketSphinx 5.1.0, 10ms acoustic frames; local word boundaries can still be imperfect',
        'qr':SITE,'qrDecodedFromCompressedFramesAtSeconds':decodes,'qrHeldForSeconds':60,
        'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),
        'limitations':['source-informed illustrated UI, not app/device footage','loading animation is simulated, not a timing benchmark',
                      'FPS targets are settings, measured values are not fabricated','Rust stage 1 is partial, no performance guarantee'],
        'websiteChanged':False}
    (OUT/'BLauncher-9min-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2),flush=True)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--workers',type=int,default=2)
    parser.add_argument('--previews',action='store_true')
    args=parser.parse_args()
    OUT.mkdir(parents=True,exist_ok=True)
    if args.previews:
        for t in (2,6,18,62,78,198,258,378,462,498,537):render_frame(t,[]).save(OUT/f'preview-{t:03d}.png')
        return
    audio_and_captions()
    with ProcessPoolExecutor(max_workers=max(1,min(3,args.workers))) as pool:list(pool.map(render_chapter,range(9)))
    listing=OUT/'chapters.txt'
    listing.write_text('\n'.join(f"file 'chapter-{i:02d}.mp4'" for i in range(1,10))+'\n')
    run(['-f','concat','-safe','0','-i',listing,'-i',OUT/'soundtrack.wav','-map','0:v:0','-map','1:a:0',
         '-c:v','copy','-c:a','aac','-b:a','160k','-t',540,'-movflags','+faststart',
         '-metadata','title=BLauncher — Nine-minute extended animated tour',
         '-metadata','comment=AI narration and original score. Illustrated UI and simulated loading. No gameplay benchmarks.',OUT/NAME])
    qr_image().save(OUT/'BLauncher-9min-website-QR.png')
    verify()


if __name__=='__main__':main()
