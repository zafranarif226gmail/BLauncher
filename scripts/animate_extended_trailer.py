#!/usr/bin/env python3
"""Aurora motion redesign: animated voxel stages, kinetic type and feature diagrams.
Reuses approved AAC without retiming. Illustrations, not device/gameplay recordings.
"""
import argparse
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
import hashlib
import json
import math
import struct
import subprocess
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
import make_extended_trailer as base
from make_trailer import font, ease
from redesign_extended_trailer import fit, paragraph

ROOT=base.ROOT
OUT=ROOT/'promotional-media/aurora'
NAME='BLauncher-9min-animated-redesign.mp4'
W,H=1280,720
WHITE='#f0f5ff'; MUTED='#b8c5e5'; BG='#080c1b'
PALETTES=[('#71f6da','#9d8cff'),('#69dfff','#a5a0ff'),('#8eacff','#c58cff'),('#ce95ff','#7ce9f5'),('#76e6ff','#9eafff'),('#80efd1','#82aaff'),('#f2a0e4','#a9a0ff'),('#8dadff','#83f2d0'),('#79f3da','#a8a0ff')]
HEADS=[('Big worlds.','In your hands.'),('Your home.','Ready for more.'),('Build it.','Your way.'),('Find your','next idea.'),('Know the','difference.'),('Your phone.','Your limits.'),('Your style.','Your controls.'),('Keep your','worlds safe.'),('Your next','adventure.')]
NAMES=['WELCOME','YOUR LAUNCHPAD','VERSIONS','DISCOVER','FRAME RATE','YOUR DEVICE','PERSONALIZE','OFFLINE + BACKUP','BLAUNCHER WEBSITE']
FEATURE_TAGS=[['BLAUNCHER','ANDROID','YOUR SETUP'],['VERSIONS','ACCOUNTS','LAUNCH'],['GAME VERSION','MOD LOADER','RUNTIME'],['MODRINTH','CURSEFORGE','DEPENDENCIES'],['TARGET','MEASURE','COMPARE'],['BATTERY','THERMALS','STORAGE'],['COLOURS','WALLPAPER','CONTROLS'],['PREPARE','BACK UP','RESTORE'],['SCAN','VISIT','DOWNLOAD']]


def rgb(color):return tuple(bytes.fromhex(color.lstrip('#')))


def mix(a,b,f):return tuple(round(x+(y-x)*f) for x,y in zip(rgb(a),rgb(b)))


@lru_cache(maxsize=9)
def backdrop(chapter):
    y,x=np.mgrid[0:180,0:320].astype(np.float32);x/=320;y/=180
    c1=np.array(rgb(PALETTES[chapter][0]));c2=np.array(rgb(PALETTES[chapter][1]))
    a=np.exp(-((x-.83)**2/.14+(y-.43)**2/.23))*.15
    b=np.exp(-((x-.43)**2/.13+(y-.89)**2/.12))*.1
    image=np.zeros((180,320,3))+np.array(rgb(BG))
    image+=a[:,:,None]*c1+b[:,:,None]*c2
    return Image.fromarray(np.uint8(np.clip(image,0,255))).resize((W,H),Image.Resampling.BICUBIC)


@lru_cache(maxsize=36)
def glow(color,width,height):
    im=Image.new('RGBA',(width,height),(0,0,0,0));d=ImageDraw.Draw(im)
    d.ellipse((width*.13,height*.16,width*.87,height*.84),fill=(*rgb(color),85))
    return im.filter(ImageFilter.GaussianBlur(22))


def cube(d,x,y,size,depth,color):
    # Isometric solid, screen-space y is its top face's centre.
    top=[(x,y-size*.43),(x+size,y),(x,y+size*.43),(x-size,y)]
    d.polygon([(x-size,y),(x,y+size*.43),(x,y+size*.43+depth),(x-size,y+depth)],fill=mix(color,'#080c1b',.52))
    d.polygon([(x,y+size*.43),(x+size,y),(x+size,y+depth),(x,y+size*.43+depth)],fill=mix(color,'#080c1b',.72))
    d.polygon(top,fill=mix(color,'#ffffff',.13))
    d.line(top+[top[0]],fill=mix(color,'#ffffff',.45),width=1)


