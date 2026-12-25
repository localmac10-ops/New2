import unittest
from datetime import date

import make_collections as mc


class MovingFestivals(unittest.TestCase):
    def test_easter_and_thanksgiving(self):
        self.assertEqual(mc.easter(2025), date(2025, 4, 20))
        self.assertEqual(mc.easter(2026), date(2026, 4, 5))
        self.assertEqual(mc.easter(2027), date(2027, 3, 28))
        self.assertEqual(mc.thanksgiving(2026), date(2026, 11, 26))
        self.assertEqual(mc.thanksgiving(2030), date(2030, 11, 28))

    def test_every_moving_festival_has_a_seasonal_entry_and_all_years(self):
        seasonal = {s[0] for s in mc.SEASONAL}
        for cid, (days, _) in mc.MOVING.items():
            self.assertIn(cid, seasonal)
            years = {date.fromisoformat(d).year for d in days}
            self.assertTrue(set(mc.YEARS) <= years, cid)

    def test_windows_surround_the_day(self):
        w = mc.dated_windows("diwali")[0]
        self.assertEqual((w["from"], w["to"]), ("2026-10-18", "2026-11-13"))


if __name__ == "__main__":
    unittest.main()
