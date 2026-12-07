#!/usr/bin/env python3
"""75s animated, SILENT voice-ready trailer with a source-informed landscape phone.
Dependencies: pillow==11.3.0 qrcode==8.2 imageio-ffmpeg==0.6.0 zxing-cpp==2.3.0
No emulator, gameplay recording or invented FPS. Creator supplies their own audio.
"""
from pathlib import Path
from functools import lru_cache
import argparse
import hashlib
import json
import math
import subprocess

from PIL import Image, ImageDraw, ImageFont, ImageFilter
import imageio_ffmpeg
import qrcode
import qrcode.image.svg
import zxingcpp

ROOT = Path(__file__).resolve().parents[1]
SITE = 'https://blauncher-beta-download.vercel.app/'
MEDIA = ROOT / 'promotional-media'
ASSETS = ROOT / 'download-site/assets'
W, H, FPS, DURATION = 1280, 720, 24, 75
OUTPUT_NAME = 'BLauncher-trailer-animated-75s.mp4'
FONT = Path('/usr/share/fonts/truetype/dejavu')
BG, WHITE, LIME, MUTED = '#0b1414', '#edf4e4', '#c2f15b', '#b3c7ac'

# Quicker 5–7s feature beats, plus a clear 10s QR end card.
# start, end, label, headline, concise caption, voice script, illustrated screen
SCENES = [
 (0, 5, 'BLAUNCHER / SCREEN ON', ['POCKET SIZE.', 'WORLD READY.'],
  'Screen on. BLauncher appears.\nIllustrated phone, not a device recording.',
  'Small screen, big worlds. This is BLauncher: Minecraft Java on Android, made for your next adventure.', 'boot'),
 (5, 11, '01 / OPEN YOUR LAUNCHER', ['YOUR HOME.', 'YOUR NEXT WORLD.'],
  'Version cards and a launch action menu.\nOptional intro videos can be skipped.',
  'Open the launcher, skip the optional intro, and find your version cards, account tools, and launch controls.', 'home'),
 (11, 17, '02 / BUILD YOUR SETUP', ['CHOOSE A VERSION.', 'MAKE A PROFILE.'],
  'Manage installed versions and game files.\nMinecraft account and ownership rules apply.',
  'Manage installed versions and choose your setup. Game files, runtimes, Minecraft ownership, and account requirements still matter.', 'versions'),
 (17, 23, '03 / DISCOVER SOMETHING NEW', ['MODS.', 'YOUR WAY.'],
  'Modrinth + CurseForge integrations.\nAccess and downloads depend on provider permissions.',
  'Explore mods through Modrinth and CurseForge integrations. Search and downloads depend on connectivity, provider access, and project permissions.', 'mods'),
 (23, 30, '04 / SET YOUR TARGET', ['CHOOSE A LIMIT.', 'NOT A PROMISE.'],
  'Settings → Other → FPS controls.\nThe animated slider is a target-setting example.',
  'In Other settings, choose an FPS limit. The selected target changes a game option; it does not create frames or guarantee performance.', 'fps'),
 (30, 36, '05 / READ WHAT IS MEASURED', ['FPS LIMIT ≠', 'MEASURED FPS.'],
  'Measured renderer submissions over time.\nNo benchmark numbers are invented here.',
  'Measured output counts renderer submissions over time, not screen refresh. Unknown data stays blank. There are no invented benchmark results here.', 'measure'),
 (36, 42, '06 / STAY IN CONTROL', ['YOUR PHONE.', 'YOUR LIMITS.'],
  'Hardware, VSync, mods and heat matter.\nProtection is advisory; Rust stage 1 is partial.',
  'Hardware, renderer, mods, VSync, and heat all affect results. Start conservatively. Device protection is advisory, not a cooling system.', 'protection'),
 (42, 48, '07 / MAKE IT FEEL LIKE YOU', ['NEW COLOURS.', 'SAME ADVENTURE.'],
  'Personalize wallpaper, colours and controls.\nIllustrated theme changes, not actual app footage.',
  'Make the setup yours with colours, wallpapers, controls, and profiles. The updated Zalith foundation keeps BLauncher customizations and creator credit.', 'themes'),
 (48, 54, '08 / PREPARE TO UNPLUG', ['ALREADY INSTALLED?', 'TAKE IT OFFLINE.'],
  'Offline mode handles lost connectivity.\nRequired files and account conditions still apply.',
  'Offline mode handles lost connectivity. Installed games still need all required files and valid account conditions. Online servers need internet.', 'offline'),
 (54, 61, '09 / KEEP WHAT MATTERS', ['YOUR WORLDS.', 'WORTH KEEPING.'],
  'Settings → Other → Backup.\nEncrypted ZIP. Keep the password and a separate copy.',
  'Find Backup below the creator credit in Other settings. Export encrypted ZIP files, keep your password, and protect a separate copy before testing.', 'backup'),
 (61, 65, '10 / OPEN SOURCE. STILL EVOLVING.', ['ZALITH 2.9.2.', 'BLAUNCHER AT HEART.'],
  'Android 8+ · Universal debug preview.\nRust stage 1 is not a proven speed boost.',
  'Android eight and newer. Open source. A test preview, not a completed Rust rewrite.', 'home'),
 (65, 75, 'SCAN IT. SAVE IT. MAKE IT YOURS.', ['GET BLAUNCHER.', 'BUILD YOUR NEXT.'],
  'Scan the QR or follow the website link.\nBack up first. Phone testing is still needed.',
  'Scan the website code, download BLauncher, and make it yours. Back up first, check compatibility, and test on your phone before relying on this preview.', 'qr'),
]


