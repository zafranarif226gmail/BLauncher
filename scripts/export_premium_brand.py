#!/usr/bin/env python3
"""Vector-clean adaptation of the user-selected B doorway concept; one mark everywhere.
Requires Pillow 11.3.0 and aggdraw 1.3.19. Does not touch game data or signing keys.
"""
from pathlib import Path
import re
import shutil
import zipfile
import aggdraw
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parents[1]
GREEN='#001e15'; IVORY='#fff8e4'; EMERALD='#12b87b'
PATH='M248 210 H595 C680 210 745 267 745 350 C745 420 714 459 662 483 C756 496 810 560 810 650 C810 740 745 814 650 814 H448 Q442 814 442 808 V766 Q442 758 450 758 H488 Q497 758 497 750 V711 Q497 702 506 702 H545 Q553 702 553 693 V655 Q553 646 562 646 H596 Q608 646 608 632 V544 Q608 531 594 531 H510 Q497 531 497 518 V488 Q497 474 510 474 H594 Q608 474 608 460 V335 Q608 321 594 321 H400 Q385 321 385 336 V691 Q385 702 374 702 H340 Q329 702 329 714 V749 Q329 758 318 758 H284 Q272 758 272 770 V808 Q272 814 266 814 H248 Q213 814 213 779 V246 Q213 210 248 210 Z'


def svg():
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024"><title>BLauncher</title><rect width="1024" height="1024" fill="{GREEN}"/><path d="{PATH}" fill="{IVORY}"/><path d="M393 758 H442 V814 H393 Q385 814 385 806 V766 Q385 758 393 758 Z" fill="{EMERALD}"/></svg>\n'


def mark(size=1024,foreground=False,monochrome=False):
    # Render curves at 2x for clean small-size exports; adaptive foreground fits safe circle.
    n=size*2;im=Image.new('RGBA',(n,n),(0,0,0,0) if foreground else GREEN)
    scale=(.72 if foreground else 1)*n/1024;off=(n-1024*scale)/2
    def transform(x,y):return x*scale+off,y*scale+off
    def path_draw(data,color):
        tokens=re.findall(r'[MLHVCQZ]|-?\d+(?:\.\d+)?',data);i=0;p=aggdraw.Path();x=y=0
        while i<len(tokens):
            c=tokens[i];i+=1
            count={'M':2,'L':2,'H':1,'V':1,'C':6,'Q':4,'Z':0}[c]
            v=[float(z) for z in tokens[i:i+count]];i+=count
            if c=='M':x,y=v;p.moveto(*transform(x,y))
            elif c=='L':x,y=v;p.lineto(*transform(x,y))
            elif c=='H':x=v[0];p.lineto(*transform(x,y))
            elif c=='V':y=v[0];p.lineto(*transform(x,y))
            elif c=='C':
                p.curveto(*transform(v[0],v[1]),*transform(v[2],v[3]),*transform(v[4],v[5]));x,y=v[4:]
            elif c=='Q':
                qx,qy,ex,ey=v;p.curveto(*transform(x+2*(qx-x)/3,y+2*(qy-y)/3),*transform(ex+2*(qx-ex)/3,ey+2*(qy-ey)/3),*transform(ex,ey));x,y=ex,ey
            else:p.close()
        ctx=aggdraw.Draw(im);ctx.path(p,aggdraw.Brush(color));ctx.flush()
    path_draw(PATH,'#ffffff' if monochrome else IVORY)
    path_draw('M393 758 H442 V814 H393 Q385 814 385 806 V766 Q385 758 393 758 Z','#ffffff' if monochrome else EMERALD)
    return im.resize((size,size),Image.Resampling.LANCZOS)


def main():
    brand=ROOT/'brand';brand.mkdir(exist_ok=True)
    (brand/'blauncher-logo.svg').write_text(svg());mark().save(brand/'blauncher-logo.png')
    mark(1024,True).save(brand/'blauncher-foreground.png')
    (ROOT/'download-site/assets/logo.svg').write_text(svg())
    res=ROOT/'ZalithLauncher/src/main/res'
    mark().save(ROOT/'ZalithLauncher/src/main/ic_launcher-playstore.png')
    for name in ('ic_launcher_foreground.png','ic_launcher_foreground_png.png'):
        mark(1024,True).save(res/'drawable'/name)
    (res/'values/ic_launcher_background.xml').write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<resources><color name="ic_launcher_background">{GREEN}</color></resources>\n')
    (res/'drawable/ic_launcher_monochrome.xml').write_text(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="1024" android:viewportHeight="1024"><group android:pivotX="512" android:pivotY="512" android:scaleX="0.72" android:scaleY="0.72"><path android:fillColor="#ffffff" android:pathData="{PATH}"/><path android:fillColor="#ffffff" android:pathData="M385 758 H442 V814 H385 Z"/></group></vector>\n')
    for density,size in (('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
        for suffix in ('','_round'):
            image=mark(size)
            if suffix:
                mask=Image.new('L',(size*4,size*4));ImageDraw.Draw(mask).ellipse((0,0,size*4-1,size*4-1),fill=255)
                image.putalpha(mask.resize((size,size),Image.Resampling.LANCZOS))
            image.save(res/f'mipmap-{density}/ic_launcher{suffix}.webp',lossless=True)
    out=ROOT/'promotional-media/logos';out.mkdir(parents=True,exist_ok=True)
    for filename,source in [('BLauncher-premium-logo.png','blauncher-logo.png'),('BLauncher-premium-logo.svg','blauncher-logo.svg'),('BLauncher-premium-adaptive-foreground.png','blauncher-foreground.png')]:
        shutil.copyfile(brand/source,out/filename)
    with zipfile.ZipFile(out/'BLauncher-premium-logos.zip','w',zipfile.ZIP_DEFLATED) as z:
        for p in sorted(out.glob('BLauncher-premium-*')):
            if p.suffix!='.zip':z.write(p,p.name)
    print('Exported canonical logo to trailer, website and every Android icon density.')


if __name__=='__main__':main()
