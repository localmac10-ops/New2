#!/usr/bin/env python3
"""Regenerate content/collections.json from recipe seasons and tags.

Run after adding recipes, then rebuild the pack:
    python3 tools/content/make_collections.py && python3 tools/content/build.py

Lunar festivals (Eid, Ramadan, Lunar New Year, Onam, ...) move every year: their windows
below are set for 2027 and must be shifted yearly (ship the change in an update pack).
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
MIN_RECIPES = 4
MAX_RECIPES = 40

# id, title, description, season-or-tag key, window (MM-DD from, to) or None
SEASONAL = [
    ("diwali", "Diwali Feast", "Sweets, snacks and rich curries for the festival of lights.", "diwali", ("10-01", "11-20")),
    ("holi", "Holi Treats", "Thandai, gujiya and colourful snacks for the spring festival.", "holi", ("02-15", "03-31")),
    ("navratri", "Navratri Fasting", "Grain-free, onion-free dishes for the nine nights.", "navratri", ("09-15", "10-31")),
    ("ramadan", "Iftar Table", "Dishes to break the fast during Ramadan.", "ramadan", ("01-25", "03-12")),
    ("eid", "Eid Feasts", "Biryanis, kebabs and sweets for Eid celebrations.", "eid", ("03-01", "05-25")),
    ("lunar-new-year", "Lunar New Year", "Dumplings, noodles and lucky dishes for the new year.", "lunar-new-year", ("01-20", "02-20")),
    ("christmas", "Christmas Table", "Roasts, cakes and festive bakes.", "christmas", ("12-01", "01-06")),
    ("nowruz", "Nowruz", "Herb-filled dishes for the Persian new year.", "nowruz", ("03-10", "04-02")),
    ("onam", "Onam Sadya", "Dishes from Kerala's harvest feast on a banana leaf.", "onam", ("08-20", "09-20")),
    ("durga-puja", "Durga Puja", "Bengali festival favourites, from bhog to sweets.", "durga-puja", ("09-25", "10-25")),
    ("ganesh-chaturthi", "Ganesh Chaturthi", "Modak and offerings for Ganpati.", "ganesh-chaturthi", ("08-20", "09-15")),
    ("raksha-bandhan", "Raksha Bandhan", "Sweets to share with siblings.", "raksha-bandhan", ("08-01", "08-25")),
    ("pongal", "Pongal & Sankranti", "Harvest-festival rice dishes and sweets.", "pongal", ("01-08", "01-20")),
    ("easter", "Easter", "Spring bakes and festive dishes.", "easter", ("03-15", "04-10")),
    ("thanksgiving", "Thanksgiving", "Comforting dishes for a shared table.", "thanksgiving", ("11-10", "11-30")),
    ("winter", "Winter Warmers", "Hearty, warming dishes for cold days.", "winter", ("12-01", "02-28")),
    ("summer", "Summer Coolers", "Light, cooling dishes for hot days.", "summer", ("04-01", "06-30")),
    ("monsoon", "Monsoon Cravings", "Fritters, chai-time snacks and comfort bowls for rainy days.", "monsoon", ("06-15", "09-30")),
]

EVERGREEN = [
    ("quick-weeknight", "Quick Weeknight", "On the table in 30 minutes or less.", "quick"),
    ("budget", "Budget Friendly", "Big flavour from cheap, everyday ingredients.", "budget"),
    ("street-food", "Street Food", "Snacks and bites from the world's street stalls.", "street-food"),
    ("one-pot", "One Pot", "Fewer dishes to wash.", "one-pot"),
    ("lunchbox", "Lunchbox", "Packs well and tastes good at room temperature.", "lunchbox"),
    ("breakfast", "Breakfasts of the World", "How the world starts its day.", "breakfast"),
    ("soups", "Soups", "Bowls of comfort from every corner.", "soup"),
    ("no-cook", "No Cooking Needed", "Salads, drinks and dishes with no stove.", "no-cook"),
    ("kid-friendly", "Kid Friendly", "Mild, fun dishes children enjoy.", "kid-friendly"),
    ("party", "Party Food", "Dishes made for sharing with a crowd.", "party"),
    ("make-ahead", "Make Ahead", "Cook once, eat well later.", "make-ahead"),
]


def load_recipes() -> list[dict]:
    out = []
    for f in sorted((CONTENT / "recipes").glob("*.json")):
        d = json.loads(f.read_text(encoding="utf-8"))
        out.extend(d if isinstance(d, list) else d["recipes"])
    return out


def pick(recipes: list[dict]) -> list[str]:
    """Round-robin across cuisines so a collection is not one cuisine; deterministic."""
    by_cuisine: dict[str, list[str]] = {}
    for r in sorted(recipes, key=lambda r: (r["cuisine"], r["id"])):
        by_cuisine.setdefault(r["cuisine"], []).append(r["id"])
    queues = [by_cuisine[c] for c in sorted(by_cuisine)]
    out: list[str] = []
    while len(out) < MAX_RECIPES and any(queues):
        for q in queues:
            if q and len(out) < MAX_RECIPES:
                out.append(q.pop(0))
    return out


def main() -> None:
    recipes = load_recipes()
    cols = []
    for cid, title, desc, key, (frm, to) in SEASONAL:
        ids = pick([r for r in recipes if key in r.get("seasons", [])])
        if len(ids) >= MIN_RECIPES:
            cols.append({"id": cid, "title": title, "description": desc, "recipes": ids, "window": {"from": frm, "to": to}})
    for cid, title, desc, tag in EVERGREEN:
        ids = pick([r for r in recipes if tag in r.get("tags", [])])
        if len(ids) >= MIN_RECIPES:
            cols.append({"id": cid, "title": title, "description": desc, "recipes": ids})
    path = CONTENT / "collections.json"
    path.write_text(json.dumps(cols, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"wrote {len(cols)} collections to {path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
