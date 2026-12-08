#!/usr/bin/env python3
"""Editorial redesign. Illustrated UI, existing selected voice and original ducked score.
Not human-shot footage; no fabricated gameplay or performance measurements.
"""
import argparse
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess
import numpy as np
from PIL import Image, ImageDraw
import make_extended_trailer as base
from make_trailer import font, ease

ROOT=base.ROOT
OUT=ROOT/'promotional-media/editorial'
NAME='BLauncher-9min-editorial-redesign.mp4'
W,H=1280,720
PAPER='#eee9de'; INK='#182822'; ORANGE='#ff663d'
TITLES=['Small screen.\nBig worlds.','A place\nto begin.','Build your\nfoundation.','Find your\nnext idea.','A limit is\nnot a result.','Know your\ndevice.','Make it\nyours.','Keep what\nmatters.','Your next\nadventure.']
EYEBROWS=['BLAUNCHER','HOME','VERSIONS','DISCOVER','FRAME RATE','DEVICE','PERSONALIZE','OFFLINE + BACKUP','NEXT STOP']


def theme(chapter):
    dark=chapter in (0,3,4,7,8)
    return (INK,PAPER,'#a4b4a9') if dark else (PAPER,INK,'#53665b')


def fit(d,text,size,width):
    while d.textlength(text,font=font(size,True))>width and size>12:size-=1
    return font(size,True)


def lines(d,text,x,y,size,color,width=1100,leading=1.02):
    for line in text.split('\n'):
        f=fit(d,line,size,width)
        d.text((x,y),line,font=f,fill=color)
        y+=int(size*leading)
    return y


def paragraph(d,text,x,y,width,f,leading=1.3,fill=INK):
    rows=['']
    for word in text.split():
        trial=(rows[-1]+' '+word).strip()
        if d.textlength(trial,font=f)>width and rows[-1]:rows.append(word)
        else:rows[-1]=trial
    for row in rows:
        d.text((x,y),row,font=f,fill=fill)
        y+=round(f.size*leading)
    return y


@lru_cache(maxsize=256)
def phone(kind,tick,height):
    p=base.phone_cached(kind,tick)
    return p.resize((round(p.width*height/p.height),height),Image.Resampling.LANCZOS)