def environment(t,chapter):
    im=backdrop(chapter).copy();a,b=PALETTES[chapter];d=ImageDraw.Draw(im)
    # A slow parallax lattice and travelling spline trails: motion continues between cuts.
    for n in range(12):
        y=175+n*38+(t*12)%38
        d.line((630,y,1240,y-64),fill='#19263d',width=1)
    for n in range(11):
        x=560+n*86+(t*16)%86
        d.line((x,565,x+140,112),fill='#17253b',width=1)
    for trail in range(3):
        points=[]
        for k in range(45):
            x=650+k*14;y=338+math.sin(k*.09+t*.32+trail*1.9)*(135+trail*17)
            points.append((x,y))
        d.line(points,fill=mix(a,BG,.83),width=2)
        pos=(t*(.13+trail*.02)+trail*.31)%1;idx=int(pos*43)
        d.line(points[max(0,idx-2):idx+2],fill=mix(a,BG,.34),width=3)
    for n in range(26):
        x=630+(n*109+t*(7+n%4))%610;y=120+(n*67+t*(3+n%3))%446
        c=mix(a,BG,.42+.25*math.sin(n+t*.4)**2)
        r=1+n%2;d.ellipse((x-r,y-r,x+r,y+r),fill=c)
    return im


@lru_cache(maxsize=128)
def headline(text,color,size,width):
    im=Image.new('RGBA',(width+8,size+25),(0,0,0,0));d=ImageDraw.Draw(im)
    f=fit(d,text,size,width);d.text((0,0),text,font=f,fill=color)
    return im


def title(im,chapter,bt,x=48,y=151):
    accent=PALETTES[chapter][0]
    for n,text in enumerate(HEADS[chapter]):
        enter=ease((bt-n*.12)/.7)
        tile=headline(text,WHITE if n==0 else accent,68,560)
        if enter<1:
            tile=tile.copy();tile.putalpha(tile.getchannel('A').point(lambda p:round(p*enter)))
        im.paste(tile,(x+round((1-enter)*-42),y+n*78+round((1-enter)*18)),tile)


@lru_cache(maxsize=280)
def phone(kind,tick,width):
    p=base.phone_cached(kind,tick)
    return p.resize((width,round(p.height*width/p.width)),Image.Resampling.LANCZOS)


def device(im,kind,t,bt,chapter,mode):
    a,b=PALETTES[chapter]
    enter=ease(bt/.85)
    # Planned camera push/pull plus independent vertical lift, not static mockup placement.
    width=round((490 if mode==1 else 548)*(1+.035*math.sin(bt*.65)))
    p=phone(kind,int(bt*10)%120,width)
    x=944+round(12*math.sin(bt*.45))
    y=312+round(10*math.sin(bt*.8))+(1-enter)*80
    if mode==1:y-=32
    shadow=glow(a,600,170);im.paste(shadow,(642,380),shadow)
    d=ImageDraw.Draw(im)
    # Three floating platform layers with a moving light rail.
    for i in (2,1,0):
        yy=477+i*15+7*math.sin(t*.75+i*.4)
        d.polygon([(686,yy),(946,yy-75),(1207,yy),(946,yy+75)],fill=['#1b2d47','#142138','#0e1729'][i],outline=mix(a,BG,.67))
    for n in range(6):
        ang=n*1.047+t*.32
        xx=946+math.cos(ang)*254;yy=457+math.sin(ang)*62
        cube(d,xx,yy,9+3*math.sin(ang),15,a if n%2 else b)
    if mode==2:
        for n in (2,1):
            back=p.copy();back.putalpha(back.getchannel('A').point(lambda v:round(v*.14)))
            im.paste(back,(round(x-p.width/2+18*n),round(y-p.height/2-19*n)),back)
    im.paste(p,(round(x-p.width/2),round(y-p.height/2)),p)


def badge(d,rect,label,color,t,index):
    x,y,w,h=rect
    d.rounded_rectangle((x,y,x+w,y+h),radius=13,fill='#111e34',outline=mix(color,BG,.35),width=1)
    d.rounded_rectangle((x+12,y+12,x+18,y+h-12),radius=3,fill=color)
    d.text((x+31,y+12),label,font=fit(d,label,14,w-46),fill=WHITE)
    # Travelling accent at the lower border; no flickering text.
    u=(t*.19+index*.23)%1
    d.line((x+12+u*(w-50),y+h-2,x+37+u*(w-50),y+h-2),fill=color,width=2)


