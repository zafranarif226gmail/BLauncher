#!/usr/bin/env python3
"""Burn readable English narration captions; preserve original voiced movie audio.
Phrase timing is estimated within the six known voice windows, not ASR word alignment.
Dependencies: Pillow 11.3.0, imageio-ffmpeg 0.6.0. No external caption service.
"""
from pathlib import Path
import hashlib
import json
import re
import subprocess
from PIL import Image, ImageDraw, ImageFont
import imageio_ffmpeg

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'promotional-media'
FF=imageio_ffmpeg.get_ffmpeg_exe()
NAME='BLauncher-trailer-subtitled-75s.mp4'


def cues():
    result=[]
    for row in json.loads((ROOT/'trailer-assets/narration/transcript.json').read_text()):
        sentences=re.split(r'(?<=[.!?])\s+',row['text'])
        parts=[]
        for sentence in sentences:
            # Keep phrases comfortably within two high-contrast lines.
            words=sentence.split()
            while len(words)>17:
                parts.append(' '.join(words[:12]));words=words[12:]
            parts.append(' '.join(words))
        total=sum(len(text.split()) for text in parts)
        at=row['start']+.12
        window=row['end']-.23-at
        for text in parts:
            end=at+window*len(text.split())/total
            result.append((at,end,text));at=end
    return result


def main():
    OUT.mkdir(exist_ok=True)
    source=OUT/'BLauncher-trailer-voice-and-music-75s.mp4'
    assert source.is_file()
    rows=cues()
    assert all(a<b and text for a,b,text in rows)
    assert all(a[1]<=b[0]+.001 for a,b in zip(rows,rows[1:]))
    stamp=lambda t:f'{int(t)//3600:02d}:{int(t)//60%60:02d}:{int(t)%60:02d},{int(round(t*1000))%1000:03d}'
    srt=OUT/'BLauncher-narration-English.srt'
    srt.write_text('\n\n'.join(f'{i}\n{stamp(a)} --> {stamp(b)}\n{text}' for i,(a,b,text) in enumerate(rows,1))+'\n')
    f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',23)
    tiles=[]
    for a,b,text in rows:
        tile=Image.new('RGBA',(1280,720),(0,0,0,0));d=ImageDraw.Draw(tile)
        lines=['']
        for word in text.split():
            trial=(lines[-1]+' '+word).strip()
            if d.textlength(trial,font=f)>1060:lines.append(word)
            else:lines[-1]=trial
        assert len(lines)<=2
        height=16+len(lines)*30
        top=582-height
        # Below the QR bitmap (ends at y=482), above the creator credit at y=613.
        d.rounded_rectangle((70,top,1210,584),radius=10,fill=(0,0,0,235))
        for i,line in enumerate(lines):
            x=(1280-d.textlength(line,font=f))/2
            d.text((x,top+7+i*30),line,font=f,fill='white',stroke_width=1,stroke_fill='black')
        tiles.append(tile)
    output=OUT/NAME
    decoder=subprocess.Popen([FF,'-v','error','-i',str(source),'-f','rawvideo','-pix_fmt','rgb24','-'],stdout=subprocess.PIPE)
    encoder=subprocess.Popen([FF,'-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s','1280x720','-r','24','-i','-',
        '-i',str(source),'-map','0:v:0','-map','1:a:0','-c:v','libx264','-preset','veryfast','-crf','20',
        '-c:a','copy','-t','75','-movflags','+faststart','-metadata','title=BLauncher — English subtitled trailer',str(output)],stdin=subprocess.PIPE)
    frame_bytes=1280*720*3
    cue=0
    try:
        for frame in range(1800):
            buffer=bytearray()
            while len(buffer)<frame_bytes:
                chunk=decoder.stdout.read(frame_bytes-len(buffer))
                if not chunk:raise RuntimeError('Truncated video decode')
                buffer.extend(chunk)
            image=Image.frombytes('RGB',(1280,720),bytes(buffer))
            time=frame/24
            while cue<len(rows)-1 and time>=rows[cue][1]:cue+=1
            if rows[cue][0]<=time<rows[cue][1]:image.paste(tiles[cue],(0,0),tiles[cue])
            if frame in (24*8,24*69):image.save(OUT/f'subtitle-preview-{frame//24}.png')
            encoder.stdin.write(image.tobytes())
        encoder.stdin.close()
        assert encoder.wait()==0
        assert decoder.wait()==0
    finally:
        if encoder.poll() is None:encoder.kill()
        if decoder.poll() is None:decoder.kill()
    subprocess.run([FF,'-v','error','-i',str(output),'-f','null','-'],check=True)
    # Audio is stream-copied; independently compare decoded samples before/after.
    audio=lambda p:hashlib.sha256(subprocess.check_output([FF,'-v','error','-i',str(p),'-map','0:a:0','-f','s16le','-ac','2','-'])).hexdigest()
    assert audio(source)==audio(output),'Audio changed'
    report={'file':NAME,'seconds':75,'language':'English','burnedIn':True,'srt':srt.name,'cues':len(rows),
            'timing':'phrase-length estimates within actual narration clip windows; not word-level forced alignment',
            'originalAudioSamplesUnchanged':True,'size':output.stat().st_size,'sha256':hashlib.sha256(output.read_bytes()).hexdigest()}
    (OUT/'subtitled-trailer-verification.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report,indent=2))


if __name__=='__main__':main()