@lru_cache(maxsize=100)
def font(size, bold=False, mono=False):
    name = 'DejaVuSansMono.ttf' if mono else ('DejaVuSans-Bold.ttf' if bold else 'DejaVuSans.ttf')
    return ImageFont.truetype(str(FONT / name), size)


def ease(value):
    x = max(0., min(1., value))
    return 1 - (1 - x) ** 3


def wrapped(draw, text, x, y, max_width, f, color=MUTED, leading=1.5):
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
    assert zxingcpp.read_barcode(png).text == SITE
    script = ['BLAUNCHER — ANIMATED 75-SECOND TRAILER / FAST CREATOR VOICE SCRIPT',
              'Record in your own voice. Brisk delivery: roughly 180–200 words/minute with short pauses.',
              'Shorter feature beats and a denser script than the first edition. No speech or sped-up audio is generated.',
              'The MP4 is intentionally silent. Add your voice recording in your editor.',
              'Phone screens are source-informed illustrations, not emulator/device captures or gameplay benchmarks.', '', 'Website: ' + SITE, '']
    srt = []
    for index, (start, end, label, headline, detail, narration, screen) in enumerate(SCENES, 1):
        script += [f'{start:02d}s–{end:02d}s | {label}', narration, '']
        stamp = lambda second: f'00:{second // 60:02d}:{second % 60:02d},000'
        srt += [str(index), stamp(start) + ' --> ' + stamp(end), '\n'.join(headline), detail, '']
    text = '\n'.join(script)
    (ROOT / 'download-site/trailer-script.txt').write_text(text, encoding='utf-8')
    (MEDIA / 'BLauncher-trailer-script.txt').write_text(text, encoding='utf-8')
    (MEDIA / 'BLauncher-trailer-captions.srt').write_text('\n'.join(srt), encoding='utf-8')
    return png


@lru_cache(maxsize=2)
def branding():
    # This exact BLauncher artwork is already in the APK source tree. The hosted
    # APK inspector verifies the same decoded artwork in the published binary before rendering.
    return Image.open(ROOT / 'ZalithLauncher/src/main/res/drawable/ic_launcher_foreground.png').convert('RGB')


def panel(draw, box, fill='#202e30', outline='#344546', radius=22):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=2)