def diagrams(im,t,chapter,beat,bt):
    d=ImageDraw.Draw(im);a,b=PALETTES[chapter]
    # Three independent moving cards, visually grounded in the chapter rather than decorative counters.
    tags=FEATURE_TAGS[chapter]
    if chapter in (1,2,3):
        for n,tag in enumerate(tags):
            delay=n*.16;enter=ease((bt-delay)/.7)
            xx=700+n*132;yy=223+(2-n)*54+math.sin(t*1.05+n)*12+(1-enter)*100
            color=a if n%2==0 else b
            d.rounded_rectangle((xx,yy,xx+230,yy+142),radius=18,fill='#15243b',outline=mix(color,BG,.3),width=2)
            d.rounded_rectangle((xx+16,yy+18,xx+61,yy+63),radius=10,fill=mix(color,BG,.7))
            cube(d,xx+38,yy+33,12,15,color)
            d.text((xx+17,yy+83),tag,font=fit(d,tag,17,196),fill=WHITE)
            for j in range(3):
                length=80+22*math.sin(t+j+n)
                d.line((xx+78,yy+25+j*13,xx+78+length,yy+25+j*13),fill=mix(color,BG,.6),width=3)
    elif chapter==4:
        # Intentional visual separation: animated setting, never a fabricated measured FPS value.
        d.rounded_rectangle((694,191,1194,431),radius=25,fill='#122238',outline=mix(a,BG,.4),width=2)
        d.text((721,214),'CONFIGURED LIMIT',font=font(19,True),fill=WHITE)
        d.line((724,286,1162,286),fill='#35455e',width=8)
        x=724+(math.sin(t*.65)*.5+.5)*438
        d.line((724,286,x,286),fill=a,width=8);d.ellipse((x-12,274,x+12,298),fill=WHITE)
        d.text((722,338),'MEASURED FPS: —',font=font(26,True),fill=a)
        d.text((722,385),'A setting is not a benchmark.',font=font(17),fill=MUTED)
    elif chapter==5:
        for n,tag in enumerate(tags):
            x=740+n*173;y=285+math.sin(t*.8+n)*16
            d.arc((x-58,y-58,x+58,y+58),0,360,fill='#243a50',width=9)
            start=round(t*25+n*88)%360
            d.arc((x-58,y-58,x+58,y+58),start,start+145,fill=a if n%2 else b,width=9)
            d.text((x-21,y-17),['B','T','S'][n],font=font(29,True),fill=WHITE)
            d.text((x-d.textlength(tag,font=font(13,True))/2,y+88),tag,font=font(13,True),fill=MUTED)
        d.text((764,470),'ADVISORY · NOT A GUARANTEE',font=font(17,True),fill=WHITE)
    elif chapter==6:
        for n,color in enumerate(('#ba9cff','#6ce5e1','#ffb18c','#a4bcff','#e99ccc')):
            x=731+n*94;y=296+math.sin(t*1.4+n*.8)*44
            d.rounded_rectangle((x-34,y-63,x+34,y+63),radius=22,fill=color)
            d.ellipse((x-15,y+18,x+15,y+48),fill=mix(color,BG,.5))
        d.text((783,457),'CHANGE. TEST. MAKE IT YOURS.',font=font(18,True),fill=WHITE)
    elif chapter==7:
        for n,tag in enumerate(tags):
            x=732+n*180;y=290
            d.rounded_rectangle((x-55,y-65,x+55,y+57),radius=19,fill='#172940',outline=a,width=2)
            d.text((x-14,y-31),['↓','+','↑'][n],font=font(44,True),fill=WHITE)
            d.text((x-d.textlength(tag,font=font(14,True))/2,y+84),tag,font=font(14,True),fill=MUTED)
            if n<2:
                for k in range(3):
                    dot=x+65+((t*.45+k/3)%1)*47
                    d.ellipse((dot,y-6,dot+5,y-1),fill=a)
        d.text((775,476),'KEEP AN INDEPENDENT COPY',font=font(18,True),fill=WHITE)
    else:
        for n in range(9):
            ang=n*math.tau/9+t*.28;r=125+25*math.sin(t+n)
            cube(d,946+math.cos(ang)*r,300+math.sin(ang)*r*.5,27,43,a if n%2 else b)
        cube(d,946,280+math.sin(t)*15,72,110,a)
        d.text((810,473),'SMALL SCREEN. BIG WORLDS.',font=font(20,True),fill=WHITE)


def footer(im,t,captions):
    d=ImageDraw.Draw(im);x=48
    d.rectangle((0,660,W,H),fill=BG)
    for text,color in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((x,677),text,font=font(13,True),fill=color);x+=d.textlength(text,font=font(13,True))
    d.text((846,680),'ILLUSTRATED UI · NOT DEVICE CAPTURE',font=font(11,mono=True),fill=MUTED)
    d.line((48,659,1232,659),fill='#27334b',width=1)
    for a,b,tile in captions:
        if a<=t<b:im.paste(tile,(0,0),tile);break
    return im


