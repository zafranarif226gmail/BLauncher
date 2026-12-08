"""Structure and zoom-continuity checks for the added eight-second editor intro."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
import numpy as np
from PIL import Image
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import add_editor_intro as film


class EditorIntroTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.opening=Image.open(film.ROOT/'trailer-assets/premium/sunrise-valley.jpg').convert('RGB').resize((1280,720))

    def test_total_duration_preserves_original_film(self):
        self.assertEqual(film.INTRO,8)
        self.assertEqual(film.SECONDS,540+film.INTRO)
        self.assertEqual(film.INTRO*film.FPS,192)

    def test_preview_contains_actual_provided_frame(self):
        image=film.editor_frame(4.9,self.opening)
        expected=self.opening.resize((640,360),Image.Resampling.LANCZOS)
        self.assertEqual(image.crop(film.PREVIEW).tobytes(),expected.tobytes())

    def test_zoom_lands_on_original_frame(self):
        frame=film.render_intro((film.INTRO*film.FPS-1)/film.FPS,self.opening)
        self.assertEqual(frame.tobytes(),self.opening.tobytes())

    def test_editing_and_camera_have_motion(self):
        for a,b in ((.8,1.4),(2.3,3.4),(5.1,6.5)):
            x=np.asarray(film.render_intro(a,self.opening)).astype(float)
            y=np.asarray(film.render_intro(b,self.opening)).astype(float)
            self.assertGreater(float(np.mean(np.abs(x-y))),.1)

    def test_subtitles_shift_together_by_eight_seconds(self):
        previous=film.OUT
        try:
            with tempfile.TemporaryDirectory() as tmp:
                film.OUT=Path(tmp);shifted=film.captions()
                original=json.loads((film.ROOT/'trailer-assets/extended-narration/alignment.json').read_text())['cues']
                self.assertEqual(len(shifted),len(original))
                for (a,b,text),(x,y,oldtext) in zip(shifted,original):
                    self.assertAlmostEqual(a-x,8);self.assertAlmostEqual(b-y,8);self.assertEqual(text,oldtext)
                self.assertTrue((film.OUT/'BLauncher-premium-editor-intro-English.srt').is_file())
        finally:film.OUT=previous


if __name__=='__main__':unittest.main()
