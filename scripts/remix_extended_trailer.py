#!/usr/bin/env python3
"""Replace score, raise music beneath voice, and remove the top-corner message.
Keeps the 540-second synchronized-caption video timeline and original speech clips.
No synthetic-origin claim is replaced with a false human-recording claim.
Dependencies: numpy 2.3.3, Pillow 11.3.0, imageio-ffmpeg 0.6.0, zxing-cpp 2.3.0.
"""
from pathlib import Path
import hashlib
import json
import math
import struct
import subprocess
import wave
import numpy as np
from PIL import Image
import imageio_ffmpeg
import zxingcpp

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'promotional-media/extended'
FF=imageio_ffmpeg.get_ffmpeg_exe()
RATE,SECONDS=32000,540
NAME='BLauncher-extended-trailer-9min-new-music.mp4'
SITE='https://blauncher-beta-download.vercel.app/'


def score(seconds=SECONDS):
    """New original D-minor / B-flat / F / C arrangement at 114 BPM."""
    music=np.zeros((int(RATE*seconds),2),dtype=np.float32)
    rng=np.random.default_rng(81207)
    beat=60/114
    chords=[(50,57,62,65),(46,53,58,62),(53,60,65,69),(48,55,60,64)]
    motif=[0,2,1,3,2,1,0,2]
    def add(start,duration,key,amp,pan=0,kind='bell'):
        a=int(start*RATE);n=min(int(duration*RATE),len(music)-a)
        if n<=0:return
        t=np.arange(n,dtype=np.float32)/RATE
        if kind=='kick':
            y=np.sin(2*np.pi*(45*t+6*(1-np.exp(-t*25))))*np.exp(-t*12)
        elif kind=='hat':
            noise=rng.normal(0,1,n).astype(np.float32)
            y=(noise-np.roll(noise,1))*.2*np.exp(-t*65)
        else:
            freq=440*2**((key-69)/12)
            y=np.sin(2*np.pi*freq*t)+.18*np.sin(2*np.pi*freq*2.003*t)
            if kind=='pad':y*=np.minimum(t/.6,1)*np.minimum((duration-t)/.7,1)*.6
            elif kind=='bass':y*=np.minimum(t/.025,1)*np.exp(-t*2)*.7
            else:y*=np.minimum(t/.015,1)*np.exp(-t*5)*.7
        y*=amp
        music[a:a+n,0]+=y*math.sqrt((1-pan)/2)
        music[a:a+n,1]+=y*math.sqrt((1+pan)/2)
    for bar in range(math.ceil(seconds/(beat*4))):
        start=bar*beat*4;chapter=min(8,int(start//60));chord=chords[(bar//2+chapter)%4]
        for key in chord:add(start,beat*4+.3,key,.045,kind='pad')
        # New melody, alternated chapter instrumentation, and a stereo echo response.
        for step in range(8):
            key=chord[motif[(step+chapter)%8]]+12
            pan=.45 if step%2 else -.45
            add(start+step*beat/2,.7,key,.048,pan)
            if chapter%3==2:add(start+step*beat/2+beat*.75,.5,key,.012,-pan)
        add(start,beat*1.8,chord[0]-12,.09,kind='bass')
        add(start+beat*2,beat*1.8,chord[0]-12,.07,kind='bass')
        if chapter not in (0,7):
            for step in (0,2):add(start+step*beat,.4,0,.09,kind='kick')
            for step in (1,3):add(start+step*beat,.1,0,.025,pan=.15,kind='hat')
    rms=float(np.sqrt(np.mean(music.astype(np.float64)**2)))
    if rms:music*=.065/rms
    peak=float(np.max(np.abs(music)))
    if peak>.23:music*=.23/peak
    indices=np.arange(len(music),dtype=np.float32)/RATE
    music*=np.minimum(indices/3,1)[:,None]*np.minimum((seconds-indices)/5,1)[:,None]
    return music


def rms(samples):
    return float(np.sqrt(np.mean(samples.astype(np.float64)**2)))


def remix_audio():
    music=score();voice=np.zeros(len(music),dtype=np.float32);reports=[]
    for index in range(9):
        clip=ROOT/f'trailer-assets/extended-narration/chapter-{index+1:02d}.mp3'
        raw=subprocess.check_output([FF,'-v','error','-i',str(clip),'-f','f32le','-ac','1','-ar',str(RATE),'-'])
        duration=len(raw)/4/RATE;tempo=max(1.,duration/53.5)
        raw=subprocess.check_output([FF,'-v','error','-i',str(clip),'-af',f'atempo={tempo:.7f},highpass=f=80',
            '-f','f32le','-ac','1','-ar',str(RATE),'-'])
        samples=np.frombuffer(raw,dtype='<f4').copy();peak=float(np.max(np.abs(samples)))
        if peak:samples*=.63/peak
        a=int((index*60+4)*RATE);b=a+len(samples);voice[a:b]=samples
        # Music is higher than the old mix, but voice has >=14dB RMS headroom in
        # every narration window, with smooth 220ms attack and 450ms release.
        vr=rms(samples);mr=rms(music[a:b])
        gain=min(.60,vr/(10**(14/20)*max(mr,1e-8)))
        lo=max(0,a-int(.22*RATE));hi=min(len(music),b+int(.45*RATE))
        music[lo:a]*=np.linspace(1,gain,a-lo,dtype=np.float32)[:,None]
        music[a:b]*=gain
        music[b:hi]*=np.linspace(gain,1,hi-b,dtype=np.float32)[:,None]
        music_rms=rms(music[a:b]);ratio=20*math.log10(vr/max(music_rms,1e-8))
        assert ratio>=13.99
        reports.append({'chapter':index+1,'voiceStart':index*60+4,'tempo':tempo,'voiceRms':vr,
                        'musicRmsUnderVoice':music_rms,'voiceOverMusicDb':ratio,'duckGain':gain})
    mixed=music+voice[:,None];peak=float(np.max(np.abs(mixed)));assert peak<.95
    wav=OUT/'new-music-mix.wav'
    with wave.open(str(wav),'wb') as stream:
        stream.setnchannels(2);stream.setsampwidth(2);stream.setframerate(RATE)
        stream.writeframes((mixed*32767).astype('<i2').tobytes())
    return {'score':'New original 114-BPM D-minor / B-flat / F / C electronic arrangement; synthesized, no borrowed samples',
            'speechUnchanged':True,'speechTimeline':'original nine source clips, original gain/filters and chapter starts',
            'musicDuckedUnderSpeech':True,'voiceWindows':reports,'mixPeakBeforeEncoding':peak}


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    source=OUT/'BLauncher-extended-trailer-9min-synced.mp4';assert source.is_file()
    evidence=remix_audio();output=OUT/NAME
    # Erase only the former top-right message. Never cover actual captions/credits.
    vf='drawbox=x=815:y=26:w=425:h=35:color=0x090d1d:t=fill'
    subprocess.run([FF,'-v','error','-y','-i',str(source),'-i',str(OUT/'new-music-mix.wav'),
        '-map','0:v:0','-map','1:a:0','-vf',vf,'-c:v','libx264','-threads','2','-preset','veryfast',
        '-crf','20','-pix_fmt','yuv420p','-c:a','aac','-b:a','192k','-t','540','-movflags','+faststart',
        '-metadata','title=BLauncher — Extended tour with new soundtrack',
        '-metadata','comment=AI-generated voice with new original score. Illustrated UI, not device capture.',str(output)],check=True)
    subprocess.run([FF,'-v','error','-i',str(output),'-f','null','-'],check=True)
    data=output.read_bytes();pos=data.index(b'mvhd');version=data[pos+4];offset=pos+(24 if version==1 else 16)
    scale=struct.unpack_from('>I',data,offset)[0];ticks=struct.unpack_from('>Q' if version==1 else '>I',data,offset+4)[0]
    assert abs(ticks/scale-540)<.05
    for second in (8,245,510):
        raw=subprocess.check_output([FF,'-v','error','-ss',str(second),'-i',str(output),'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
        frame=Image.frombytes('RGB',(1280,720),raw)
        # Flat top-corner patch must remain free of the removed letters.
        crop=np.asarray(frame)[30:57,820:1235].astype(float)
        assert np.max(np.std(crop,axis=(0,1)))<4,'Top-corner message was not erased'
        frame.save(OUT/f'new-music-preview-{second}.png')
        if second==510:
            decoded=zxingcpp.read_barcode(frame);assert decoded and decoded.text==SITE
    # Decode delivered AAC too: encoding must not introduce clipped samples.
    raw=subprocess.check_output([FF,'-v','error','-i',str(output),'-map','0:a:0','-f','f32le','-ac','2','-'])
    audio_peak=float(np.max(np.abs(np.frombuffer(raw,dtype='<f4'))));assert audio_peak<.99
    evidence.update({'file':NAME,'seconds':540,'size':len(data),'sha256':hashlib.sha256(data).hexdigest(),
                     'decodedAudioPeak':audio_peak,'topCornerMessageRemoved':True,
                     'captionsAndVisualTiming':'unchanged from synchronized source; no retiming or new narration',
                     'qrDecodedFromCompressedFrame':SITE,'websiteOrApkChanged':False})
    (OUT/'BLauncher-9min-new-music-verification.json').write_text(json.dumps(evidence,indent=2)+'\n')
    print(json.dumps(evidence,indent=2),flush=True)


if __name__=='__main__':main()