def loading(t,chapter,captions):
    im=environment(t,chapter);a,b=PALETTES[chapter];d=ImageDraw.Draw(im);local=t%60
    # Full-screen assembling voxel B: loading stays outside the numbered content.
    cells=[(0,0),(0,1),(1,0),(1,2),(2,0),(2,1),(3,0),(3,2),(4,0),(4,1)]
    halo=glow(a,680,480);im.paste(halo,(300,40),halo);d=ImageDraw.Draw(im)
    for n,(row,col) in enumerate(cells):
        progress=ease((local-n*.075)/1.2)
        x=530+col*78+(1-progress)*math.sin(n*1.8)*310
        y=128+row*73-(1-progress)*(150+n*13)+5*math.sin(local*1.4+n*.4)
        cube(d,x,y,34*max(.05,progress),29*max(.05,progress),a if n%3 else b)
    d.text((48,34),'B / BLAUNCHER',font=font(20,True),fill=WHITE)
    text='LOADING YOUR NEXT ADVENTURE'
    d.text(((W-d.textlength(text,font=font(23,True)))/2,495),text,font=font(23,True),fill=WHITE)
    for n in range(40):
        x=365+n*14;lit=n<round(ease(local/6)*40)
        d.rounded_rectangle((x,542,x+9,548),radius=3,fill=a if lit else '#29354e')
    text='Custom intro animation · not actual app loading time'
    d.text(((W-d.textlength(text,font=font(13)))/2,568),text,font=font(13),fill=MUTED)
    return footer(im,t,captions)


