#!/usr/bin/env python3
"""Reproducible 75-second voice-ready motion-graphics trailer. No gameplay or invented FPS.
Install: pillow==11.3.0 qrcode==8.2 imageio-ffmpeg==0.6.0 zxing-cpp==2.3.0
Uses original procedural artwork and installed DejaVu fonts (not external footage/music).
Creator supplies their own voice: this export intentionally has no audio track.
"""
from pathlib import Path
import argparse
import hashlib
import json
import math
import subprocess
import textwrap

from PIL import Image, ImageDraw, ImageFont
import imageio_ffmpeg
import qrcode
import qrcode.image.svg
import zxingcpp

ROOT = Path(__file__).resolve().parents[1]
SITE = 'https://blauncher-beta-download.vercel.app/'
MEDIA = ROOT / 'promotional-media'
ASSETS = ROOT / 'download-site/assets'
W, H, FPS, DURATION = 1280, 720, 24, 75
FONT = Path('/usr/share/fonts/truetype/dejavu')
BG = '#111c15'
WHITE = '#edf4e4'
LIME = '#c2f15b'
MUTED = '#b3c7ac'

# start, end, eyebrow, headline, card text, narration
SCENES = [
 (0, 7, 'BLAUNCHER / ANDROID', ['SMALL SCREEN.', 'BIG WORLDS.'],
  'Minecraft Java. In your pocket.\nYour next adventure starts here.',
  'Small screen. Big worlds. Meet BLauncher, an open-source Minecraft Java launcher for Android.'),
 (7, 15, '01 / A FRESH FOUNDATION', ['ZALITH 2.9.2.', 'BLAUNCHER AT HEART.'],
  'Updated upstream foundation.\nYour BLauncher customizations stay.',
  'Updated with Zalith Launcher two point nine point two, while keeping BLauncher settings, controls, and creator credit.'),
 (15, 23, '02 / FIND YOUR NEXT OBSESSION', ['DISCOVER.', 'MAKE IT YOURS.'],
  'Modrinth + CurseForge integrations.\nDownload availability depends on provider permissions.',
  'Discover mods through Modrinth and CurseForge integrations. Downloads depend on connectivity, provider access, and project permissions.'),
 (23, 35, '03 / KNOW THE DIFFERENCE', ['FPS LIMIT', 'IS NOT MEASURED FPS.'],
  'A target is a setting, not a benchmark.\nMeasured output counts renderer submissions over time.',
  'Choose an FPS limit, then observe measured output. The target does not create extra frames. The overlay measures renderer submissions, not your screen refresh rate.'),
 (35, 45, '04 / MORE INFORMATION. FEWER PROMISES.', ['YOUR PHONE.', 'YOUR LIMITS.'],
  'Hardware, renderer, mods, VSync and heat matter.\nRust stage 1 is not a proven FPS boost.',
  'Performance depends on hardware, renderer, mods, VSync, and heat. Start conservatively. Protection is advisory, and Rust stage one is not a guaranteed speed boost.'),
 (45, 54, '05 / YOUR SETUP. YOUR WAY.', ['PERSONALIZE.', 'GO OFFLINE PREPARED.'],
  'Custom colours, wallpapers and controls.\nOffline play needs installed files and valid account requirements.',
  'Personalize colours, wallpapers, and controls. Offline mode can use games already installed, when required files and account conditions are satisfied.'),
 (54, 63, '06 / KEEP WHAT MATTERS', ['YOUR WORLDS.', 'WORTH KEEPING.'],
  'Settings → Other → Backup.\nEncrypted ZIP export + restore. Keep your password.',
  'Protect your worlds with encrypted ZIP backups in Settings, Other, Backup. Keep your password and a separate copy before testing an update.'),
 (63, 75, 'YOUR NEXT ADVENTURE STARTS HERE', ['GET BLAUNCHER.', 'MAKE IT YOURS.'],
  'Android 8+ · Free and open source.\nTest preview: back up first. Device testing still needed.',
  'Scan the code or follow the website link for BLauncher. Android eight and newer. This is a test preview: back up first, then explore.'),
]


def font(size, bold=False, mono=False):
    name = 'DejaVuSansMono.ttf' if mono else ('DejaVuSans-Bold.ttf' if bold else 'DejaVuSans.ttf')
    return ImageFont.truetype(str(FONT / name), size)


def wrapped(draw, text, x, y, max_width, f, color=MUTED, leading=1.55):
    for paragraph in text.split('\n'):
        line = ''
        for word in paragraph.split():
            candidate = (line + ' ' + word).strip()
            if draw.textlength(candidate, font=f) > max_width and line:
                draw.text((x, y), line, font=f, fill=color)
                y += int(f.size * leading)
                line = word
            else:
                line = candidate
        draw.text((x, y), line, font=f, fill=color)
        y += int(f.size * leading)
    return y