def screen_ui(kind, local_time):
    """Source-informed diagram of real routes, never represented as a screenshot."""
    image = Image.new('RGB', (1000, 510), '#142122')
    d = ImageDraw.Draw(image)
    theme = ['#b6de89', '#dbb6e4', '#9ecfef', '#f3c08c'][int(local_time / 1.3) % 4] if kind == 'themes' else '#b6de89'
    if kind == 'boot':
        # Power-on animation, packaged branding reveal, then an illustrative home.
        if local_time < .65:
            image.paste('#030809', (0, 0, 1000, 510))
            d.line((500,220,500,268), fill=theme, width=8)
            d.arc((464,220,536,292), 310, 590, fill=theme, width=7)
            return image
        art = branding().resize((1000, 546), Image.Resampling.LANCZOS)
        image.paste(art, (0, -18))
        veil = Image.new('RGB', image.size, '#081519')
        image = Image.blend(veil, image, ease((local_time - .65) / .65))
        d = ImageDraw.Draw(image)
        panel(d, (330,380,670,460), fill='#102429')
        d.text((367,397), 'BLauncher', font=font(38, True), fill=WHITE)
        d.text((825,26), 'Skip intro', font=font(20, True), fill=WHITE)
        if local_time > 3.4:
            image = Image.blend(image, screen_ui('home', local_time), ease((local_time-3.4)/.6))
        return image
    d.rectangle((0,0,1000,66), fill='#1d2c2d')
    d.text((28,18), 'BLauncher', font=font(25,True), fill=WHITE)
    for x, label in [(340,'Home'), (475,'Versions'), (640,'Download'), (835,'Settings')]:
        active = ((kind in ('home','offline') and label=='Home') or (kind=='versions' and label=='Versions') or
                  (kind=='mods' and label=='Download') or (kind in ('fps','measure','protection','themes','backup') and label=='Settings'))
        d.text((x,23),label,font=font(19,True),fill=theme if active else '#a0b7b7')
        if active: d.rectangle((x,59,x+65,62),fill=theme)
    if kind in ('home','offline'):
        panel(d,(25,90,665,205))
        d.text((48,112),'Made by Arif the gamer',font=font(25,True),fill='#ff8282')
        d.text((48,155),'and other developer · Unofficial Modified Version',font=font(17),fill=WHITE)
        panel(d,(25,223,665,468))
        d.text((48,246),'Your version cards',font=font(26,True),fill=WHITE)
        d.text((48,292),'Choose or install a game version',font=font(22),fill='#adc2bd')
        d.text((48,335),'Keep game files ready before going offline.',font=font(18),fill='#adc2bd')
        panel(d,(690,90,975,468),fill='#24383a')
        d.text((711,119),'Add an account',font=font(23,True),fill=WHITE)
        d.text((712,167),'Select version',font=font(20),fill='#b4c9c3')
        panel(d,(713,370,952,440),fill=theme,outline=theme)
        d.text((781,385),'Launch',font=font(26,True),fill='#102321')
        if kind=='offline':
            panel(d,(70,366,620,438),fill='#223a3c')
            d.text((95,384),'Offline · installed files required',font=font(23,True),fill=theme)
    elif kind=='versions':
        d.text((36,88),'Versions',font=font(31,True),fill=WHITE)
        d.text((36,134),'Manage your installed games',font=font(20),fill=MUTED)
        for i,title in enumerate(('Installed versions', 'Install new version', 'Version settings')):
            y=185+i*95
            panel(d,(32,y,960,y+78))
            d.rounded_rectangle((52,y+19,92,y+59),radius=8,fill=theme)
            d.text((115,y+24),title,font=font(24,True),fill=WHITE)
            d.text((904,y+20),'›',font=font(29),fill=theme)
    elif kind=='mods':
        d.text((35,91),'Download / Mods',font=font(29,True),fill=WHITE)
        panel(d,(35,146,960,213))
        d.text((59,165),'Search mods...',font=font(23),fill=MUTED)
        for i,label in enumerate(('Modrinth','CurseForge')):
            x=35+i*475
            panel(d,(x,239,x+448,439))
            d.text((x+22,266),label,font=font(30,True),fill=theme)
            wrapped(d,'Search projects\nProvider access + permissions apply',x+23,322,404,font(20))
    elif kind in ('fps','measure'):
        d.text((35,90),'Settings / Other / FPS',font=font(28,True),fill=WHITE)
        panel(d,(34,146,963,445))
        d.text((60,169),'Apply FPS limit',font=font(25,True),fill=WHITE)
        d.rounded_rectangle((845,166,926,202),radius=18,fill=theme)
        d.ellipse((890,170,920,200),fill='#112926')
        # Only an explicitly labelled configured target is animated. Not measured FPS.
        value = 60 if kind=='measure' else (30 if local_time<1.5 else 60 if local_time<3.4 else 120)
        d.text((60,234),f'Target: {value} FPS',font=font(29,True),fill=theme)
        d.line((66,301,918,301),fill='#4a6460',width=9)
        x=int(80+(value/150)*800)
        d.line((66,301,x,301),fill=theme,width=9)
        d.ellipse((x-15,286,x+15,316),fill=WHITE)
        d.text((60,351),'Measured overlay: FPS: —',font=font(28,True),fill=WHITE)
        d.text((60,400),'Unknown data. No benchmark is being shown.',font=font(20),fill=MUTED)
    elif kind=='protection':
        d.text((35,90),'Settings / Other / Protection',font=font(28,True),fill=WHITE)
        for i,(label,value) in enumerate([('Phone protection','Advisory'),('Storage reserve','Configurable'),('Battery / thermal status','Read from Android')]):
            y=153+i*93
            panel(d,(34,y,963,y+76))
            d.text((57,y+25),label,font=font(23,True),fill=WHITE)
            d.text((625,y+25),value,font=font(21),fill=theme)
        d.text((42,455),'No temperature or battery readings are fabricated.',font=font(19),fill=MUTED)
    elif kind=='themes':
        d.text((35,90),'Settings / Other / Appearance',font=font(28,True),fill=WHITE)
        panel(d,(34,150,963,442))
        d.text((60,177),'Wallpaper + colours',font=font(28,True),fill=theme)
        for i,color in enumerate(('#b6de89','#dbb6e4','#9ecfef','#f3c08c')):
            x=84+i*145
            d.ellipse((x,250,x+78,328),fill=color,outline=WHITE if color==theme else color,width=4)
        d.text((60,374),'Personalize your setup',font=font(27,True),fill=WHITE)
    elif kind=='backup':
        d.text((35,88),'Settings / Other',font=font(29,True),fill=WHITE)
        panel(d,(34,145,963,237))
        d.text((58,169),'Made by Arif the gamer and other developer',font=font(24,True),fill='#ff8282')
        panel(d,(34,254,963,360),outline=theme)
        d.text((58,280),'Backup',font=font(31,True),fill=WHITE)
        d.text((615,292),'Encrypted ZIP  ›',font=font(22,True),fill=theme)
        d.text((54,393),'Keep the password + an independent copy.',font=font(23),fill=MUTED)
        d.text((54,440),'Illustration: no real restore/export is performed.',font=font(18),fill=MUTED)
    # A gentle tap ring indicates the explained route, not a real interaction.
    if 1.1 < local_time % 3.2 < 1.8:
        radius=int(10+((local_time%3.2)-1.1)*55)
        tx,ty=(840,405) if kind in ('home','offline') else (877,188)
        d.ellipse((tx-radius,ty-radius,tx+radius,ty+radius),outline=theme,width=3)
    return image


