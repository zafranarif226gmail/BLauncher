#!/usr/bin/env python3
"""Premium clean + cinematic voxel-wilderness trailer with selected doorway-B identity.
Generated environment artwork, illustrated launcher UI; never claimed as real gameplay.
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
from PIL import Image, ImageDraw
import make_extended_trailer as base
from make_trailer import font, ease
from redesign_extended_trailer import fit, paragraph

ROOT=base.ROOT;OUT=ROOT/'promotional-media/premium'
NAME='BLauncher-9min-premium-cinematic.mp4'
BG='#001e15'; WHITE='#fff8e4'; MUTED='#d4dcd5'; ACCENT='#39ce99'
HEADS=[('Small screen.','Big worlds.'),('Your home.','Your next world.'),('A foundation','for adventure.'),('Find your','next idea.'),('Know the','difference.'),('Your phone.','Your limits.'),('Make it','feel like you.'),('Keep what','matters.'),('Your next','adventure.')]
NAMES=['BLAUNCHER','HOME','VERSIONS','DISCOVER','FRAME RATE','YOUR DEVICE','PERSONALIZE','OFFLINE + BACKUP','THE BLAUNCHER WEBSITE']


@lru_cache(maxsize=2)
def landscape(index):
    name=('sunrise-valley.jpg','blue-hour-ridge.jpg')[index]
    return Image.open(ROOT/'trailer-assets/premium'/name).convert('RGB').resize((1600,900),Image.Resampling.LANCZOS)


@lru_cache(maxsize=3)
def veil(mode):
    y,x=np.mgrid[:720,:1280].astype(np.float32);x/=1280;y/=720
    if mode==2:alpha=.18+.54*np.clip((y-.45)*2,0,1)+.55*np.clip((.38-y)/.25,0,1)
    else:alpha=.18+.69*np.clip((.79-x)/.68,0,1)+.15*np.clip((y-.7)/.3,0,1)
    rgba=np.zeros((720,1280,4),dtype=np.uint8);rgba[:,:,:3]=(0,14,10);rgba[:,:,3]=np.uint8(np.clip(alpha,0,.9)*255)
    return Image.fromarray(rgba)


def background(t,chapter,mode):
    # Continuous slow dolly through generated scenery; alternating warm/cool chapters.
    source=landscape(1 if chapter in (2,4,5,7) else 0)
    local=t%60;z=1+.035*math.sin(local*.045+chapter)
    cw=1280/z;ch=720/z
    x=155+math.sin(t*.045+chapter)*105;y=80+math.cos(t*.037+chapter)*45
    image=source.transform((1280,720),Image.Transform.EXTENT,(x,y,x+cw,y+ch),Image.Resampling.BICUBIC)
    v=veil(mode);image.paste(v,(0,0),v)
    return image


@lru_cache(maxsize=24)
def logo(size):
    return Image.open(ROOT/'brand/blauncher-logo.png').convert('RGB').resize((size,size),Image.Resampling.LANCZOS)


def place_logo(im,size,x,y,opacity=1):
    tile=logo(size)
    if opacity<1:tile=Image.blend(im.crop((x,y,x+size,y+size)),tile,max(0,opacity))
    im.paste(tile,(x,y))


@lru_cache(maxsize=320)
def phone(kind,tick,width):
    p=base.phone_cached(kind,tick)
    return p.resize((width,round(width*p.height/p.width)),Image.Resampling.LANCZOS)


def product(im,t,bt,kind,wide=False):
    width=640 if wide else 556
    width+=round(8*math.sin(bt*.5))
    p=phone(kind,int(bt*8)%96,width)
    cx=640 if wide else 962;cy=350 if wide else 338
    cy+=round(3*math.sin(bt*.55))
    # Source-informed landscape UI on a restrained camera track. No neon/glowing stage.
    im.paste(p,(cx-p.width//2,cy-p.height//2),p)


def footer(im,t,captions):
    d=ImageDraw.Draw(im)
    d.rectangle((0,658,1280,720),fill='#05130f');x=48
    for text,col in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((x,678),text,font=font(13,True),fill=col);x+=d.textlength(text,font=font(13,True))
    d.text((822,682),'ILLUSTRATED UI / CONCEPT ENVIRONMENT',font=font(11,mono=True),fill=MUTED)
    for a,b,tile in captions:
        if a<=t<b:im.paste(tile,(0,0),tile);break
    return im


def masthead(im):
    place_logo(im,46,48,29)
    d=ImageDraw.Draw(im);d.text((107,38),'BLAUNCHER',font=font(20,True),fill=WHITE)


def loading(t,chapter,captions):
    local=t%60;im=background(t,chapter,0)
    # Dedicated unnumbered full-screen introduction with the selected mark, not a voxel substitute.
    size=260;alpha=ease(local/.9)
    place_logo(im,size,510,133,alpha)
    d=ImageDraw.Draw(im)
    title='BLAUNCHER';f=font(30,True)
    d.text(((1280-d.textlength(title,font=f))/2,413),title,font=f,fill=WHITE)
    title='LOADING YOUR NEXT ADVENTURE';f=font(14,True)
    d.text(((1280-d.textlength(title,font=f))/2,477),title,font=f,fill=MUTED)
    d.rounded_rectangle((510,523,770,526),radius=2,fill='#52635a')
    d.rounded_rectangle((510,523,510+round(260*ease(local/6)),526),radius=2,fill=ACCENT)
    title='Animated introduction · not actual app loading time';f=font(13)
    d.text(((1280-d.textlength(title,font=f))/2,553),title,font=f,fill=MUTED)
    return footer(im,t,captions)


def render_frame(t,captions):
    chapter,is_loading,beat,bt,length=base.visual_state(t)
    if is_loading:return loading(t,chapter,captions)
    shot=int(bt/3.5)%4
    if chapter==8:shot=0
    im=background(t,chapter,shot);masthead(im);d=ImageDraw.Draw(im)
    label,detail=base.CHAPTERS[chapter][3][beat]
    kind=base.CHAPTERS[chapter][2]
    if chapter==0:kind='home'
    if chapter==4 and beat>=2:kind='measure'
    if chapter==7:kind='offline' if beat<2 else 'backup'
    if shot==2 and chapter!=8:
        # Full-width product close-up between establishing shots.
        d.text((52,91),f'{NAMES[chapter]} / {beat+1:02d}',font=font(13,True),fill=ACCENT)
        d.text((52,114),label,font=fit(d,label,32,1175),fill=WHITE)
        product(im,t,bt,kind,wide=True);d=ImageDraw.Draw(im)
        paragraph(d,detail,53,550,1160,font(20),leading=1.1,fill=WHITE)
    else:
        d.text((52,116),NAMES[chapter],font=font(13,True),fill=ACCENT)
        for n,line in enumerate(HEADS[chapter]):
            shift=round((1-ease((bt-n*.1)/.7))*18)
            d.text((48,171+n*76+shift),line,font=fit(d,line,66,610),fill=WHITE)
        d.line((52,358,112,358),fill=ACCENT,width=3)
        d.text((52,387),f'{beat+1:02d} / {label}',font=fit(d,label,19,535),fill=WHITE)
        paragraph(d,detail,52,435,535,font(25),leading=1.3,fill=MUTED)
        if chapter==8:
            qr=base.qr_image().resize((336,336),Image.Resampling.NEAREST)
            im.paste(qr,(858,164));d=ImageDraw.Draw(im)
            d.text((924,520),'SCAN TO VISIT',font=font(18,True),fill=WHITE)
            d.text((650,564),'blauncher-beta-download.vercel.app',font=font(23,True),fill=WHITE)
        elif shot==1:
            product(im,t,bt,kind)
        elif shot==3:
            # A clean brand reprise, not the rejected floating-block logo.
            place_logo(im,230,854,194)
            d=ImageDraw.Draw(im);d.text((842,463),'SMALL SCREEN. BIG WORLDS.',font=font(17,True),fill=WHITE)
        else:
            # Leave landscape breathing room: no HUD/cards/particles obscuring the scenery.
            d.text((831,514),'EXPLORE YOUR POSSIBILITIES',font=font(15,True),fill=WHITE)
    # Smooth low-contrast scene fades; captions/credits remain stable and fully opaque.
    sub=bt%3.5
    if sub<.3 and chapter!=8:
        im=Image.blend(Image.new('RGB',(1280,720),'#06130f'),im,.78+.22*ease(sub/.3))
    return footer(im,t,captions)


def setup():
    OUT.mkdir(parents=True,exist_ok=True);base.OUT=OUT;base.render_frame=render_frame


def verify():
    path=OUT/NAME;base.run(['-i',path,'-f','null','-'])
    data=path.read_bytes();p=data.index(b'mvhd');v=data[p+4];o=p+(24 if v==1 else 16)
    scale=struct.unpack_from('>I',data,o)[0];ticks=struct.unpack_from('>Q' if v==1 else '>I',data,o+4)[0];assert abs(ticks/scale-540)<.05
    for sec in (485,510,537):
        raw=subprocess.check_output([base.FF,'-v','error','-ss',str(sec),'-i',str(path),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
        im=Image.frombytes('RGB',(1280,720),raw);code=base.zxingcpp.read_barcode(im);assert code and code.text==base.SITE
        im.save(OUT/f'qr-{sec}.png')
    def ah(p):return hashlib.sha256(subprocess.check_output([base.FF,'-v','error','-i',str(p),'-map','0:a:0','-c:a','copy','-f','adts','-'])).hexdigest()
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4';audio=ah(source);assert audio==ah(path)
    report={'file':NAME,'seconds':540,'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),'aacPacketsUnchanged':True,'aacPacketsSha256':audio,
            'captionTimingUnchanged':True,'qrDecodedSeconds':[485,510,537],'loadingIsNumbered':False,
            'logo':'User-selected doorway B, vector-clean adaptation shared by website and Android resources',
            'provenance':'AI-generated concept landscapes, AI voice, original synthesized score, source-informed UI illustrations; not actual Minecraft gameplay/device footage',
            'websiteTrailerUiRestored':False}
    (OUT/'BLauncher-premium-verification.json').write_text(json.dumps(report,indent=2)+'\n');print(json.dumps(report,indent=2),flush=True)


def main():
    p=argparse.ArgumentParser();p.add_argument('--previews',action='store_true');p.add_argument('--workers',type=int,default=2);args=p.parse_args();setup()
    cues=json.loads((ROOT/'trailer-assets/extended-narration/alignment.json').read_text())['cues'];(OUT/'cues.json').write_text(json.dumps(cues))
    if args.previews:
        caps=[(a,b,base.caption_tile(text)) for a,b,text in cues]
        for t in (2,7,10,14,18,23,37,71,78,96,198,258,378,438,498,537):render_frame(t,caps).save(OUT/f'design-{t:03d}.png')
        return
    with ProcessPoolExecutor(max_workers=args.workers) as pool:list(pool.map(base.render_chapter,range(9)))
    listing=OUT/'chapters.txt';listing.write_text('\n'.join(f"file 'chapter-{i:02d}.mp4'" for i in range(1,10))+'\n')
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4'
    base.run(['-f','concat','-safe','0','-i',listing,'-i',source,'-map','0:v:0','-map','1:a:0','-c','copy','-t',540,'-movflags','+faststart',
              '-metadata','title=BLauncher — Premium cinematic edition','-metadata','comment=Generated concept wilderness, illustrated UI, AI narration and original synthesized score. Not actual gameplay.',OUT/NAME])
    verify()


if __name__=='__main__':main()
