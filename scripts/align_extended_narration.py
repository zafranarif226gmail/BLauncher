#!/usr/bin/env python3
"""Acoustically align the known nine-clip transcript against the actual speech.
Offline PocketSphinx 5.1.0 English acoustic model bundled in the PyPI wheel.
No external API, audio upload or recognition-based transcript rewriting.
Timing is measured at 100 frames/sec; forced alignment can still have local error.
"""
from pathlib import Path
import json
import re
import subprocess
from pocketsphinx import Decoder
import imageio_ffmpeg

ROOT=Path(__file__).resolve().parents[1]
FF=imageio_ffmpeg.get_ffmpeg_exe()
PHONES={
 'apk':'EY P IY K EY', "app's":'AE P S', 'arif':'AA R IH F',
 'blauncher':'B L AO N CH ER', 'checksum':'CH EH K S AH M',
 'curseforge':'K ER S F AO R JH', 'customizations':'K AH S T AH M AH Z EY SH AH N Z',
 'fps':'EH F P IY EH S', 'launchpad':'L AO N CH P AE D',
 'modpacks':'M AA D P AE K S','modrinth':'M AA D R IH N TH','mods':'M AA D Z',
 'qr':'K Y UW AA R','renderer':'R EH N D ER ER','runtime':'R AH N T AY M',
 "screen's":'S K R IY N Z','vercel':'V ER S AH L','vsync':'V IY S IH NG K','zalith':'Z AE L IH TH',
}


def words(text):
    return re.findall(r"[a-z]+(?:'[a-z]+)?",text.lower())


def main():
    texts=json.loads((ROOT/'trailer-assets/extended-narration/transcript.json').read_text())
    result=[];cues=[]
    for index,text in enumerate(texts):
        clip=ROOT/f'trailer-assets/extended-narration/chapter-{index+1:02d}.mp3'
        expected=words(text)
        display=text.split()
        assert [w for token in display for w in words(token)]==expected
        assert len(display)==len(expected),'Display token normalization needs explicit handling'
        # Use exactly the same filter chain/tempo policy as the final voice mix.
        raw=subprocess.check_output([FF,'-v','error','-i',str(clip),'-f','f32le','-ac','1','-ar','32000','-'])
        duration=len(raw)/4/32000;speed=max(1.,duration/53.5)
        pcm=subprocess.check_output([FF,'-v','error','-i',str(clip),'-af',f'atempo={speed:.7f},highpass=f=80',
            '-f','s16le','-ac','1','-ar','16000','-'])
        decoder=Decoder(samprate=16000,loglevel='ERROR')
        for word in set(expected):
            if decoder.lookup_word(word) is None:
                assert word in PHONES,f'Missing pronunciation: {word}'
                decoder.add_word(word,PHONES[word],False)
        decoder.set_align_text(' '.join(expected))
        decoder.start_utt();decoder.process_raw(pcm,False,True);decoder.end_utt()
        segments=[s for s in decoder.seg() if not s.word.startswith('<')]
        actual=[re.sub(r'\(\d+\)$','',s.word) for s in segments]
        assert actual==expected,f'Chapter {index+1} alignment omitted or changed words'
        aligned=[];offset=index*60+4
        for token,normalized,segment in zip(display,expected,segments):
            a=offset+segment.start_frame/100;b=offset+(segment.end_frame+1)/100
            assert b>a and b<(index+1)*60
            aligned.append({'text':token,'word':normalized,'start':round(a,3),'end':round(b,3)})
        # Short spoken phrases start at the measured first word; never future prose.
        first=0
        for last,item in enumerate(aligned):
            final=last==len(aligned)-1
            if last-first+1>=6 or re.search(r'[.!?:]$',item['text']) or final:
                end=item['end']+.09
                if not final:end=min(end,aligned[last+1]['start'])
                cues.append([aligned[first]['start'],round(end,3),' '.join(w['text'] for w in aligned[first:last+1])])
                first=last+1
        result.append({'chapter':index+1,'clip':clip.name,'voiceStart':offset,'tempo':speed,'words':aligned})
        print(f'Chapter {index+1}: {len(aligned)} acoustically aligned words',flush=True)
    assert all(a[1]<=b[0] for a,b in zip(cues,cues[1:]))
    payload={'method':'PocketSphinx 5.1.0 acoustic forced alignment against exact filtered voice clips',
             'timeResolutionSeconds':.01,'timingLimit':'Acoustic word estimates; not manually corrected phoneme timestamps',
             'chapters':result,'cues':cues}
    (ROOT/'trailer-assets/extended-narration/alignment.json').write_text(json.dumps(payload,indent=2)+'\n')


if __name__=='__main__':main()