def generate_qr_and_text():
    MEDIA.mkdir(exist_ok=True)
    ASSETS.mkdir(exist_ok=True)
    code = qrcode.QRCode(error_correction=qrcode.constants.ERROR_CORRECT_M, box_size=12, border=4)
    code.add_data(SITE)
    code.make(fit=True)
    png = code.make_image(fill_color='black', back_color='white').convert('RGB')
    png.save(ASSETS / 'website-qr.png')
    code.make_image(image_factory=qrcode.image.svg.SvgPathFillImage).save(ASSETS / 'website-qr.svg')
    assert zxingcpp.read_barcode(png).text == SITE, 'Generated QR must decode to the exact website'
    script = ['BLAUNCHER — 75-SECOND TRAILER / CREATOR VOICE SCRIPT',
              'Record in your own voice. Suggested pace: about 165 words/minute.',
              'The MP4 is intentionally silent and captioned, ready for your recording.',
              'This is a motion-graphics explainer, not gameplay footage or a performance benchmark.', '', 'Website: ' + SITE, '']
    srt = []
    for index, (start, end, label, headline, detail, narration) in enumerate(SCENES, 1):
        script += [f'{start:02d}s–{end:02d}s | {label}', narration, '']
        stamp = lambda second: f'00:{second // 60:02d}:{second % 60:02d},000'
        srt += [str(index), stamp(start) + ' --> ' + stamp(end), '\n'.join(headline), detail, '']
    text = '\n'.join(script)
    (ROOT / 'download-site/trailer-script.txt').write_text(text, encoding='utf-8')
    (MEDIA / 'BLauncher-trailer-script.txt').write_text(text, encoding='utf-8')
    (MEDIA / 'BLauncher-trailer-captions.srt').write_text('\n'.join(srt), encoding='utf-8')
    return png


def island(draw, cx, cy, t):
    # Original decorative isometric block island: no fake gameplay or device screenshot.
    halfw, halfh = 25, 13
    for row in range(7):
        for col in range(7):
            if (row in (0, 6) and col in (0, 6)) or (row == 0 and col == 5):
                continue
            x, y = cx + (col-row)*halfw, cy + (col+row-6)*halfh
            depth = 40 + int(10*math.sin(row+col))
            top = [(x,y-halfh),(x+halfw,y),(x,y+halfh),(x-halfw,y)]
            draw.polygon([(x-halfw,y),(x,y+halfh),(x,y+halfh+depth),(x-halfw,y+depth)], fill='#314631')
            draw.polygon([(x,y+halfh),(x+halfw,y),(x+halfw,y+depth),(x,y+halfh+depth)], fill='#243827')
            draw.polygon(top, fill=['#648944','#86aa4e','#71943d'][(row*3+col)%3], outline='#9bb265')
    for x,y in [(cx-95,cy-60),(cx+30,cy-60),(cx+110,cy+8)]:
        draw.rectangle((x-5,y-40,x+5,y+10), fill='#9a7651')
        draw.polygon([(x,y-116),(x+32,y-48),(x+20,y-48),(x+42,y-22),(x-42,y-22),(x-20,y-48),(x-32,y-48)], fill='#b1d973', outline='#cee99f')
    draw.ellipse((cx-120,cy+154,cx+120,cy+173), fill='#18291c')
    for i in range(5):
        x=cx-170+i*85
        y=cy-168+14*math.sin(t*.8+i)
        draw.line((x-4,y,x+4,y),fill='#96b67f')
        draw.line((x,y-4,x,y+4),fill='#96b67f')


