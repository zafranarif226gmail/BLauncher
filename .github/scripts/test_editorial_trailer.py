"""Structural, render and QR regression checks for the editorial redesign."""
import sys
from pathlib import Path
import unittest
import numpy as np

sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import redesign_extended_trailer as film


class EditorialTests(unittest.TestCase):
    def test_loading_is_full_frame_and_not_numbered(self):
        for chapter in range(8):
            state=film.base.visual_state(chapter*60+2)
            self.assertTrue(state[1]);self.assertIsNone(state[2])
            self.assertEqual(film.loading(chapter*60+2,[],chapter).size,(1280,720))
            self.assertEqual(film.base.visual_state(chapter*60+6.1)[2],0)

    def test_every_shot_renders(self):
        signatures=set()
        for chapter,c in enumerate(film.base.CHAPTERS):
            intro=6 if chapter<8 else 0
            for beat in range(len(c[3])):
                t=chapter*60+intro+(60-intro)/len(c[3])*(beat+.5)
                image=film.render_frame(t,[])
                self.assertEqual(image.size,(1280,720))
                signatures.add(image.tobytes())
        self.assertEqual(len(signatures),44)

    def test_light_scene_body_text_has_ink_contrast(self):
        image=np.asarray(film.render_frame(78,[]))
        body=image[411:500,56:1136]
        ink=np.all(body<80,axis=2)
        self.assertGreater(int(ink.sum()),1500)

    def test_final_qr(self):
        for t in (485,510,537):
            code=film.base.zxingcpp.read_barcode(film.render_frame(t,[]))
            self.assertIsNotNone(code);self.assertEqual(code.text,film.base.SITE)

    def test_header_corner_has_no_message(self):
        for t in (8,245,510):
            pixels=np.asarray(film.render_frame(t,[]))[25:65,815:1240]
            self.assertEqual(int(pixels.max(axis=(0,1)).sum()-pixels.min(axis=(0,1)).sum()),0)


if __name__=='__main__':unittest.main()
