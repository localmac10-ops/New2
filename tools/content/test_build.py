"""Unit tests for the content compiler. Run: python3 -m unittest discover -s tools/content -p "test_*.py" """
import gzip
import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build  # noqa: E402


def recipe(**over):
    r = {
        "id": "test-dish", "title": "Test Dish", "country": "IN", "cuisine": "punjabi", "course": "main",
        "description": "A test.", "story": "Made for tests.", "servings": 2, "prepMin": 5, "cookMin": 10,
        "difficulty": 1, "spice": 0, "tags": [], "seasons": ["everyday"],
        "ingredients": [{"id": "salt", "qty": 1, "unit": "to_taste"}],
        "steps": [{"text": "Mix."}, {"text": "Cook."}, {"text": "Rest."}, {"text": "Serve."}],
        "tips": [], "art": {"vessel": "plate", "colors": ["#ffffff", "#000000"]},
    }
    r.update(over)
    return r


class GramsPerUnit(unittest.TestCase):
    def test_mass_units_are_fixed(self):
        self.assertEqual(build.grams_per_unit({}, "g"), 1)
        self.assertEqual(build.grams_per_unit({}, "kg"), 1000)

    def test_volume_uses_density_hints(self):
        self.assertAlmostEqual(build.grams_per_unit({"gramsPer": {"cup": 240}}, "tbsp"), 15.0)
        self.assertAlmostEqual(build.grams_per_unit({"gramsPer": {"ml": 1.03}}, "tsp"), 5.15)

    def test_count_without_hint_is_unknown(self):
        self.assertIsNone(build.grams_per_unit({}, "piece"))


class Validation(unittest.TestCase):
    ings = {"salt": {"id": "salt", "tags": []}}
    cuisines = {"punjabi": {"id": "punjabi", "country": "IN"}}
    countries = {"IN": {"code": "IN"}}

    def errors(self, r):
        errs = build.Errors()
        build.validate_recipe(r, "t", self.ings, self.cuisines, self.countries, errs)
        return errs.items

    def test_unknown_ingredient_is_rejected(self):
        bad = recipe(ingredients=[{"id": "unicorn_dust", "qty": 1, "unit": "g"}])
        self.assertTrue(any("unicorn_dust" in e for e in self.errors(bad)))

    def test_bad_course_and_difficulty(self):
        errs = self.errors(recipe(course="brunch", difficulty=7))
        self.assertTrue(any("course" in e for e in errs))
        self.assertTrue(any("difficulty" in e for e in errs))


class RealContent(unittest.TestCase):
    def test_repository_content_is_valid(self):
        errs = build.Errors()
        data = build.load_all(errs)
        if not errs:
            build.validate(data, errs)
        self.assertEqual(errs.items, [])

    def test_pack_is_deterministic_and_round_trips(self):
        errs = build.Errors()
        data = build.load_all(errs)
        pack = build.compile_pack(data)
        a, b = build.pack_bytes(pack), build.pack_bytes(pack)
        self.assertEqual(a, b)
        self.assertEqual(json.loads(gzip.decompress(a)), json.loads(json.dumps(pack)))


if __name__ == "__main__":
    unittest.main()