def device(im,kind,bt,cx,cy,height,maxwidth=400):
    p=phone(kind,int(bt*8)%96,height)
    if p.width>maxwidth:
        p=p.resize((maxwidth,round(p.height*maxwidth/p.width)),Image.Resampling.LANCZOS)
    # A restrained vertical camera drift, not a continuously wobbling mockup.
    y=cy-p.height//2+round(4*math.sin(bt*.4))
    im.paste(p,(cx-p.width//2,y),p)


def furniture(im,t,chapter,captions):
    bg,fg,muted=theme(chapter);d=ImageDraw.Draw(im)
    d.line((48,658,1232,658),fill=muted,width=1)
    x=48
    for text,color in [('Made by ',fg),('Arif the gamer','#ff8282' if bg==INK else '#b82e20'),(' and other developer',fg)]:
        d.text((x,676),text,font=font(13,True),fill=color);x+=d.textlength(text,font=font(13,True))
    d.text((891,679),'UNOFFICIAL / ILLUSTRATED UI',font=font(11,mono=True),fill=muted)
    for a,b,tile in captions:
        if a<=t<b:im.paste(tile,(0,0),tile);break
    return im


def loading(t,captions,chapter):
    bg,fg,muted=theme(chapter)
    im=Image.new('RGB',(W,H),bg);d=ImageDraw.Draw(im);local=t%60
    # Full-screen typographic ident. Loading is never a numbered step.
    d.text((48,38),'BLAUNCHER / GET READY',font=font(16,True),fill=fg)
    for row,col in [(0,0),(0,1),(1,0),(1,2),(2,0),(2,1),(3,0),(3,2),(4,0),(4,1)]:
        x=518+col*83;y=91+row*83
        colr=ORANGE if (row+col+int(local*3))%4==0 else fg
        d.rectangle((x,y,x+69,y+69),fill=colr)
    progress=ease(local/6)
    d.rectangle((48,545,1232,551),fill=muted)
    d.rectangle((48,545,48+int(1184*progress),551),fill=ORANGE)
    d.text((48,566),'LOADING YOUR NEXT ADVENTURE',font=font(17,True),fill=fg)
    d.text((48,584),'Animated introduction — not actual app loading time',font=font(13),fill=muted)
    return furniture(im,t,chapter,captions)


def render_frame(t,captions):
    chapter,is_loading,beat,bt,length=base.visual_state(t)
    if is_loading:return loading(t,captions,chapter)
    bg,fg,muted=theme(chapter);im=Image.new('RGB',(W,H),bg);d=ImageDraw.Draw(im)
    _,_,kind,beats=base.CHAPTERS[chapter];label,detail=beats[beat]
    d.text((48,32),'B / BLAUNCHER',font=font(17,True),fill=fg)
    d.text((48,89),EYEBROWS[chapter],font=font(13,mono=True),fill=ORANGE if bg==INK else '#b83417')
    active=kind
    if chapter==0:active='boot' if beat==0 else 'home'
    if chapter==4 and beat>=2:active='measure'
    if chapter==7:active='offline' if beat<2 else 'backup'
    mode=(beat+chapter)%4
    # Each chapter opens with a composed oversized type shot, then cuts to its scene.
    if beat==0 and bt<2.8 and chapter!=8:
        lines(d,TITLES[chapter],44,153,105,fg,width=1180)
        d.rectangle((52,430,148,438),fill=ORANGE)
        d.text((52,477),label,font=font(21,True),fill=fg)
        paragraph(d,detail,52,520,1110,font(24),leading=1.2,fill=fg)
    elif chapter==8:
        lines(d,'Your next\nadventure.',44,140,76,fg,width=680)
        d.text((52,326),f'{beat+1:02d} / {label}',font=fit(d,label,20,650),fill=ORANGE)
        paragraph(d,detail,52,370,650,font(24),leading=1.3,fill=fg)
        d.text((52,528),'blauncher-beta-download.vercel.app',font=font(22,True),fill=fg)
        qr=base.qr_image().resize((336,336),Image.Resampling.NEAREST)
        im.paste(qr,(866,163));d=ImageDraw.Draw(im)
        d.text((904,518),'SCAN TO VISIT',font=font(18,True),fill=fg)
    elif mode==0:
        # Product hero: type and device have different visual weights.
        lines(d,TITLES[chapter],44,153,74,fg,width=760)
        d.text((52,348),f'{beat+1:02d} / {label}',font=fit(d,label,22,720),fill=ORANGE if bg==INK else '#b83417')
        paragraph(d,detail,52,395,675,font(27),leading=1.3,fill=fg)
        device(im,active,bt,1020,345,455)
    elif mode==1:
        # Reverse composition with a solid colour stage.
        d.rectangle((48,133,478,572),fill=ORANGE)
        device(im,active,bt,260,355,423)
        lines(d,label.replace(' / ','\n'),527,158,52,fg,width=690)
        paragraph(d,detail,534,320,640,font(31),leading=1.35,fill=fg)
        d.text((534,524),f'STEP {beat+1:02d}',font=font(14,mono=True),fill=muted)
    elif mode==2:
        # Editorial text-only cut: a deliberate respite from the phone mockup.
        d.text((43,111),f'{beat+1:02d}',font=font(145,True),fill=ORANGE)
        lines(d,label,50,290,64,fg,width=1150)
        paragraph(d,detail,56,411,1080,font(35),leading=1.3,fill=fg)
        d.line((56,558,1210,558),fill=muted,width=2)
    else:
        # Wide feature card, with compact device detail on the opposing side.
        d.rectangle((48,140,1232,564),fill=fg)
        d.text((78,166),'A CLOSER LOOK',font=font(13,mono=True),fill=bg)
        lines(d,label,76,218,46,bg,width=760)
        paragraph(d,detail,80,333,730,font(28),leading=1.35,fill=bg)
        d.text((80,510),f'{EYEBROWS[chapter]} / STEP {beat+1:02d}',font=font(13,mono=True),fill=bg)
        device(im,active,bt,1045,365,384,330)
    # Short solid wipe at edit boundaries; most of each shot stays quiet and readable.
    if bt<.32:
        edge=int(W*ease(bt/.32));d=ImageDraw.Draw(im)
        d.rectangle((edge,0,W,H),fill=bg)
        d.rectangle((edge,0,min(W,edge+12),H),fill=ORANGE)
    return furniture(im,t,chapter,captions)


def setup():
    OUT.mkdir(parents=True,exist_ok=True)
    base.OUT=OUT
    base.render_frame=render_frame


def verify():
    path=OUT/NAME
    base.run(['-i',path,'-f','null','-'])
    data=path.read_bytes();pos=data.index(b'mvhd');v=data[pos+4];off=pos+(24 if v==1 else 16)
    scale=struct.unpack_from('>I',data,off)[0];ticks=struct.unpack_from('>Q' if v==1 else '>I',data,off+4)[0]
    assert abs(ticks/scale-540)<.05
    for second in (485,510,537):
        raw=subprocess.check_output([base.FF,'-v','error','-ss',str(second),'-i',str(path),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
        frame=Image.frombytes('RGB',(W,H),raw);code=base.zxingcpp.read_barcode(frame)
        assert code and code.text==base.SITE
        frame.save(OUT/f'qr-check-{second}.png')
    # Prove the final mux copied the exact previously approved AAC packets.
    def audio_hash(p):
        return hashlib.sha256(subprocess.check_output([base.FF,'-v','error','-i',str(p),'-map','0:a:0','-c:a','copy','-f','adts','-'])).hexdigest()
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4'
    ah=audio_hash(source);assert audio_hash(path)==ah
    report={'file':NAME,'seconds':540,'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),
            'design':'Editorial ink/paper/vermilion; four alternating compositions, typographic opening cuts, full-frame unnumbered ident',
            'audioPacketsUnchangedFromApprovedNewMusicEdition':True,'aacPacketsSha256':ah,
            'captions':'Existing acoustic alignment, burned in without timing changes',
            'qrDecodedSeconds':[485,510,537],'websiteOrApkChanged':False,
            'provenance':'AI voice and programmatically animated illustrated UI; not human-shot/device footage or gameplay benchmarks'}
    (OUT/'BLauncher-editorial-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2),flush=True)


def main():
    p=argparse.ArgumentParser();p.add_argument('--previews',action='store_true');p.add_argument('--workers',type=int,default=2);args=p.parse_args()
    setup()
    cues=json.loads((ROOT/'trailer-assets/extended-narration/alignment.json').read_text())['cues']
    (OUT/'cues.json').write_text(json.dumps(cues))
    if args.previews:
        caps=[(a,b,base.caption_tile(text)) for a,b,text in cues]
        for t in (2,7,10,23,37,51,68,81,96,111,198,258,378,462,498,537):
            render_frame(t,caps).save(OUT/f'design-{t:03d}.png')
        return
    with ProcessPoolExecutor(max_workers=args.workers) as pool:list(pool.map(base.render_chapter,range(9)))
    listing=OUT/'chapters.txt';listing.write_text('\n'.join(f"file 'chapter-{i:02d}.mp4'" for i in range(1,10))+'\n')
    source=ROOT/'promotional-media/extended/BLauncher-extended-trailer-9min-new-music.mp4'
    base.run(['-f','concat','-safe','0','-i',listing,'-i',source,'-map','0:v:0','-map','1:a:0','-c','copy','-t',540,'-movflags','+faststart',
              '-metadata','title=BLauncher — Editorial redesign',
              '-metadata','comment=AI narration, original synthesized score. Illustrated UI; not device footage.',OUT/NAME])
    verify()


if __name__=='__main__':main()
