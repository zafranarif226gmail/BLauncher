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
        self.assertEqual(len(film.CHAPTERS[0][3]),4)
        self.assertTrue(all(len(chapter[3])==5 for chapter in film.CHAPTERS[1:]))

    def test_loading_is_not_a_step(self):
        for chapter in range(8):
            state=film.visual_state(chapter*60+2)
            self.assertTrue(state[1])
            self.assertIsNone(state[2])
            content=film.visual_state(chapter*60+6)
            self.assertFalse(content[1])
            self.assertEqual(content[2],0)
        self.assertEqual(film.CHAPTERS[0][3][0][0],'SCREEN ON')
        self.assertEqual(film.CHAPTERS[0][3][1][0],'YOUR LAUNCHPAD')
        self.assertEqual(film.CHAPTERS[0][3][2][0],'KNOW WHAT YOU SEE')
        self.assertEqual(film.CHAPTERS[0][3][3][0],'READY TO EXPLORE')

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
