#!/usr/bin/env python3
"""Refine only the illustrative editing cold open: intentional mouse actions, no ticks.
The eight-second duration, original zoom, full premium film and +8s subtitle offset stay.
"""
from functools import lru_cache
import json
import math
from pathlib import Path
import sys
import wave
import numpy as np
from PIL import Image, ImageDraw
import add_editor_intro as base
from make_trailer import font

ROOT=base.ROOT
OUT=ROOT/'promotional-media/natural-editor'
NAME='BLauncher-premium-natural-editor-9m08s.mp4'
ORIGINAL_ZOOM=base.render_intro
# Nonuniform timing: genuine holds, a curved drag, a short trim correction, review, Home.
CURSOR_KEYS=[
    (0.00,116,183),(.38,116,183),(.52,110,184),(.83,110,184),
    (1.78,293,562),(2.02,293,562),(2.44,515,563),(2.62,515,563),
    (2.93,490,563),(3.15,497,563),(3.38,497,563),
    (3.72,248,528),(4.04,274,528),(4.25,274,528),(4.44,274,528),
    (4.87,839,473),(5.00,839,473),
]


def smooth(u):
    u=max(0.,min(1.,u));return u*u*(3-2*u)


def cursor(t):
    for (a,x0,y0),(b,x1,y1) in zip(CURSOR_KEYS,CURSOR_KEYS[1:]):
        if a<=t<=b:
            u=(t-a)/(b-a);s=smooth(u)
            if x0==x1 and y0==y1:return float(x0),float(y0)
            # Slightly asymmetric spatial arc, zero at the endpoints. No random jitter.
            bend=math.sin(math.pi*u)*(1+.22*math.sin(u*math.pi*2))
            distance=math.hypot(x1-x0,y1-y0)
            arc=min(31,distance*.075)
            return x0+(x1-x0)*s-(y1-y0)/distance*arc*bend,y0+(y1-y0)*s+(x1-x0)/distance*arc*bend
    return tuple(map(float,CURSOR_KEYS[-1][1:]))


def trim(t):
    if t<2.62:return 0
    if t<2.93:return 25*smooth((t-2.62)/.31)
    return 25-5*smooth((t-2.93)/.22)


def review_time(t):
    if 3.72<=t<4.04:return 1.4*smooth((t-3.72)/.32)
    if 4.04<=t<4.30:return 1.4
    return 0.


@lru_cache(maxsize=40)
def review_frame(tick):
    return base.frame_at(base.SOURCE,tick/24).resize((640,360),Image.Resampling.LANCZOS)


