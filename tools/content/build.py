#!/usr/bin/env python3
"""Recipe Atlas content pipeline: validate + compile content/ into app packs.

Python stdlib only.

  python3 tools/content/build.py            validate, write bundled core pack
  python3 tools/content/build.py --check    validate, fail if bundled pack is stale
  python3 tools/content/build.py --validate validate only
  python3 tools/content/build.py --stats    print content statistics
"""
from __future__ import annotations

import argparse
import hashlib
import gzip
import io
import json
import re
import sys
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
# gzip JSON. Not named *.gz: AGP silently decompresses and renames .gz assets, breaking the app at runtime.
PACKS_DIR = ROOT / "packs"
CORE_OUT = ROOT / "app" / "src" / "main" / "assets" / "content" / "core.pack"
CORE_VERSION_OUT = CORE_OUT.with_name("core.version")

SCHEMA = 1
ID_RE = re.compile(r"^[a-z0-9]+(?:[-_][a-z0-9]+)*$")
HEX_RE = re.compile(r"^#[0-9A-Fa-f]{6}$")
ISO2_RE = re.compile(r"^[A-Z]{2}$")
MMDD_RE = re.compile(r"^(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$")

LANGS = ["en", "hi", "bn", "mr", "ta", "te", "gu", "kn", "ml", "pa", "es", "fr", "ar"]
MASS = {"g": 1.0, "kg": 1000.0}
VOLUME_ML = {"ml": 1.0, "l": 1000.0, "tsp": 5.0, "tbsp": 15.0, "cup": 240.0}
COUNT = {"piece", "slice", "sprig", "handful"}
SPECIAL = {"pinch", "to_taste"}
UNITS = set(MASS) | set(VOLUME_ML) | COUNT | SPECIAL
GRAMS_PER_KEYS = {"piece", "slice", "sprig", "handful", "cup", "tbsp", "tsp", "ml"}

COURSES = {"breakfast", "main", "side", "soup", "salad", "snack", "dessert", "drink", "bread", "condiment"}
VESSELS = {"plate", "bowl", "glass", "cup", "pot", "pan", "tray", "board", "skewer", "leaf", "basket", "jar"}
AISLES = {
    "produce", "herbs", "dairy", "eggs", "meat", "seafood", "bakery", "grains", "pulses",
    "spices", "oils", "condiments", "baking", "nuts", "frozen", "canned", "beverages", "international", "other",
}
INGREDIENT_TAGS = {
    "meat", "poultry", "fish", "seafood", "pork", "beef", "egg", "dairy", "honey", "gelatin", "alcohol",
    "root", "allium", "mushroom", "gluten", "grain", "pulse", "vrat_ok", "liquid", "whole", "sweetener",
    "fat", "spice", "herb", "fruit", "vegetable", "leafy", "nut", "seed", "soy", "fermented",
}
ALLERGENS = {"gluten", "dairy", "egg", "peanut", "tree_nut", "soy", "fish", "shellfish", "sesame", "mustard", "celery", "sulphite", "lupin", "mollusc"}
REGIONS = {"Africa", "Americas", "Asia", "Europe", "Middle East", "Oceania"}
BADGE_RULES = {"countries", "cooks", "region", "streak", "cuisines", "diet", "course", "favorites", "quiz"}
NUTRIENTS = ("kcal", "protein", "carbs", "fat", "fiber", "sugar", "sodium_mg")
CURRENCIES = ("INR", "USD")


class Errors:
    def __init__(self) -> None:
        self.items: list[str] = []

    def add(self, where: str, msg: str) -> None:
        self.items.append(f"{where}: {msg}")

    def __bool__(self) -> bool:
        return bool(self.items)


def load_json(path: Path, errs: Errors):
    try:
        with path.open(encoding="utf-8") as f:
            return json.load(f)
    except json.JSONDecodeError as e:
        errs.add(str(path.relative_to(ROOT)), f"invalid JSON: {e}")
    except OSError as e:
        errs.add(str(path.relative_to(ROOT)), f"cannot read: {e}")
    return None


def _num(v) -> bool:
    return isinstance(v, (int, float)) and not isinstance(v, bool)


def _str(v, min_len: int = 1) -> bool:
    return isinstance(v, str) and len(v.strip()) >= min_len


