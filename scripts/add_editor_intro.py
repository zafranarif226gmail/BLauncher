#!/usr/bin/env python3
"""Eight-second illustrative CapCut-style editing intro, then the complete premium film.
This is animated editor UI, not a recording of a real CapCut session. No APK/site edits.
"""
import argparse
from functools import lru_cache
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess
import wave
import numpy as np
from PIL import Image, ImageDraw
import imageio_ffmpeg
import zxingcpp
from make_trailer import font, ease

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'promotional-media/editor-intro'
SOURCE=ROOT/'promotional-media/premium/BLauncher-9min-premium-cinematic.mp4'
NAME='BLauncher-premium-editor-intro-9m08s.mp4'
FF=imageio_ffmpeg.get_ffmpeg_exe()
W,H,FPS,RATE,INTRO,SECONDS=1280,720,24,32000,8,548
PREVIEW=(256,82,896,442)
SITE='https://blauncher-beta-download.vercel.app/'
WHITE='#f2f3f5';MUTED='#a9adb6';CYAN='#56dcc6'


def run(args):subprocess.run([FF,'-v','error','-y',*map(str,args)],check=True)


def frame_at(path,second):
    raw=subprocess.check_output([FF,'-v','error','-ss',f'{second:.6f}','-i',str(path),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
    return Image.frombytes('RGB',(W,H),raw)


@lru_cache(maxsize=4)
def thumb(width,height):
    return Image.open(ROOT/'trailer-assets/premium/sunrise-valley.jpg').convert('RGB').resize((width,height),Image.Resampling.LANCZOS)


def editor_frame(t,opening,*,motion=True):
    im=Image.new('RGB',(W,H),'#111215');d=ImageDraw.Draw(im)
    # Original illustrative desktop-editor layout, not a purported software screenshot.
    d.rectangle((0,0,W,49),fill='#202125')
    d.line((21,16,40,31,21,31,40,16),fill=WHITE,width=2)
    d.text((52,15),'CapCut-style',font=font(17,True),fill=WHITE)
    d.text((426,17),'BLauncher / Premium cinematic',font=font(14),fill=WHITE)
    d.rounded_rectangle((1152,10,1258,37),radius=6,fill=CYAN)
    d.text((1175,16),'Export',font=font(13,True),fill='#0e1c18')
    d.rectangle((0,50,235,463),fill='#191a1e')
    d.text((19,64),'Media',font=font(14,True),fill=WHITE)
    for x,label in ((75,'Audio'),(129,'Text'),(172,'Effects')):
        d.text((x,66),label,font=font(11),fill=MUTED)
    d.line((19,89,60,89),fill=CYAN,width=2)
    d.rounded_rectangle((17,104,217,137),radius=5,fill='#2b2c31')
    d.text((68,114),'+ Import',font=font(12,True),fill=WHITE)
    for n,label in enumerate(('Cinematic opening','BLauncher logo','Narration + score')):
        y=154+n*89
        if n==0:im.paste(thumb(185,53),(25,y))
        elif n==1:
            logo=Image.open(ROOT/'brand/blauncher-logo.png').convert('RGB').resize((53,53),Image.Resampling.LANCZOS)
            d.rectangle((25,y,210,y+53),fill='#06251b');im.paste(logo,(91,y))
        else:
            for k in range(42):
                h=6+18*abs(math.sin(k*1.2))
                d.line((29+k*4,y+26-h/2,29+k*4,y+26+h/2),fill='#6dc8b8',width=2)
        d.text((26,y+59),label,font=font(11),fill=MUTED)
    # The preview is the actual opening frame of the selected, already-published film.
    im.paste(opening.resize((640,360),Image.Resampling.LANCZOS),PREVIEW[:2]);d=ImageDraw.Draw(im)
    d.text((259,59),'Player',font=font(11,True),fill=MUTED)
    d.text((826,59),'16:9 / 720p',font=font(10),fill=MUTED)
    d.line((258,459,894,459),fill='#36383d',width=1)
    d.text((263,468),'00:00:00:00',font=font(10,mono=True),fill=CYAN)
    d.polygon([(566,467),(566,479),(576,473)],fill=WHITE)
    d.text((807,467),'Fit   /   Fullscreen',font=font(10),fill=MUTED)
    # Inspector: animate one illustrative keyframe and transform highlight.
    d.rectangle((919,50,1279,487),fill='#191a1e')
    for x,label in ((940,'Video'),(1006,'Animation'),(1103,'Adjust')):
        d.text((x,64),label,font=font(12,True),fill=WHITE if label=='Video' else MUTED)
    d.line((940,89,981,89),fill=WHITE,width=2)
    d.text((942,110),'Basic  /  Transform',font=font(13,True),fill=WHITE)
    for n,(label,value) in enumerate((('Scale','100%'),('Position','X 0     Y 0'),('Rotate','0.0°'),('Opacity','100%'))):
        yy=151+n*54
        d.text((943,yy),label,font=font(11),fill=MUTED)
        d.rounded_rectangle((1034,yy-4,1238,yy+23),radius=5,fill='#292b30')
        d.text((1053,yy+2),value,font=font(12),fill=WHITE)
        if n in (0,3):
            x=1253;y=yy+8
            d.polygon([(x,y-5),(x+5,y),(x,y+5),(x-5,y)],fill=CYAN if t>3.3 else '#777d86')
    d.text((941,393),'Selected: opening clip',font=font(12),fill=WHITE)
    d.text((941,421),'Project assembled for the trailer',font=font(11),fill=MUTED)
    # Timeline with a visible clip drop, trim action, waveform tracks and moving playhead.
    d.rectangle((0,494,W,681),fill='#1c1d21')
    d.text((20,503),'↶    ↷       Split    |    Snap',font=font(12),fill=MUTED)
    d.text((1044,503),'BLauncher sequence',font=font(11),fill=MUTED)
    for n in range(12):
        x=233+n*91
        d.line((x,526,x,532),fill='#555a65',width=1)
        d.text((x+3,518),f'00:{n*5:02d}',font=font(9,mono=True),fill=MUTED)
    for yy,label in ((555,'V1  Picture'),(603,'A1  Music'),(640,'A2  Voice')):
        d.text((18,yy),label,font=font(11),fill=MUTED)
    trim=round(20*ease((t-2.9)/.6))
    # First clip appears when the animated media drop lands at two seconds.
    if motion and t>=2:
        d.rounded_rectangle((233,541,517-trim,585),radius=4,fill='#226757',outline=CYAN,width=2)
        for n in range(4):im.paste(thumb(55,31),(242+n*58,547))
        d=ImageDraw.Draw(im)
        d.rectangle((233,542,240,584),fill=CYAN)
        d.rectangle((510-trim,542,517-trim,584),fill=CYAN)
    for n,label in enumerate(('Home + versions','Discover','Your settings','Website + QR')):
        x=522+n*178
        d.rounded_rectangle((x,541,x+171,585),radius=4,fill='#314a63')
        d.text((x+10,553),label,font=font(11),fill=WHITE)
    for yy,color,height in ((594,'#5b9e8d',26),(629,'#b89b72',28)):
        d.rounded_rectangle((233,yy,1240,yy+height),radius=3,fill='#273632' if yy==594 else '#39332a')
        for n in range(250):
            hh=(4+14*abs(math.sin(n*.71)*math.cos(n*.21))) if yy==594 else (3+18*abs(math.sin(n*.45)) if n%31>7 else 2)
            x=238+n*4;d.line((x,yy+height/2-hh/2,x,yy+height/2+hh/2),fill=color,width=1)
    play=248+min(t,4.9)*43
    if motion:
        d.line((play,531,play,660),fill=WHITE,width=1)
        d.polygon([(play-5,530),(play+5,530),(play+5,537),(play,542),(play-5,537)],fill=WHITE)
    # Clip dragged from the media bin to V1, visibly dropping into place.
    if motion and .6<t<2:
        u=ease((t-.6)/1.4);x=round(32+(242-32)*u);y=round(165+(547-165)*u)
        tile=thumb(140,79);im.paste(tile,(x,y));d=ImageDraw.Draw(im)
        d.rectangle((x,y,x+140,y+79),outline=CYAN,width=2)
    # Cursor moves through media, trim handle, keyframe and viewer.
    stops=[(85,182),(296,562),(492,563),(1253,159),(576,473),(752,335)]
    q=min(4,int(t));f=ease(t-q);x=stops[q][0]*(1-f)+stops[q+1][0]*f;y=stops[q][1]*(1-f)+stops[q+1][1]*f
    d=ImageDraw.Draw(im)
    if motion and t<4.9:
        if t%1<.22:
            r=7+(t%1)*35;d.ellipse((x-r,y-r,x+r,y+r),outline=CYAN,width=2)
        d.polygon([(x,y),(x+2,y+20),(x+7,y+14),(x+15,y+14)],fill=WHITE,outline='#08090a')
    # Clear, quiet provenance inside the simulated UI, not a fake human-editing claim.
    d.rectangle((0,682,W,H),fill='#101114')
    d.text((18,690),'Animated editing intro · not an actual CapCut session',font=font(11),fill=MUTED)
    xx=778
    for text,color in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((xx,690),text,font=font(11,True),fill=color);xx+=d.textlength(text,font=font(11,True))
    return im


def render_intro(t,opening,editor_renderer=None):
    im=(editor_renderer or editor_frame)(min(t,5),opening)
    if t>=5:
        u=ease((t-5)/2.85)
        box=tuple(a+(b-a)*u for a,b in zip((0,0,W,H),PREVIEW))
        im=im.transform((W,H),Image.Transform.EXTENT,box,Image.Resampling.BICUBIC)
        # Resolve to full-quality original pixels, avoiding a soft preview-to-film jump.
        if t>7.35:im=Image.blend(im,opening,ease((t-7.35)/.5))
    return im


def intro_sound():
    # Quiet original transition bed and edit clicks. No speech in this added segment.
    count=INTRO*RATE;t=np.arange(count,dtype=np.float32)/RATE
    y=np.zeros(count,dtype=np.float32)
    for hz,amp in ((146.832,.014),(220,.009),(293.665,.006)):
        y+=amp*np.sin(2*np.pi*hz*t)*np.minimum(t/1.2,1)*np.minimum((INTRO-t)/1.5,1)
    for start in (.65,2.,2.95,3.5,4.15):
        a=int(start*RATE);n=int(.07*RATE);x=np.arange(n,dtype=np.float32)/RATE
        y[a:a+n]+=.025*np.sin(2*np.pi*1350*x)*np.exp(-x*85)
    assert float(np.max(np.abs(y)))<.1
    with wave.open(str(OUT/'editor-intro.wav'),'wb') as w:
        w.setnchannels(2);w.setsampwidth(2);w.setframerate(RATE)
        w.writeframes((np.repeat(y[:,None],2,axis=1)*32767).astype('<i2').tobytes())


def captions():
    alignment=json.loads((ROOT/'trailer-assets/extended-narration/alignment.json').read_text())
    cues=[(a+INTRO,b+INTRO,text) for a,b,text in alignment['cues']]
    def stamp(t):
        n=round(t*1000);return f'{n//3600000:02d}:{n//60000%60:02d}:{n//1000%60:02d},{n%1000:03d}'
    (OUT/'BLauncher-premium-editor-intro-English.srt').write_text('\n\n'.join(f'{i}\n{stamp(a)} --> {stamp(b)}\n{text}' for i,(a,b,text) in enumerate(cues,1))+'\n')
    return cues


def verify(source):
    path=OUT/NAME;run(['-i',path,'-f','null','-'])
    data=path.read_bytes();p=data.index(b'mvhd');v=data[p+4];o=p+(24 if v==1 else 16)
    scale=struct.unpack_from('>I',data,o)[0];ticks=struct.unpack_from('>Q' if v==1 else '>I',data,o+4)[0]
    assert abs(ticks/scale-SECONDS)<.05
    matches=[]
    for sec in (0,2,18,245,510,537):
        original=frame_at(source,sec);actual=frame_at(path,sec+INTRO)
        error=float(np.mean(np.abs(np.asarray(original).astype(float)-np.asarray(actual).astype(float))))
        assert error<6,(sec,error)
        matches.append({'sourceSecond':sec,'deliveredSecond':sec+INTRO,'meanPixelError':error})
        if sec in (510,537):
            code=zxingcpp.read_barcode(actual);assert code and code.text==SITE
    for sec in (1,3,5,6.5,7.95,8,10):frame_at(path,sec).save(OUT/f'preview-{sec:g}.png')
    def pcm(p,start,duration):
        raw=subprocess.check_output([FF,'-v','error','-ss',str(start),'-i',str(p),'-t',str(duration),'-f','f32le','-ac','1','-ar',str(RATE),'-'])
        return np.frombuffer(raw,dtype='<f4').astype(np.float64)
    voice=[]
    for sec in (4,124,484):
        a=pcm(source,sec,7);b=pcm(path,sec+INTRO,7);n=min(len(a),len(b));a=a[:n];b=b[:n]
        similarity=float(np.dot(a,b)/math.sqrt(np.dot(a,a)*np.dot(b,b)))
        assert similarity>.98,(sec,similarity)
        voice.append({'sourceSecond':sec,'deliveredSecond':sec+INTRO,'audioCosineSimilarity':similarity})
    raw=subprocess.check_output([FF,'-v','error','-i',str(path),'-map','0:a:0','-f','f32le','-ac','2','-'])
    peak=float(np.max(np.abs(np.frombuffer(raw,dtype='<f4'))));assert peak<.99
    evidence={'file':NAME,'seconds':SECONDS,'introSeconds':INTRO,'originalFilmSeconds':540,'originalFilmNotCut':True,
        'sourceSha256':hashlib.sha256(source.read_bytes()).hexdigest(),'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),
        'intro':'Original animated CapCut-style editor illustration; clip drop, trim, keyframes and playhead; zoom into actual opening frame before loading',
        'provenance':'Not a real CapCut recording. Original film retains generated landscapes, illustrated UI, AI voice and original score.',
        'visualOffsetChecks':matches,'audioOffsetChecks':voice,'decodedAudioPeak':peak,
        'subtitleOffsetSeconds':INTRO,'subtitleCues':len(captions()),'qrDecodedSeconds':[518,545],
        'websiteApkOrLogoChanged':False}
    (OUT/'BLauncher-editor-intro-verification.json').write_text(json.dumps(evidence,indent=2)+'\n')
    print(json.dumps(evidence,indent=2),flush=True)


def main():
    p=argparse.ArgumentParser();p.add_argument('--source',type=Path,default=SOURCE);p.add_argument('--previews',action='store_true');args=p.parse_args()
    OUT.mkdir(parents=True,exist_ok=True);opening=frame_at(args.source,0)
    if args.previews:
        for t in (0,1,2.4,3.6,5,6.2,7.4,7.95):render_intro(t,opening).save(OUT/f'design-{t:g}.png')
        return
    intro=OUT/'editing-intro.mp4'
    cmd=[FF,'-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-',
         '-an','-c:v','libx264','-threads','2','-preset','veryfast','-crf','18','-pix_fmt','yuv420p',str(intro)]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as enc:
        for n in range(INTRO*FPS):enc.stdin.write(render_intro(n/FPS,opening).tobytes())
        enc.stdin.close();assert enc.wait()==0
    intro_sound();captions()
    run(['-i',intro,'-i',args.source,'-i',OUT/'editor-intro.wav','-filter_complex',
        '[0:v:0][1:v:0]concat=n=2:v=1:a=0[v];[2:a:0][1:a:0]concat=n=2:v=0:a=1[a]',
        '-map','[v]','-map','[a]','-c:v','libx264','-threads','2','-preset','veryfast','-crf','20',
        '-pix_fmt','yuv420p','-r',FPS,'-c:a','aac','-b:a','192k','-t',SECONDS,'-movflags','+faststart',
        '-metadata','title=BLauncher — Editing intro + premium cinematic trailer',
        '-metadata','comment=Animated CapCut-style editor illustration, not a real editing session. AI narration and generated concept environments.',OUT/NAME])
    verify(args.source)


if __name__=='__main__':main()
