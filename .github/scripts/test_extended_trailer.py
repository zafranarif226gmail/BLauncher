"""Offline checks for extended-film structure and representative rendered artwork."""
import sys
from pathlib import Path
import unittest
import zxingcpp

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'scripts'))
import make_extended_trailer as film


class ExtendedTrailerTest(unittest.TestCase):
    def test_exact_nine_minutes(self):
        self.assertEqual(film.SECONDS,540)
        self.assertEqual(film.FPS*film.SECONDS,12960)
        self.assertEqual(len(film.CHAPTERS),9)
        self.assertTrue(all(len(chapter[3])==5 for chapter in film.CHAPTERS))

    def test_nine_narration_inputs_and_words(self):
        self.assertEqual(len(film.TEXTS),9)
        for i,text in enumerate(film.TEXTS,1):
            self.assertGreater(len(text.split()),80)
            self.assertTrue((ROOT/f'trailer-assets/extended-narration/chapter-{i:02d}.mp3').is_file())

    def test_final_qr_exact_website(self):
        for at in (485,510,537):
            frame=film.render_frame(at,[])
            result=zxingcpp.read_barcode(frame)
            self.assertIsNotNone(result)
            self.assertEqual(result.text,'https://blauncher-beta-download.vercel.app/')

    def test_custom_loading_has_real_motion(self):
        self.assertNotEqual(film.render_frame(1,[]).tobytes(),film.render_frame(2,[]).tobytes())
        self.assertEqual(film.render_frame(1,[]).size,(1280,720))

    def test_captions_fit(self):
        for text in film.TEXTS:
            import re
            for sentence in re.split(r'(?<=[.!?])\s+',text):
                words=sentence.split()
                for start in range(0,len(words),11):
                    tile=film.caption_tile(' '.join(words[start:start+11]))
                    self.assertEqual(tile.size,(1280,720))


if __name__=='__main__':unittest.main()