def grams_per_unit(ing: dict, unit: str) -> float | None:
    """Grams for 1 unit of `ing`. Mirrors app domain/Units.kt. None = not convertible."""
    gp = ing.get("gramsPer", {}) or {}
    if unit in MASS:
        return MASS[unit]
    if unit == "pinch":
        return 0.3
    if unit == "to_taste":
        return 0.0
    if unit in COUNT:
        return gp.get(unit)
    if unit in VOLUME_ML:
        if unit in gp:
            return gp[unit]
        ml = VOLUME_ML[unit]
        if "ml" in gp:
            return gp["ml"] * ml
        if "cup" in gp:
            return gp["cup"] / 240.0 * ml
        if "tbsp" in gp:
            return gp["tbsp"] / 15.0 * ml
        if "tsp" in gp:
            return gp["tsp"] / 5.0 * ml
    return None


# ---------------------------------------------------------------- validators

def validate_ingredient(ing, where, errs: Errors) -> None:
    if not isinstance(ing, dict):
        errs.add(where, "ingredient must be an object")
        return
    iid = ing.get("id")
    if not (isinstance(iid, str) and ID_RE.match(iid)):
        errs.add(where, f"bad id {iid!r}")
    w = f"{where}[{iid}]"
    if not _str(ing.get("name")):
        errs.add(w, "name required")
    if ing.get("aisle") not in AISLES:
        errs.add(w, f"aisle {ing.get('aisle')!r} not in {sorted(AISLES)}")
    for t in ing.get("tags", []):
        if t not in INGREDIENT_TAGS:
            errs.add(w, f"unknown tag {t!r}")
    for a in ing.get("allergens", []):
        if a not in ALLERGENS:
            errs.add(w, f"unknown allergen {a!r}")
    for s in ing.get("aka", []):
        if not _str(s):
            errs.add(w, "aka entries must be non-empty strings")
    n = ing.get("nutrition")
    if not isinstance(n, dict):
        errs.add(w, "nutrition (per 100 g) required")
    else:
        for k in NUTRIENTS:
            v = n.get(k)
            if not _num(v) or v < 0:
                errs.add(w, f"nutrition.{k} must be a number >= 0")
        if all(_num(n.get(k)) for k in ("protein", "carbs", "fat", "kcal")):
            if n["protein"] + n["carbs"] + n["fat"] > 101:
                errs.add(w, "protein+carbs+fat > 100 g per 100 g")
            if n["kcal"] > 905:
                errs.add(w, "kcal > 900 per 100 g is impossible")
            est = 4 * n["protein"] + 4 * n["carbs"] + 9 * n["fat"]
            # alcohol and fibre make labels drift; flag only gross errors
            if "alcohol" not in ing.get("tags", []) and abs(est - n["kcal"]) > max(40, 0.35 * n["kcal"]):
                errs.add(w, f"kcal {n['kcal']} far from 4P+4C+9F={est:.0f}")
    gp = ing.get("gramsPer", {})
    if not isinstance(gp, dict):
        errs.add(w, "gramsPer must be an object")
    else:
        for k, v in gp.items():
            if k not in GRAMS_PER_KEYS:
                errs.add(w, f"gramsPer key {k!r} not allowed")
            elif not _num(v) or v <= 0:
                errs.add(w, f"gramsPer.{k} must be > 0")
    price = ing.get("price")
    if not isinstance(price, dict):
        errs.add(w, "price {INR, USD} per kg required")
    else:
        for c in CURRENCIES:
            if not _num(price.get(c)) or price[c] < 0:
                errs.add(w, f"price.{c} must be a number >= 0")