def phone_frame(time, scene_time, kind):
    canvas=Image.new('RGBA',(690,420),(0,0,0,0))
    d=ImageDraw.Draw(canvas)
    d.rounded_rectangle((16,25,672,389),radius=48,fill='#080d11',outline='#76918b',width=3)
    d.rounded_rectangle((21,29,667,384),radius=45,outline='#263d3b',width=3)
    d.rounded_rectangle((198,17,298,24),radius=3,fill='#526e67')
    d.rounded_rectangle((361,17,417,24),radius=3,fill='#526e67')
    d.rounded_rectangle((675,118,681,183),radius=3,fill='#526e67')
    screen=screen_ui(kind,scene_time).resize((608,310),Image.Resampling.LANCZOS)
    mask=Image.new('L',screen.size,0)
    ImageDraw.Draw(mask).rounded_rectangle((0,0,607,309),radius=24,fill=255)
    canvas.paste(screen,(40,52),mask)
    d=ImageDraw.Draw(canvas)
    d.ellipse((51,190,65,204),fill='#050a0d',outline='#526e67')
    d.rounded_rectangle((277,366,410,370),radius=2,fill='#627d76')
    # Glossy edge highlight and a drifting reflection; screen remains readable.
    d.line((78,30,265,30),fill='#bdd0c6',width=2)
    angle=1.7*math.sin(time*.75)
    scale=.90+.025*math.sin(time*.8)
    if time<2:
        # Portrait power-on, then a smooth rotation into the app's real landscape orientation.
        angle += 90*(1-ease(time/2))
        scale *= .78+.22*ease(time/2)
    canvas=canvas.resize((int(690*scale),int(420*scale)),Image.Resampling.LANCZOS)
    return canvas.rotate(angle,resample=Image.Resampling.BICUBIC,expand=True)