def render_frame(time, qr):
    index = next(i for i, item in enumerate(SCENES) if item[0] <= time < item[1])
    start,end,label,headline,detail,_ = SCENES[index]
    progress = (time-start)/(end-start)
    image = Image.new('RGB',(W,H),BG)
    draw = ImageDraw.Draw(image)
    # Slow grid drift and thin editorial framing, keeping text high-contrast and static.
    for x in range(-45,W+45,45):
        shift=int(time*2)%45
        draw.line((x+shift,0,x+shift,H), fill='#1b2d1e')
    for y in range(0,H,45): draw.line((0,y,W,y),fill='#1b2d1e')
    draw.rectangle((34,28,W-34,H-30),outline='#3b5136',width=1)
    draw.text((64,52),'B / BLAUNCHER',font=font(18,True),fill=WHITE)
    draw.text((880,56),'VOICE-READY / CAPTIONED',font=font(12,mono=True),fill=MUTED)
    draw.line((64,96,W-64,96),fill='#415936')
    draw.text((64,135),label,font=font(14,mono=True),fill=LIME)
    # Long headlines shrink to fit; every scene is fully visible at phone-view scale.
    title_size=54
    while any(draw.textlength(line,font=font(title_size,True))>790 for line in headline): title_size-=1
    f=font(title_size,True)
    for line_no,line in enumerate(headline):
        draw.text((60,185+line_no*(title_size+8)),line,font=f,fill=WHITE if line_no==0 else LIME)
    wrapped(draw,detail,64,367,740,font(22),leading=1.6)
    if index==7:
        # A generous 4-module quiet zone is built in. Held for the whole final 12 seconds.
        small=qr.resize((300,300),Image.Resampling.NEAREST)
        image.paste(small,(894,182))
        draw=ImageDraw.Draw(image)
        draw.text((917,501),'SCAN TO EXPLORE',font=font(15,True),fill=LIME)
        draw.text((64,514),'blauncher-beta-download.vercel.app',font=font(22,True),fill=WHITE)
        assert draw.textlength('blauncher-beta-download.vercel.app',font=font(22,True))<795
    else:
        island(draw,1025,385+int(4*math.sin(time)),time)
        draw.text((890,565),'ORIGINAL MOTION ART',font=font(11,mono=True),fill=MUTED)
    draw.line((64,590,W-64,590),fill='#415936')
    prefix='Made by '
    x=64
    for text,color in [(prefix,WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        draw.text((x,611),text,font=font(15,True),fill=color)
        x+=draw.textlength(text,font=font(15,True))
    draw.text((64,645),'Unofficial Modified Version · GPL-3.0 · Not affiliated with Mojang or Microsoft',font=font(11),fill=MUTED)
    draw.text((1098,614),f'{index+1:02d} / 08',font=font(13,mono=True),fill=LIME)
    draw.rectangle((64,681,W-64,684),fill='#354c31')
    draw.rectangle((64,681,64+int((W-128)*time/DURATION),684),fill=LIME)
    # Small progress marker, not a flashing transition. Text stays readable throughout.
    draw.rectangle((64,169,64+int(60*progress),171),fill=LIME)
    return image


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--assets-only',action='store_true')
    args=parser.parse_args()
    qr=generate_qr_and_text()
    if args.assets_only: return
    output=MEDIA/'BLauncher-trailer-75s.mp4'
    command=[imageio_ffmpeg.get_ffmpeg_exe(),'-y','-f','rawvideo','-vcodec','rawvideo',
             '-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-',
             '-an','-c:v','libx264','-preset','veryfast','-crf','22','-pix_fmt','yuv420p',
             '-movflags','+faststart','-metadata','title=BLauncher — Small screen. Big worlds.',
             '-metadata','comment=75-second captioned explainer; creator voice recording pending. No gameplay benchmarks.',str(output)]
    with subprocess.Popen(command,stdin=subprocess.PIPE,stderr=subprocess.DEVNULL) as process:
        for frame in range(DURATION*FPS):
            image=render_frame(frame/FPS,qr)
            if frame in (0,26*FPS,69*FPS):
                image.save(MEDIA/f'frame-{frame//FPS:02d}.png')
            process.stdin.write(image.tobytes())
        process.stdin.close()
        if process.wait()!=0: raise RuntimeError('FFmpeg trailer encoding failed')
    final=Image.open(MEDIA/'frame-69.png')
    decoded=zxingcpp.read_barcode(final.crop((894,182,1194,482)))
    assert decoded and decoded.text==SITE,'Final title card QR must decode'
    # Decode a QR from the actual compressed movie, not only from source artwork.
    checked=subprocess.check_output([imageio_ffmpeg.get_ffmpeg_exe(),'-v','error','-ss','69',
        '-i',str(output),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
    compressed=Image.frombytes('RGB',(W,H),checked)
    decoded=zxingcpp.read_barcode(compressed)
    assert decoded and decoded.text==SITE,'Encoded video QR must decode'
    report={'durationSeconds':DURATION,'frames':DURATION*FPS,'fps':FPS,'width':W,'height':H,
            'audio':'intentionally absent; creator voice pending','site':SITE,'qrDecodedFromEncodedVideo':True,
            'size':output.stat().st_size,'sha256':hashlib.sha256(output.read_bytes()).hexdigest(),
            'limitations':['motion-graphics explainer, not gameplay footage','no benchmark/FPS increase claim','not a physical-device test']}
    (MEDIA/'trailer-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2))


if __name__=='__main__': main()
