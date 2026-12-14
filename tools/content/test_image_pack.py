import io
import json
import tempfile
import unittest
import zipfile
from pathlib import Path

import image_pack

try:
    from PIL import Image
except ImportError:  # CI installs Pillow; skip locally if missing
    Image = None


@unittest.skipIf(Image is None, "Pillow not installed")
class ImagePack(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.src = self.tmp / "src"
        self.src.mkdir()

    def pic(self, name, size=(2000, 1500)):
        Image.new("RGB", size, (200, 120, 40)).save(self.src / name)

    def test_builds_deterministic_resized_webp_zip(self):
        self.pic("dal.png")
        self.pic("aloo.jpg", (300, 200))
        a, errs = image_pack.build_zip(self.src, {"dal", "aloo", "rice"})
        b, _ = image_pack.build_zip(self.src, {"dal", "aloo", "rice"})
        self.assertEqual(errs, [])
        self.assertEqual(a, b)
        z = zipfile.ZipFile(io.BytesIO(a))
        self.assertEqual(z.namelist(), ["images/aloo.webp", "images/dal.webp"])
        with Image.open(io.BytesIO(z.read("images/dal.webp"))) as im:
            self.assertEqual((im.format, max(im.size)), ("WEBP", image_pack.MAX_SIDE))

    def test_rejects_unknown_ids_and_non_images(self):
        self.pic("dal.png")
        self.pic("dal.jpg")
        self.pic("nope.png")
        (self.src / "notes.txt").write_text("x")
        _, errs = image_pack.build_zip(self.src, {"dal"})
        self.assertEqual(len(errs), 3, errs)

    def test_publish_writes_manifest_and_refuses_same_version(self):
        packs = self.tmp / "packs"
        image_pack.publish("images-1", 1, b"zip", "t", "", 1, packs)
        m = json.loads((packs / "manifest.json").read_text())
        self.assertEqual(m["packs"][0]["kind"], "images")
        self.assertEqual(m["packs"][0]["size"], 3)
        with self.assertRaises(SystemExit):
            image_pack.publish("images-1", 1, b"zip", "t", "", 1, packs)


class Prompts(unittest.TestCase):
    def test_one_prompt_per_recipe(self):
        out = Path(tempfile.mkdtemp()) / "p.jsonl"
        n = image_pack.write_prompts(out=out)
        lines = out.read_text().splitlines()
        self.assertEqual(n, len(lines))
        self.assertGreater(n, 1000)
        self.assertIn("no text", json.loads(lines[0])["prompt"])


if __name__ == "__main__":
    unittest.main()