def validate_recipe(r, where, ingredients, cuisines, countries, errs: Errors) -> None:
    if not isinstance(r, dict):
        errs.add(where, "recipe must be an object")
        return
    rid = r.get("id")
    if not (isinstance(rid, str) and ID_RE.match(rid)):
        errs.add(where, f"bad recipe id {rid!r}")
    w = f"{where}[{rid}]"
    for f in ("title", "description", "story"):
        if not _str(r.get(f), 3):
            errs.add(w, f"{f} required")
    if r.get("country") not in countries:
        errs.add(w, f"unknown country {r.get('country')!r}")
    if r.get("cuisine") not in cuisines:
        errs.add(w, f"unknown cuisine {r.get('cuisine')!r}")
    if r.get("course") not in COURSES:
        errs.add(w, f"course {r.get('course')!r} not in {sorted(COURSES)}")
    s = r.get("servings")
    if not (isinstance(s, int) and 1 <= s <= 50):
        errs.add(w, "servings must be int 1..50")
    for f in ("prepMin", "cookMin"):
        v = r.get(f)
        if not (isinstance(v, int) and 0 <= v <= 72 * 60):
            errs.add(w, f"{f} must be int minutes 0..4320")
    if r.get("difficulty") not in (1, 2, 3):
        errs.add(w, "difficulty must be 1, 2 or 3")
    if r.get("spice") not in (0, 1, 2, 3):
        errs.add(w, "spice must be 0..3")
    for t in r.get("tags", []):
        if not (isinstance(t, str) and ID_RE.match(t)):
            errs.add(w, f"tag {t!r} must be kebab-case")
    for t in r.get("seasons", []):
        if not (isinstance(t, str) and ID_RE.match(t)):
            errs.add(w, f"season {t!r} must be kebab-case")
    ings = r.get("ingredients")
    if not (isinstance(ings, list) and ings):
        errs.add(w, "ingredients required")
        ings = []
    seen = set()
    for i, it in enumerate(ings):
        iw = f"{w}.ingredients[{i}]"
        if not isinstance(it, dict):
            errs.add(iw, "must be an object")
            continue
        iid = it.get("id")
        ing = ingredients.get(iid)
        if ing is None:
            errs.add(iw, f"unknown ingredient {iid!r}")
            continue
        key = (iid, it.get("group"))
        if key in seen:
            errs.add(iw, f"duplicate ingredient {iid!r} in same group")
        seen.add(key)
        unit = it.get("unit")
        if unit not in UNITS:
            errs.add(iw, f"unit {unit!r} not in {sorted(UNITS)}")
            continue
        qty = it.get("qty")
        if unit in SPECIAL:
            if qty is not None and (not _num(qty) or qty < 0):
                errs.add(iw, "qty must be >= 0")
        elif not _num(qty) or qty <= 0:
            errs.add(iw, "qty must be > 0")
        if grams_per_unit(ing, unit) is None:
            errs.add(iw, f"unit {unit!r} not convertible for {iid!r}: add gramsPer.{unit if unit in GRAMS_PER_KEYS else 'cup'}")
        for f in ("note", "group"):
            if f in it and not _str(it[f]):
                errs.add(iw, f"{f} must be non-empty")
        if "optional" in it and not isinstance(it["optional"], bool):
            errs.add(iw, "optional must be boolean")
    steps = r.get("steps")
    if not (isinstance(steps, list) and steps):
        errs.add(w, "steps required")
        steps = []
    for i, st in enumerate(steps):
        sw = f"{w}.steps[{i}]"
        if not (isinstance(st, dict) and _str(st.get("text"), 5)):
            errs.add(sw, "step needs text")
            continue
        if "timerSec" in st and not (isinstance(st["timerSec"], int) and 5 <= st["timerSec"] <= 48 * 3600):
            errs.add(sw, "timerSec must be int 5..172800")
    for t in r.get("tips", []):
        if not _str(t, 3):
            errs.add(w, "tips must be non-empty strings")
    art = r.get("art")
    if art is not None:
        if not isinstance(art, dict) or art.get("vessel") not in VESSELS:
            errs.add(w, f"art.vessel must be one of {sorted(VESSELS)}")
        cols = (art or {}).get("colors", [])
        if not (isinstance(cols, list) and 1 <= len(cols) <= 4 and all(isinstance(c, str) and HEX_RE.match(c) for c in cols)):
            errs.add(w, "art.colors must be 1..4 #RRGGBB strings")


def validate_l10n(lang, data, where, ids, errs: Errors) -> None:
    if lang not in LANGS:
        errs.add(where, f"language {lang!r} not supported")
    sections = {
        "ingredients": ids["ingredients"], "countries": ids["countries"], "cuisines": ids["cuisines"],
        "recipes": ids["recipes"], "substitutions": ids["substitutions"], "collections": ids["collections"],
        "badges": ids["badges"],
    }
    for sec, valid in sections.items():
        block = data.get(sec, {})
        if not isinstance(block, dict):
            errs.add(where, f"{sec} must be an object")
            continue
        for k in block:
            if k not in valid:
                errs.add(f"{where}.{sec}", f"unknown id {k!r}")
    for rid, tr in data.get("recipes", {}).items():
        steps = tr.get("steps")
        if steps is not None and rid in ids["recipe_steps"] and len(steps) != ids["recipe_steps"][rid]:
            errs.add(f"{where}.recipes[{rid}]", f"steps has {len(steps)} items, recipe has {ids['recipe_steps'][rid]}")
        tips = tr.get("tips")
        if tips is not None and rid in ids["recipe_tips"] and len(tips) != ids["recipe_tips"][rid]:
            errs.add(f"{where}.recipes[{rid}]", f"tips has {len(tips)} items, recipe has {ids['recipe_tips'][rid]}")


