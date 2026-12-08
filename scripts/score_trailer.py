#!/usr/bin/env python3
"""Mix selected AI narration with an original procedural electronic score.
Requires numpy==2.3.3, imageio-ffmpeg==0.6.0. No borrowed music/samples.
The six committed narrator clips are generated speech, not a human/creator voice.
"""
from pathlib import Path
import hashlib
import json
import math
import subprocess
import wave
import numpy as np
import imageio_ffmpeg

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'promotional-media'
FF = imageio_ffmpeg.get_ffmpeg_exe()
RATE, SECONDS = 44100, 75
BEATS = [(0,11),(11,23),(23,36),(36,48),(48,61),(61,75)]
NAME = 'BLauncher-trailer-voice-and-music-75s.mp4'


def command(args):
    subprocess.run([FF,'-v','error','-y',*map(str,args)],check=True)


def main():
    OUT.mkdir(exist_ok=True)
    score=np.zeros((RATE*SECONDS,2),dtype=np.float32)
    rng=np.random.default_rng(92371)
    beat=60/116
    def add(start,duration,freq,level,pan=0,kind='bell'):
        n=int(duration*RATE); t=np.arange(n,dtype=np.float32)/RATE
        if kind=='kick':
            sound=np.sin(2*np.pi*(46*t+7*(1-np.exp(-t*22))))*np.exp(-t*13)
        elif kind=='hat':
            noise=rng.standard_normal(n).astype(np.float32)
            sound=(noise-np.roll(noise,1))*.3*np.exp(-t*65)
        elif kind=='pad':
            sound=(np.sin(2*np.pi*freq*t)+.25*np.sin(2*np.pi*freq*2.003*t))*.5
            sound*=np.minimum(t/.4,1)*np.minimum((duration-t)/.65,1)
        else:
            sound=(np.sin(2*np.pi*freq*t)+.24*np.sin(2*np.pi*freq*2*t))*.7
            sound*=np.minimum(t/.009,1)*np.exp(-t*5)
        a=int(start*RATE); b=min(len(score),a+n)
        if a>=b:return
        sound=sound[:b-a]*level
        score[a:b,0]+=sound*math.sqrt((1-pan)/2)
        score[a:b,1]+=sound*math.sqrt((1+pan)/2)
    # Original A-minor / F / C / G harmonic progression, no reference melody.
    chords=[(45,52,57,60),(41,48,53,57),(48,55,60,64),(43,50,55,59)]
    hz=lambda midi:440*2**((midi-69)/12)
    for bar in range(math.ceil(SECONDS/(beat*4))):
        start=bar*beat*4; chord=chords[bar%4]
        for note in chord:add(start,beat*4+.25,hz(note+12),.036,kind='pad')
        for step in range(8):
            add(start+step*beat/2,.65,hz(chord[(step*3+bar)%4]+24),.045,pan=(-.4 if step%2 else .4))
        for step in range(4):
            add(start+step*beat,.35,50,.09,kind='kick')
            add(start+step*beat+beat/2,.12,0,.025,pan=.2,kind='hat')
        add(start,beat*3,hz(chord[0]),.045,kind='pad')
    fade=np.minimum(np.arange(len(score))/RATE/2,1)*np.minimum((len(score)-np.arange(len(score)))/RATE/3,1)
    score*=fade[:,None]
    voice=np.zeros(len(score),dtype=np.float32)
    report=[]
    for i,(start,end) in enumerate(BEATS,1):
        clip=ROOT/f'trailer-assets/narration/narration-{i:02d}.mp3'
        raw=subprocess.check_output([FF,'-v','error','-i',str(clip),'-f','f32le','-ac','1','-ar',str(RATE),'-'])
        duration=len(raw)/4/RATE
        window=end-start-.35
        speed=max(1.,duration/window)
        assert speed<1.8,'Narration too long for comfortable pacing'
        # Pitch-preserving tempo adjustment fits each feature pair without overlap.
        raw=subprocess.check_output([FF,'-v','error','-i',str(clip),'-af',f'atempo={speed:.6f},highpass=f=85,alimiter=limit=0.9',
                                     '-f','f32le','-ac','1','-ar',str(RATE),'-'])
        samples=np.frombuffer(raw,dtype='<f4').copy()
        peak=float(np.max(np.abs(samples)))
        if peak:samples*=.65/peak
        a=int((start+.12)*RATE);b=min(a+len(samples),int(end*RATE))
        voice[a:b]=samples[:b-a]
        # Music ducks under all narration, with gentle lead-in/out ramps.
        lo=max(0,a-int(.12*RATE));hi=min(len(score),b+int(.25*RATE))
        score[lo:hi]*=.38
        report.append({'clip':clip.name,'sourceSeconds':round(duration,3),'tempo':round(speed,3),'start':start,'end':end})
    mixed=score+voice[:,None]
    peak=float(np.max(np.abs(mixed)))
    if peak>.94:mixed*=.94/peak
    wav=OUT/'BLauncher-original-score-and-narration.wav'
    with wave.open(str(wav),'wb') as stream:
        stream.setnchannels(2);stream.setsampwidth(2);stream.setframerate(RATE)
        stream.writeframes((np.clip(mixed,-1,1)*32767).astype('<i2').tobytes())
    video=OUT/'BLauncher-trailer-animated-75s.mp4'
    assert video.is_file(),'Download or render the animated source movie first'
    # Replace the old silent-edition header, not the illustrated-UI disclosure.
    from PIL import Image, ImageDraw, ImageFont
    banner=Image.new('RGB',(380,40),'#0b1414')
    draw=ImageDraw.Draw(banner)
    draw.text((12,11),'AI NARRATION / ORIGINAL MUSIC',font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf',12),fill='#b3c7ac')
    banner.save(OUT/'narrated-header.png')
    output=OUT/NAME
    command(['-i',video,'-i',wav,'-loop','1','-i',OUT/'narrated-header.png',
             '-filter_complex','[0:v][2:v]overlay=875:29:shortest=1[v]',
             '-map','[v]','-map','1:a:0','-c:v','libx264','-preset','veryfast','-crf','20',
             '-c:a','aac','-b:a','192k','-t',75,'-movflags','+faststart','-metadata','title=BLauncher — Narrated animated trailer',
             '-metadata','comment=AI-generated narrator; original procedural score. Illustrated UI, not device capture.',output])
    # Verify both streams decode fully and the output has an audio stream.
    command(['-i',output,'-f','null','-'])
    probe=subprocess.run([FF,'-i',str(output)],capture_output=True,text=True).stderr
    assert 'Audio: aac' in probe and 'Video: h264' in probe
    evidence={'file':NAME,'seconds':75,'audio':'selected AI narrator + original procedural electronic instrumental',
              'originalScore':'116 BPM A-minor/F/C/G arrangement; deterministic synthesised notes/percussion, no samples',
              'musicDuckedUnderNarration':True,'voiceWindows':report,'peakBeforeFinalLimiter':peak,
              'size':output.stat().st_size,'sha256':hashlib.sha256(output.read_bytes()).hexdigest(),
              'limits':['illustrated UI, not device recording','no measured gameplay/FPS claim','AI voice, not the creator voice']}
    (OUT/'narrated-trailer-verification.json').write_text(json.dumps(evidence,indent=2)+'\n')
    print(json.dumps(evidence,indent=2))


if __name__=='__main__':main()