def render_frame(t,captions):
    chapter,is_loading,beat,bt,length=base.visual_state(t)
    if is_loading:return loading(t,chapter,captions)
    im=environment(t,chapter);a,b=PALETTES[chapter];d=ImageDraw.Draw(im)
    label,detail=base.CHAPTERS[chapter][3][beat]
    d.text((48,34),'B / BLAUNCHER',font=font(20,True),fill=WHITE)
    d.rounded_rectangle((48,99,62,113),radius=4,fill=a)
    d.text((76,97),NAMES[chapter],font=font(14,True),fill=MUTED)
    title(im,chapter,bt)
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((48,343,106,372),radius=9,fill=mix(a,BG,.78))
    d.text((62,347),f'{beat+1:02d}',font=font(15,True),fill=a)
    d.text((119,346),label,font=fit(d,label,17,462),fill=WHITE)
    # Eased text-panel entry independent of the hero and background motion.
    slide=round((1-ease((bt-.12)/.65))*22)
    d.rounded_rectangle((48,394+slide,601,533+slide),radius=20,fill='#101b30',outline='#2b3c57',width=1)
    paragraph(d,detail,69,414+slide,508,font(25),leading=1.25,fill=MUTED)
    for n in range(len(base.CHAPTERS[chapter][3])):
        x=50+n*49
        d.rounded_rectangle((x,562,x+34,566),radius=2,fill=a if n<=beat else '#2a3650')
    kind=base.CHAPTERS[chapter][2]
    if chapter==0:kind='boot' if beat==0 else 'home'
    if chapter==4 and beat>=2:kind='measure'
    if chapter==7:kind='offline' if beat<2 else 'backup'
    if chapter==8:
        # QR itself is stationary with a four-module quiet zone; animation stays outside it.
        panel=(831,142,1221,537)
        d.rounded_rectangle(panel,radius=25,fill='#15263a',outline=mix(a,BG,.38),width=2)
        qr=base.qr_image().resize((336,336),Image.Resampling.NEAREST);im.paste(qr,(858,162))
        d=ImageDraw.Draw(im)
        for n in range(3):
            xx=710+30*math.sin(t*.9+n);yy=225+n*103
            cube(d,xx,yy,16,25,a if n%2 else b)
        d.text((940,507),'SCAN TO VISIT',font=font(17,True),fill=WHITE)
        d.text((636,561),'blauncher-beta-download.vercel.app',font=font(23,True),fill=WHITE)
    else:
        # Four-second shot changes give each beat a small sequence, not a held slide.
        shot=int(bt//4)
        mode=(chapter+beat)%3
        if shot%3==1:
            diagrams(im,t,chapter,beat,bt)
            d=ImageDraw.Draw(im)
            badge(d,(716,513,460,44),'ANIMATED FEATURE ILLUSTRATION',b,t,0)
        else:
            device(im,kind,t,bt,chapter,mode)
            d=ImageDraw.Draw(im)
            for n,tag in enumerate(FEATURE_TAGS[chapter]):
                yy=520+round(3*math.sin(t*1.2+n))
                badge(d,(659+n*192,yy,181,46),tag,a if n%2==0 else b,t,n)
        # Local shutter dissolves at 4s subshot boundaries, never affecting captions/credits.
        sub=bt%4
        if shot and sub<.24:
            fade=.72+.28*ease(sub/.24)
            crop=im.crop((634,126,1238,578))
            im.paste(Image.blend(backdrop(chapter).crop((634,126,1238,578)),crop,fade),(634,126))
    # Beat transition: a brief diagonal reveal, not full-frame flashing.
    if bt<.5 and chapter!=8:
        e=ease(bt/.5);d=ImageDraw.Draw(im);edge=round(W*e)
        if edge<W:d.polygon([(edge,85),(W,85),(W,586),(min(W,edge+155),586)],fill=BG)
    return footer(im,t,captions)


def setup():
    OUT.mkdir(parents=True,exist_ok=True);base.OUT=OUT;base.render_frame=render_frame


def motion_check():
    results=[]
    for chapter,c in enumerate(base.CHAPTERS):
        intro=6 if chapter<8 else 0
        for beat in range(len(c[3])):
            t=chapter*60+intro+(60-intro)/len(c[3])*(beat+.3)
            x=np.asarray(render_frame(t,[]))[125:578,635:1235].astype(np.int16)
            y=np.asarray(render_frame(t+.5,[]))[125:578,635:1235].astype(np.int16)
            changed=float(np.mean(np.max(np.abs(x-y),axis=2)>8))
            assert changed>.008,(t,changed)
            results.append({'chapter':chapter+1,'step':beat+1,'changedPixelFractionOverHalfSecond':changed})
    return results


def verify():
    path=OUT/NAME;base.run(['-i',path,'-f','null','-'])
    data=path.read_bytes();pos=data.index(b'mvhd');v=data[pos+4];off=pos+(24 if v==1 else 16)
    scale=struct.unpack_from('>I',data,off)[0];ticks=struct.unpack_from('>Q' if v==1 else '>I',data,off+4)[0]
    assert abs(ticks/scale-540)<.05
    for second in (485,510,537):
        raw=subprocess.check_output([base.FF,'-v','error','-ss',str(second),'-i',str(path),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
        frame=Image.frombytes('RGB',(W,H),raw);code=base.zxingcpp.read_barcode(frame)
        assert code and code.text==base.SITE;frame.save(OUT/f'qr-check-{second}.png')
    def ah(p):return hashlib.sha256(subprocess.check_output([base.FF,'-v','error','-i',str(p),'-map','0:a:0','-c:a','copy','-f','adts','-'])).hexdigest()
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4'
    audio=ah(source);assert ah(path)==audio
    report={'file':NAME,'seconds':540,'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),
            'design':'Aurora: layered luminous stages, assembling voxel ident, kinetic titles, 4-second subshots and chapter-specific animated diagrams',
            'motionChecks':motion_check(),'aacPacketsUnchanged':True,'aacPacketsSha256':audio,
            'captionTimingUnchanged':True,'qrDecodedSeconds':[485,510,537],'loadingIsNumbered':False,
            'websiteOrApkChanged':False,'provenance':'AI voice; original synthesized score; illustrated UI and simulated diagrams, not device/gameplay footage or performance tests'}
    (OUT/'BLauncher-animated-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2),flush=True)


def main():
    p=argparse.ArgumentParser();p.add_argument('--previews',action='store_true');p.add_argument('--workers',type=int,default=2);args=p.parse_args();setup()
    cues=json.loads((ROOT/'trailer-assets/extended-narration/alignment.json').read_text())['cues'];(OUT/'cues.json').write_text(json.dumps(cues))
    if args.previews:
        caps=[(a,b,base.caption_tile(text)) for a,b,text in cues]
        for t in (2,7,10,11,23,37,51,68,71,81,96,111,198,258,318,378,438,462,498,537):render_frame(t,caps).save(OUT/f'design-{t:03d}.png')
        return
    with ProcessPoolExecutor(max_workers=args.workers) as pool:list(pool.map(base.render_chapter,range(9)))
    listing=OUT/'chapters.txt';listing.write_text('\n'.join(f"file 'chapter-{i:02d}.mp4'" for i in range(1,10))+'\n')
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4'
    base.run(['-f','concat','-safe','0','-i',listing,'-i',source,'-map','0:v:0','-map','1:a:0','-c','copy','-t',540,'-movflags','+faststart',
              '-metadata','title=BLauncher — Aurora animated redesign',
              '-metadata','comment=AI narration and original synthesized score. Animated illustrative UI, not device footage.',OUT/NAME])
    verify()


if __name__=='__main__':main()
