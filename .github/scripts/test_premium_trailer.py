import sys
from pathlib import Path
import unittest
import numpy as np
from PIL import Image, ImageDraw
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import make_premium_trailer as film


class PremiumTrailerTests(unittest.TestCase):
    def test_every_content_beat_renders(self):
        for chapter,c in enumerate(film.base.CHAPTERS):
            intro=6 if chapter<8 else 0
            for beat in range(len(c[3])):
                t=chapter*60+intro+(60-intro)/len(c[3])*(beat+.5)
                self.assertEqual(film.render_frame(t,[]).size,(1280,720))

    def test_camera_moves_on_both_landscapes(self):
        for chapter in (0,2):
            a=np.asarray(film.background(chapter*60+10,chapter,0)).astype(float)
            b=np.asarray(film.background(chapter*60+11,chapter,0)).astype(float)
            self.assertGreater(float(np.mean(np.abs(a-b))),.4)

    def test_qr_stays_readable(self):
        patches=[]
        for t in (480,485,510,537,539.9):
            image=film.render_frame(t,[]);code=film.base.zxingcpp.read_barcode(image)
            self.assertIsNotNone(code);self.assertEqual(code.text,film.base.SITE)
            patches.append(image.crop((858,164,1194,500)).tobytes())
        self.assertEqual(len(set(patches)),1)

    def test_loading_uses_selected_logo_and_has_no_step(self):
        logo=film.logo(260)
        for chapter in range(8):
            t=chapter*60+2
            self.assertTrue(film.base.visual_state(t)[1]);self.assertIsNone(film.base.visual_state(t)[2])
            image=film.loading(t,chapter,[])
            self.assertEqual(image.crop((510,133,770,393)).tobytes(),logo.tobytes())
            self.assertEqual(film.base.visual_state(chapter*60+6)[2],0)

    def test_text_fits_above_subtitles(self):
        d=ImageDraw.Draw(Image.new('RGB',(1280,720)))
        for c in film.base.CHAPTERS:
            for label,detail in c[3]:
                self.assertLessEqual(film.paragraph(d,detail,52,435,535,film.font(25),leading=1.3,fill=film.MUTED),580)
                self.assertLessEqual(film.paragraph(d,detail,53,550,1160,film.font(20),leading=1.1,fill=film.WHITE),598)


if __name__=='__main__':unittest.main()