def render_frame(time, qr):
    index=next(i for i,s in enumerate(SCENES) if s[0]<=time<s[1])
    start,end,label,headline,detail,narration,kind=SCENES[index]
    local=time-start
    enter=ease(local/.55)
    image=Image.new('RGB',(W,H),BG)
    d=ImageDraw.Draw(image)
    # Traveling particles + orbit arcs + scrolling perspective grid: no flashing cuts.
    for i in range(40):
        x=int((i*103+time*(13+i%5))%W)
        y=int(110+(i*71)%445)
        d.line((x,y,x+5+i%9,y),fill='#36544a',width=1)
    for x in range(-80,W+100,60):
        shift=int(time*7)%60
        d.line((x+shift,0,x+shift,H),fill='#132622')
    for y in range(30,H,60):d.line((0,y,W,y),fill='#132622')
    for r in (210,240,276):
        d.arc((950-r,330-r,950+r,330+r),int(time*12)%360,int(time*12)%360+120,fill='#294c3e',width=2)
    # Lit-screen halo and subtle shadow establish the model as a physical object.
    if kind!='qr':
        glow=Image.new('RGBA',(W,H),(0,0,0,0))
        gd=ImageDraw.Draw(glow)
        gd.ellipse((730,154,1200,550),fill=(137,216,155,35+int(9*math.sin(time))))
        glow=glow.filter(ImageFilter.GaussianBlur(52))
        image=Image.alpha_composite(image.convert('RGBA'),glow).convert('RGB')
    d=ImageDraw.Draw(image)
    d.text((50,38),'B / BLAUNCHER',font=font(19,True),fill=WHITE)
    d.text((890,43),'SILENT / FAST VOICE-READY CUT',font=font(11,mono=True),fill=MUTED)
    d.line((50,83,W-50,83),fill='#355547')
    dx=int(-36*(1-enter))
    d.text((52+dx,131),label,font=font(12,mono=True),fill=LIME)
    max_title_width=585 if kind!='qr' else 795
    size=48
    while any(d.textlength(line,font=font(size,True))>max_title_width for line in headline):size-=1
    for j,line in enumerate(headline):
        d.text((49+dx,184+j*(size+10)+int(12*(1-enter))),line,font=font(size,True),fill=WHITE if j==0 else LIME)
    wrapped(d,detail,52+dx,355,545 if kind!='qr' else 750,font(21),leading=1.55)
    if kind=='qr':
        image.paste(qr.resize((300,300),Image.Resampling.NEAREST),(894,182))
        d=ImageDraw.Draw(image)
        d.text((915,500),'SCAN TO EXPLORE',font=font(15,True),fill=LIME)
        d.text((52,510),'blauncher-beta-download.vercel.app',font=font(22,True),fill=WHITE)
    else:
        p=phone_frame(time,local,kind)
        cx,cy=948+int(8*math.sin(time*.4)),344+int(8*math.sin(time*.9))
        # Incoming phone position settles independently of the headline animation.
        cx+=int(65*(1-enter))
        image.paste(p,(cx-p.width//2,cy-p.height//2),p)
        d=ImageDraw.Draw(image)
        d.text((698,557),'ILLUSTRATED UI · NOT A DEVICE RECORDING',font=font(11,mono=True),fill=MUTED)
        # Animated segmented stage indicator, not a performance graph.
        for k in range(12):
            x=700+k*40
            d.rounded_rectangle((x,534,x+29,537),radius=1,fill=LIME if k==index else '#345448')
    d.line((50,595,W-50,595),fill='#355547')
    x=52
    for text,color in [('Made by ',WHITE),('Arif the gamer','#ff8282'),(' and other developer',WHITE)]:
        d.text((x,613),text,font=font(15,True),fill=color)
        x+=d.textlength(text,font=font(15,True))
    d.text((52,647),'Unofficial Modified Version · GPL-3.0 · Not affiliated with Mojang or Microsoft',font=font(11),fill=MUTED)
    d.text((1115,615),f'{index+1:02d}/12',font=font(13,mono=True),fill=LIME)
    d.rectangle((52,683,W-52,686),fill='#274639')
    d.rectangle((52,683,52+int((W-104)*time/DURATION),686),fill=LIME)
    # Short soft dip at chapter boundaries instead of strobing or a hard white flash.
    if local<.16 and index>0:
        image=Image.blend(Image.new('RGB',(W,H),BG),image,.75+.25*(local/.16))
    return image


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--assets-only',action='store_true')
    args=parser.parse_args()
    qr=generate_qr_and_text()
    if args.assets_only:return
    output=MEDIA/OUTPUT_NAME
    command=[imageio_ffmpeg.get_ffmpeg_exe(),'-y','-f','rawvideo','-vcodec','rawvideo',
             '-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-',
             '-an','-c:v','libx264','-preset','veryfast','-crf','22','-pix_fmt','yuv420p',
             '-movflags','+faststart','-metadata','title=BLauncher — Animated phone walkthrough',
             '-metadata','comment=Illustrated landscape UI; silent creator-voice-ready cut. No gameplay or benchmarks.',str(output)]
    log=MEDIA/'trailer-encode.log'
    with log.open('wb') as logs,subprocess.Popen(command,stdin=subprocess.PIPE,stderr=logs) as process:
        for frame in range(DURATION*FPS):
            image=render_frame(frame/FPS,qr)
            if frame in (0,FPS,4*FPS,8*FPS,26*FPS,33*FPS,57*FPS,69*FPS):image.save(MEDIA/f'animated-frame-{frame//FPS:02d}.png')
            process.stdin.write(image.tobytes())
        process.stdin.close()
        if process.wait()!=0:raise RuntimeError('FFmpeg trailer encoding failed; see trailer-encode.log')
    checked=subprocess.check_output([imageio_ffmpeg.get_ffmpeg_exe(),'-v','error','-ss','69',
        '-i',str(output),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
    compressed=Image.frombytes('RGB',(W,H),checked)
    decoded=zxingcpp.read_barcode(compressed)
    assert decoded and decoded.text==SITE,'Encoded movie QR must decode'
    # Silent export is intentional: inspect the encoder output as an extra guard.
    assert 'Audio:' not in log.read_text(errors='replace')
    assert len(SCENES)==12 and SCENES[0][0]==0 and SCENES[-1][1]==75
    assert all(a[1]==b[0] for a,b in zip(SCENES,SCENES[1:]))
    words=sum(len(s[-2].split()) for s in SCENES)
    report={'revision':2,'file':OUTPUT_NAME,'durationSeconds':DURATION,'frames':DURATION*FPS,'fps':FPS,
            'width':W,'height':H,'chapters':len(SCENES),'narrationWords':words,
            'audio':'intentionally absent; creator adds their own voice later','site':SITE,
            'qrDecodedFromEncodedVideo':True,'phoneOrientation':'animated portrait-to-landscape; app is sensorLandscape',
            'screenRepresentation':'source-informed illustration + verified packaged BLauncher artwork, not app capture',
            'size':output.stat().st_size,'sha256':hashlib.sha256(output.read_bytes()).hexdigest(),
            'animations':['screen power-on','BLauncher art reveal','portrait-to-landscape turn','floating glossy phone',
                          'theme colour cycling','illustrative target slider','touch ripples','title easing','particles','orbit arcs','chapter indicator'],
            'limitations':['no Android/emulator execution','no gameplay footage','no invented benchmark values','silent until creator adds voice']}
    (MEDIA/'trailer-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2))


if __name__=='__main__':main()
