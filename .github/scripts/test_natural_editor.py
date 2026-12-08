import sys
from pathlib import Path
import unittest
import numpy as np
from PIL import Image
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import refine_editor_intro as film


class NaturalEditorTests(unittest.TestCase):
    def test_deliberate_pointer_pauses(self):
        for a,b in ((.05,.30),(.56,.78),(1.82,1.97),(2.47,2.59),(3.18,3.34),(4.10,4.22)):
            self.assertEqual(film.cursor(a),film.cursor(b))

    def test_trim_has_small_correction_and_stays_finished(self):
        self.assertEqual(film.trim(2),0)
        self.assertAlmostEqual(film.trim(2.93),25)
        self.assertEqual(film.trim(3.2),20)
        self.assertEqual(film.trim(4.9),20)

    def test_playhead_does_not_automatically_travel(self):
        for t in (0,.8,1.5,2,3.3,4.4,5):self.assertEqual(film.review_time(t),0)
        self.assertAlmostEqual(film.review_time(4.1),1.4)

    def test_no_tick_or_click_transients(self):
        samples=film.ambient_samples()
        self.assertEqual(samples.shape,(8*32000,2))
        self.assertLess(float(np.max(np.abs(samples))),.021)
        self.assertLess(float(np.max(np.abs(np.diff(samples[:,0])))),.001)
        power=np.abs(np.fft.rfft(samples[:,0]))**2
        hz=np.fft.rfftfreq(len(samples),1/32000)
        self.assertLess(float(power[hz>800].sum()/power.sum()),1e-8)

    def test_zoom_end_and_duration_unchanged(self):
        opening=Image.new('RGB',(1280,720),'#2a705b')
        t=191/24
        self.assertEqual(film.render_intro(t,opening).tobytes(),opening.tobytes())
        self.assertEqual(film.base.SECONDS,548)
        self.assertEqual(film.base.INTRO,8)


if __name__=='__main__':unittest.main()
