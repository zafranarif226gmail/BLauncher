"""Regression coverage for the Aurora motion redesign."""
import sys
from pathlib import Path
import unittest
import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import animate_extended_trailer as film


class AnimatedTrailerTests(unittest.TestCase):
    def test_motion_in_all_44_content_beats(self):
        rows=film.motion_check()
        self.assertEqual(len(rows),44)
        self.assertGreater(min(r['changedPixelFractionOverHalfSecond'] for r in rows),.008)

    def test_qr_is_static_and_decodes(self):
        patches=[]
        for t in (480,485,510,537,539.9):
            frame=film.render_frame(t,[])
            code=film.base.zxingcpp.read_barcode(frame)
            self.assertIsNotNone(code);self.assertEqual(code.text,film.base.SITE)
            patches.append(frame.crop((858,162,1194,498)).tobytes())
        self.assertEqual(len(set(patches)),1)

    def test_loading_not_a_numbered_step(self):
        for chapter in range(8):
            _,loading,step,*_=film.base.visual_state(chapter*60+2)
            self.assertTrue(loading);self.assertIsNone(step)
            self.assertEqual(film.render_frame(chapter*60+2,[]).size,(1280,720))
            self.assertEqual(film.base.visual_state(chapter*60+6)[2],0)

    def test_each_chapter_diagram_animates(self):
        for chapter in range(8):
            frames=[]
            for t in (chapter*60+11,chapter*60+11.7):
                im=Image.new('RGB',(1280,720),film.BG)
                film.diagrams(im,t,chapter,0,5)
                frames.append(im.tobytes())
            self.assertNotEqual(*frames)

    def test_detail_panels_fit_and_contrast(self):
        image=Image.new('RGB',(1280,720));d=ImageDraw.Draw(image)
        for c in film.base.CHAPTERS:
            for label,detail in c[3]:
                end=film.paragraph(d,detail,69,414,508,film.font(25),leading=1.25,fill=film.MUTED)
                self.assertLess(end,533)
        def luminance(h):
            channels=[c/255 for c in film.rgb(h)]
            return sum(w*(v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4) for w,v in zip((.2126,.7152,.0722),channels))
        self.assertGreater((luminance(film.MUTED)+.05)/(luminance('#101b30')+.05),7)

    def test_exact_credit_stays_clear_of_captions(self):
        credits=[]
        for t in (2,23,258,498):
            frame=film.render_frame(t,[])
            credits.append(frame.crop((48,677,800,701)).tobytes())
        self.assertEqual(len(set(credits)),1)
        tile=film.base.caption_tile('Caption safety area')
        self.assertIsNone(tile.crop((0,660,1280,720)).getbbox())


if __name__=='__main__':unittest.main()