# ---------------------------------------------------------------- loading

def load_l10n(l10n_dir: Path, errs: Errors) -> dict:
    """Read <lang>.json and/or <lang>/*.json; parts merge per id and field, a field translated twice is an error."""
    out: dict = {}
    for p in sorted(l10n_dir.glob("*.json")) + sorted(l10n_dir.glob("*/*.json")):
        lang = p.stem if p.parent == l10n_dir else p.parent.name
        doc = load_json(p, errs)
        if doc is None:
            continue
        merged = out.setdefault(lang, {})
        for sec, block in doc.items():
            if not isinstance(block, dict):
                errs.add(p.name, f"{sec} must be an object")
                continue
            dst = merged.setdefault(sec, {})
            for k, v in block.items():
                cur = dst.setdefault(k, {})
                for field, val in (v.items() if isinstance(v, dict) else []):
                    if field in cur:
                        errs.add(f"{lang}/{p.name}", f"{sec}[{k}].{field} already translated in another {lang} file")
                    cur[field] = val
    return out


def load_all(errs: Errors) -> dict:
    data: dict = {"ingredients": {}, "countries": {}, "cuisines": {}, "recipes": {}, "substitutions": {},
                  "collections": {}, "badges": {}, "l10n": {}}
    meta = load_json(CONTENT / "pack.json", errs) or {}
    data["meta"] = meta

    def collect(kind: str, files, key: str = "id", list_key: str | None = None) -> None:
        for p in files:
            doc = load_json(p, errs)
            if doc is None:
                continue
            items = doc.get(list_key, []) if list_key else doc
            if not isinstance(items, list):
                errs.add(str(p.relative_to(ROOT)), "expected a list")
                continue
            for it in items:
                k = it.get(key) if isinstance(it, dict) else None
                if k in data[kind]:
                    errs.add(str(p.relative_to(ROOT)), f"duplicate {kind} id {k!r} (also in {data[kind][k]['_file']})")
                    continue
                if isinstance(it, dict):
                    it["_file"] = str(p.relative_to(ROOT))
                    data[kind][k] = it

    collect("ingredients", sorted((CONTENT / "ingredients").glob("*.json")))
    collect("countries", [CONTENT / "countries.json"], key="code")
    collect("cuisines", [CONTENT / "cuisines.json"])
    collect("recipes", sorted((CONTENT / "recipes").glob("*.json")), list_key="recipes")
    if (CONTENT / "substitutions.json").exists():
        collect("substitutions", [CONTENT / "substitutions.json"])
    if (CONTENT / "collections.json").exists():
        collect("collections", [CONTENT / "collections.json"])
    if (CONTENT / "badges.json").exists():
        collect("badges", [CONTENT / "badges.json"])
    data["l10n"] = load_l10n(CONTENT / "l10n", errs)
    return data