def editor_frame(t,opening):
    im=base.editor_frame(0,opening,motion=False);d=ImageDraw.Draw(im)
    # A coherent short editing pass: select -> drag/drop -> trim -> check -> Home -> fullscreen.
    if .5<=t<1.78:
        d.rounded_rectangle((23,152,212,209),radius=3,outline='#bbc0c8',width=1)
    d.rectangle((936,385,1265,450),fill='#191a1e')
    d.text((941,393),'Opening sequence' if t>=1.78 else 'Media bin',font=font(12),fill=base.WHITE)
    d.text((941,421),'Selected clip · video + linked audio' if t>=1.78 else 'Select a clip to add to the timeline',font=font(11),fill=base.MUTED)
    # Remove unused keyframe diamonds: the pointer no longer clicks unrelated inspector controls.
    for yy in (159,321):d.rectangle((1245,yy-8,1262,yy+8),fill='#191a1e')
    # Redraw video track so a ripple trim also moves the following clips, not a spurious gap.
    d.rectangle((230,536,1279,590),fill='#1c1d21')
    amount=round(trim(t))
    if t>=1.78:
        right=517-amount
        d.rounded_rectangle((233,541,right,585),radius=4,fill='#226757',outline='#b2d8ce',width=1)
        for n in range(4):
            x=242+n*58
            width=min(55,right-8-x)
            if width>0:im.paste(base.thumb(55,31).crop((0,0,width,31)),(x,547))
        d=ImageDraw.Draw(im)
        d.line((237,547,237,579),fill='#d6e8e3',width=2)
        d.line((right-4,547,right-4,579),fill='#d6e8e3',width=2)
    for n,label in enumerate(('Home + versions','Discover','Your settings','Website + QR')):
        x=522+n*178-amount
        d.rounded_rectangle((x,541,x+171,585),radius=4,fill='#314a63')
        d.text((x+10,553),label,font=font(11),fill=base.WHITE)
    # A stationary playhead while editing, moving only when the user-like scrub occurs.
    seconds=review_time(t);play=248+seconds*18.2
    d.line((play,531,play,660),fill=base.WHITE,width=1)
    d.polygon([(play-5,530),(play+5,530),(play+5,537),(play,542),(play-5,537)],fill=base.WHITE)
    if seconds>0:
        im.paste(review_frame(round(seconds*24)),base.PREVIEW[:2]);d=ImageDraw.Draw(im)
    d.rectangle((259,465,378,483),fill='#111215')
    d.text((263,468),f'00:00:{int(seconds):02d}:{round(seconds%1*24):02d}',font=font(10,mono=True),fill=base.CYAN)
    # Ghost thumbnail follows the actual pointer with a constant grab offset.
    x,y=cursor(t)
    if .83<=t<1.78:
        tx,ty=round(x-60),round(y-25)
        shadow=Image.new('RGBA',(144,83),(0,0,0,90));im.paste(shadow,(tx+3,ty+4),shadow)
        tile=base.thumb(140,79);im.paste(tile,(tx,ty));d=ImageDraw.Draw(im)
        d.rectangle((tx,ty,tx+140,ty+79),outline='#b2d8ce',width=1)
    if 2.62<t<3.22:
        # Quiet contextual feedback, not pulsing click rings or floating decorations.
        right=517-amount
        d.rounded_rectangle((right-81,597,right+93,622),radius=4,fill='#3c3e44')
        d.text((right-70,603),f'End 00:00:14:{round((25-amount)*.7):02d}',font=font(10,mono=True),fill=base.WHITE)
    if 4.30<=t<4.65:
        d.rounded_rectangle((480,397,676,427),radius=6,fill='#202328')
        d.text((496,406),'Home  ·  Go to start',font=font(12),fill=base.WHITE)
    if t<4.99:
        if 2.4<t<3.4:
            d.line((x-9,y,x+9,y),fill=base.WHITE,width=2)
            d.line((x-9,y,x-5,y-4),fill=base.WHITE,width=1);d.line((x-9,y,x-5,y+4),fill=base.WHITE,width=1)
            d.line((x+9,y,x+5,y-4),fill=base.WHITE,width=1);d.line((x+9,y,x+5,y+4),fill=base.WHITE,width=1)
        else:
            d.polygon([(x,y),(x+2,y+19),(x+7,y+13),(x+14,y+13)],fill=base.WHITE,outline='#090a0c')
    return im


def render_intro(t,opening):
    # Use precisely the previous camera crop/easing/resolution resolve, no zoom redesign.
    return ORIGINAL_ZOOM(t,opening,editor_renderer=editor_frame)


def ambient_samples():
    # Continuous, slowly faded low-level pad only. No clicks, ticks, taps or timed impulses.
    t=np.arange(base.INTRO*base.RATE,dtype=np.float64)/base.RATE
    attack=np.sin(np.minimum(t/1.8,1)*math.pi/2)**2
    release=np.sin(np.minimum((base.INTRO-t)/1.8,1)*math.pi/2)**2
    y=(.010*np.sin(2*math.pi*146.832*t)+.006*np.sin(2*math.pi*220*t)+.004*np.sin(2*math.pi*293.665*t))*attack*release
    return np.repeat(y[:,None],2,axis=1)


def intro_sound():
    samples=ambient_samples();assert float(np.max(np.abs(samples)))<.021
    with wave.open(str(base.OUT/'editor-intro.wav'),'wb') as w:
        w.setnchannels(2);w.setsampwidth(2);w.setframerate(base.RATE)
        w.writeframes((samples*32767).astype('<i2').tobytes())


def main():
    base.OUT=OUT;base.NAME=NAME;base.render_intro=render_intro;base.intro_sound=intro_sound
    base.main()
    if '--previews' in sys.argv:return
    path=OUT/'BLauncher-editor-intro-verification.json'
    report=json.loads(path.read_text());report.update({
        'editingRefinement':'Only editor interaction choreography changed: nonuniform holds, curved grabbed-clip drag, ripple trim with correction, deliberate review, Home, fullscreen. Original zoom reused.',
        'intro':'Illustrative CapCut-style editing: deliberate clip selection, grabbed drag/drop, ripple trim and correction, brief review, Home and fullscreen zoom',
        'tickClickSoundsRemoved':True,'introAudio':'Continuous quiet pad only, no per-action sound effects',
        'loadingMainFilmNarrationSubtitlesCreditsAndQr':'Same full premium source and eight-second offset, checked by inherited export verification',
    })
    (OUT/'BLauncher-natural-editor-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print('Natural editing intro and tick-free audio verified.',flush=True)


if __name__=='__main__':main()
