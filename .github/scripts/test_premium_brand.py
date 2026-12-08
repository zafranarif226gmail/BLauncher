"""Canonical branding, adaptive masking, density and packaged-APK checks."""
import io
from pathlib import Path
import sys
import unittest
import zipfile
from PIL import Image
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'scripts'))
import export_premium_brand as brand
ROOT=brand.ROOT


def verify_apk(path):
    with zipfile.ZipFile(path) as z:
        assert z.testzip() is None
        for name in ('ic_launcher_foreground.png','ic_launcher_foreground_png.png'):
            matches=[p for p in z.namelist() if p.startswith('res/') and p.endswith('/'+name)]
            assert matches,name
            expected=Image.open(ROOT/'ZalithLauncher/src/main/res/drawable'/name).convert('RGBA')
            actual=Image.open(io.BytesIO(z.read(matches[0]))).convert('RGBA')
            assert actual.size==expected.size and actual.tobytes()==expected.tobytes(),name
    print('PASS: APK CRC and both packaged foreground images match selected brand pixels.')


class BrandTests(unittest.TestCase):
    def test_one_canonical_svg(self):
        self.assertEqual((ROOT/'brand/blauncher-logo.svg').read_text(),brand.svg())
        self.assertEqual((ROOT/'download-site/assets/logo.svg').read_text(),brand.svg())

    def test_adaptive_foreground_safe_circle(self):
        im=Image.open(ROOT/'brand/blauncher-foreground.png').convert('RGBA')
        points=im.getchannel('A').load()
        # Android adaptive icon's guaranteed visible circle: diameter 66/108 of layer.
        r=im.width*33/108
        for y in range(im.height):
            for x in range(im.width):
                if points[x,y]>128:self.assertLessEqual((x-512)**2+(y-512)**2,r*r)

    def test_legacy_icon_sizes(self):
        res=ROOT/'ZalithLauncher/src/main/res'
        for density,size in (('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
            for suffix in ('','_round'):
                with Image.open(res/f'mipmap-{density}/ic_launcher{suffix}.webp') as im:
                    self.assertEqual(im.size,(size,size))
        self.assertIn(brand.GREEN,(res/'values/ic_launcher_background.xml').read_text())

    def test_foregrounds_and_version(self):
        for name in ('ic_launcher_foreground.png','ic_launcher_foreground_png.png'):
            p=ROOT/'ZalithLauncher/src/main/res/drawable'/name
            self.assertEqual(p.read_bytes(),(ROOT/'brand/blauncher-foreground.png').read_bytes())
        self.assertIn('launcher_version_code=200078',(ROOT/'ZalithLauncher/gradle.properties').read_text())


if __name__=='__main__':
    if len(sys.argv)==3 and sys.argv[1]=='--apk':verify_apk(sys.argv[2])
    else:unittest.main()