def validate(data: dict, errs: Errors) -> None:
    meta = data["meta"]
    if not (isinstance(meta.get("id"), str) and isinstance(meta.get("version"), int) and meta["version"] >= 1):
        errs.add("content/pack.json", "needs {id: str, version: int>=1}")
    for k, ing in data["ingredients"].items():
        validate_ingredient(ing, ing["_file"], errs)
    for code, c in data["countries"].items():
        w = f"countries[{code}]"
        if not (isinstance(code, str) and ISO2_RE.match(code)):
            errs.add(w, "code must be ISO 3166-1 alpha-2")
        if not _str(c.get("name")):
            errs.add(w, "name required")
        if c.get("region") not in REGIONS:
            errs.add(w, f"region must be one of {sorted(REGIONS)}")
        if not (_num(c.get("lat")) and -90 <= c["lat"] <= 90 and _num(c.get("lon")) and -180 <= c["lon"] <= 180):
            errs.add(w, "lat/lon required")
        if not _str(c.get("story"), 10):
            errs.add(w, "story required")
    for cid, c in data["cuisines"].items():
        w = f"cuisines[{cid}]"
        if not (isinstance(cid, str) and ID_RE.match(cid)):
            errs.add(w, "bad id")
        if c.get("country") not in data["countries"]:
            errs.add(w, f"unknown country {c.get('country')!r}")
        if not _str(c.get("name")) or not _str(c.get("description"), 10):
            errs.add(w, "name and description required")
    for rid, r in data["recipes"].items():
        validate_recipe(r, r["_file"], data["ingredients"], data["cuisines"], data["countries"], errs)
    for sid, s in data["substitutions"].items():
        w = f"substitutions[{sid}]"
        if s.get("for") not in data["ingredients"]:
            errs.add(w, f"unknown ingredient {s.get('for')!r}")
        opts = s.get("options")
        if not (isinstance(opts, list) and opts):
            errs.add(w, "options required")
            continue
        for o in opts:
            if not _str(o.get("text"), 5):
                errs.add(w, "option text required")
            for u in o.get("uses", []):
                if u not in data["ingredients"]:
                    errs.add(w, f"option uses unknown ingredient {u!r}")
    for cid, c in data["collections"].items():
        w = f"collections[{cid}]"
        if not _str(c.get("title")) or not _str(c.get("description"), 5):
            errs.add(w, "title and description required")
        rs = c.get("recipes", [])
        if not rs:
            errs.add(w, "recipes required")
        for r in rs:
            if r not in data["recipes"]:
                errs.add(w, f"unknown recipe {r!r}")
        win = c.get("window")
        if win is not None and not (MMDD_RE.match(str(win.get("from", ""))) and MMDD_RE.match(str(win.get("to", "")))):
            errs.add(w, "window needs from/to as MM-DD")
        for d in c.get("dates", []):
            try:
                ok = date.fromisoformat(d["from"]) <= date.fromisoformat(d["to"])
            except (KeyError, TypeError, ValueError):
                ok = False
            if not ok:
                errs.add(w, f"dates entry {d!r} needs from <= to as YYYY-MM-DD")
    for bid, b in data["badges"].items():
        w = f"badges[{bid}]"
        if not _str(b.get("title")) or not _str(b.get("description"), 5):
            errs.add(w, "title and description required")
        rule = b.get("rule", {})
        if rule.get("type") not in BADGE_RULES:
            errs.add(w, f"rule.type must be one of {sorted(BADGE_RULES)}")
        if not (isinstance(rule.get("n"), int) and rule["n"] >= 1):
            errs.add(w, "rule.n must be int >= 1")
    ids = {
        "ingredients": data["ingredients"], "countries": data["countries"], "cuisines": data["cuisines"],
        "recipes": data["recipes"], "substitutions": data["substitutions"], "collections": data["collections"],
        "badges": data["badges"],
        "recipe_steps": {k: len(v.get("steps", [])) for k, v in data["recipes"].items()},
        "recipe_tips": {k: len(v.get("tips", [])) for k, v in data["recipes"].items()},
    }
    for lang, doc in data["l10n"].items():
        validate_l10n(lang, doc, f"l10n/{lang}.json", ids, errs)
    # Two recipes with the same title look like one dish twice in lists and search.
    titled = {"en": {rid: r.get("title") for rid, r in data["recipes"].items()}}
    for lang, doc in data["l10n"].items():
        titled[lang] = {rid: x.get("title") for rid, x in doc.get("recipes", {}).items()}
    for lang, titles in titled.items():
        seen: dict = {}
        for rid in sorted(titles):
            t = titles[rid]
            if _str(t):
                key = t.strip().casefold()
                if key in seen:
                    errs.add(f"{lang} recipes[{rid}]", f"title {t!r} already used by {seen[key]}")
                seen.setdefault(key, rid)


# ---------------------------------------------------------------- compile

def _strip(obj):
    if isinstance(obj, dict):
        return {k: _strip(v) for k, v in obj.items() if not k.startswith("_")}
    if isinstance(obj, list):
        return [_strip(v) for v in obj]
    return obj


def compile_pack(data: dict) -> dict:
    def ordered(kind: str):
        return [_strip(data[kind][k]) for k in sorted(data[kind])]

    return {
        "schema": SCHEMA,
        "packId": data["meta"]["id"],
        "version": data["meta"]["version"],
        "title": data["meta"].get("title", "Recipe Atlas core"),
        "notes": data["meta"].get("notes", ""),
        "ingredients": ordered("ingredients"),
        "countries": ordered("countries"),
        "cuisines": ordered("cuisines"),
        "recipes": ordered("recipes"),
        "substitutions": ordered("substitutions"),
        "collections": ordered("collections"),
        "badges": ordered("badges"),
        "l10n": {lang: _strip(data["l10n"][lang]) for lang in sorted(data["l10n"])},
    }


def pack_bytes(pack: dict) -> bytes:
    raw = json.dumps(pack, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")
    buf = io.BytesIO()
    # mtime=0 + fixed filename -> deterministic output, so --check can compare bytes
    with gzip.GzipFile(filename="", mode="wb", fileobj=buf, mtime=0, compresslevel=9) as gz:
        gz.write(raw)
    return buf.getvalue()


def stats(data: dict) -> str:
    by_country: dict[str, int] = {}
    for r in data["recipes"].values():
        by_country[r.get("country", "?")] = by_country.get(r.get("country", "?"), 0) + 1
    lines = [
        f"ingredients   {len(data['ingredients'])}",
        f"countries     {len(data['countries'])} ({len(by_country)} with recipes)",
        f"cuisines      {len(data['cuisines'])}",
        f"recipes       {len(data['recipes'])}",
        f"substitutions {len(data['substitutions'])}",
        f"collections   {len(data['collections'])}",
        f"badges        {len(data['badges'])}",
        "l10n          " + ", ".join(f"{k}:{len(v.get('recipes', {}))}r/{len(v.get('ingredients', {}))}i" for k, v in sorted(data["l10n"].items())),
    ]
    return "\n".join(lines)


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="fail if bundled pack is out of date")
    ap.add_argument("--validate", action="store_true", help="validate only")
    ap.add_argument("--stats", action="store_true")
    ap.add_argument("--publish", action="store_true", help="also write packs/core-v<N>.pack + packs/manifest.json for over-the-air updates")
    args = ap.parse_args(argv)

    errs = Errors()
    data = load_all(errs)
    if not errs:
        validate(data, errs)
    if errs:
        print(f"{len(errs.items)} content error(s):", file=sys.stderr)
        for e in errs.items[:300]:
            print("  " + e, file=sys.stderr)
        return 1
    if args.stats:
        print(stats(data))
    if args.validate:
        print("content OK")
        return 0
    out = pack_bytes(compile_pack(data))
    if args.check:
        ver = str(data["meta"]["version"])
        if not CORE_OUT.exists() or CORE_OUT.read_bytes() != out or not CORE_VERSION_OUT.exists() or CORE_VERSION_OUT.read_text().strip() != ver:
            print("bundled pack is stale: run python3 tools/content/build.py", file=sys.stderr)
            return 1
        print("content OK, bundled pack up to date")
        return 0
    CORE_OUT.parent.mkdir(parents=True, exist_ok=True)
    CORE_OUT.write_bytes(out)
    CORE_VERSION_OUT.write_text(str(data["meta"]["version"]) + "\n")
    print(f"wrote {CORE_OUT.relative_to(ROOT)} ({len(out) / 1024:.1f} KiB)")
    if args.publish:
        publish(data["meta"], out)
    return 0


def publish(meta: dict, out: bytes) -> None:
    """Writes the update pack and its manifest entry. Apps download packs whose version beats what they have."""
    PACKS_DIR.mkdir(exist_ok=True)
    name = f"{meta['id']}-v{meta['version']}.pack"
    (PACKS_DIR / name).write_bytes(out)
    manifest_path = PACKS_DIR / "manifest.json"
    manifest = json.loads(manifest_path.read_text()) if manifest_path.exists() else {"schema": SCHEMA, "packs": []}
    entry = {
        "id": meta["id"], "version": meta["version"], "file": name,
        "sha256": hashlib.sha256(out).hexdigest(), "size": len(out),
        "minApp": meta.get("minApp", 1), "title": meta.get("title", ""), "notes": meta.get("notes", ""),
    }
    manifest["packs"] = [p for p in manifest["packs"] if p["id"] != meta["id"]] + [entry]
    manifest["packs"].sort(key=lambda p: p["id"])
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
    print(f"published {name} -> {manifest_path}")


if __name__ == "__main__":
    sys.exit(main())
