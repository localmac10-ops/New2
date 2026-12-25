#!/usr/bin/env python3
"""Dish picture packs for over-the-air delivery.

  prompts  -> writes images/prompts.jsonl: one text-to-image prompt per recipe (feed it to any image tool).
  pack DIR -> reads DIR/<recipeId>.(webp|jpg|jpeg|png), resizes to WebP, writes packs/<id>-v<N>.zip and its
              manifest entry (kind "images"). The app unpacks it into filesDir/images/ and shows the pictures
              instead of the drawn dish art.

Needs Pillow for `pack` (pip install pillow).
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
PACKS_DIR = ROOT / "packs"
PROMPTS_OUT = ROOT / "images" / "prompts.jsonl"
GRADLE = ROOT / "app" / "build.gradle.kts"
SCHEMA = 1
MAX_SIDE = 960
QUALITY = 78
MAX_PACK = 48 * 1024 * 1024  # the app refuses packs over 64 MiB; stay well below
ID_RE = re.compile(r"^[a-z0-9][a-z0-9-]{0,100}$")
EXTS = {".webp", ".jpg", ".jpeg", ".png"}
FIXED_TIME = (2020, 1, 1, 0, 0, 0)  # zip timestamps: same input -> same bytes


def recipes(content: Path = CONTENT) -> dict[str, dict]:
    out = {}
    for f in sorted((content / "recipes").glob("*.json")):
        for r in json.loads(f.read_text())["recipes"]:
            out[r["id"]] = r
    return out


def prompt_for(r: dict, cuisine_names: dict[str, str]) -> str:
    vessel = (r.get("art") or {}).get("vessel", "plate")
    cuisine = cuisine_names.get(r["cuisine"], r["cuisine"])
    return (f"{r['title']}, {cuisine} dish: {r['description']} Served in a {vessel}. "
            "Overhead food photo, natural daylight, plain wooden table, no text, no hands, no logos.")


def write_prompts(content: Path = CONTENT, out: Path = PROMPTS_OUT) -> int:
    cuisines = {c["id"]: c["name"] for c in json.loads((content / "cuisines.json").read_text())}
    rs = recipes(content)
    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("w", encoding="utf-8") as f:
        for rid in sorted(rs):
            f.write(json.dumps({"id": rid, "file": f"{rid}.webp", "prompt": prompt_for(rs[rid], cuisines)}, ensure_ascii=False) + "\n")
    return len(rs)


def to_webp(path: Path) -> bytes:
    from PIL import Image  # imported here so `prompts` works without Pillow

    with Image.open(path) as im:
        im = im.convert("RGB")
        im.thumbnail((MAX_SIDE, MAX_SIDE))
        buf = io.BytesIO()
        im.save(buf, "WEBP", quality=QUALITY, method=6)
        return buf.getvalue()


def build_zip(src: Path, known_ids: set[str]) -> tuple[bytes, list[str]]:
    """Returns (zip bytes, errors). Every file must be <known recipe id>.<image ext>; one picture per recipe."""
    errs, pics = [], {}
    for f in sorted(src.iterdir()):
        if f.name.startswith("."):
            continue
        if f.suffix.lower() not in EXTS:
            errs.append(f"{f.name}: not an image (.webp .jpg .png)")
        elif not ID_RE.match(f.stem) or f.stem not in known_ids:
            errs.append(f"{f.name}: no recipe with id '{f.stem}'")
        elif f.stem in pics:
            errs.append(f"{f.name}: second picture for '{f.stem}'")
        else:
            pics[f.stem] = f
    if errs:
        return b"", errs
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_STORED) as z:  # WebP is already compressed
        for rid in sorted(pics):
            z.writestr(zipfile.ZipInfo(f"images/{rid}.webp", FIXED_TIME), to_webp(pics[rid]))
    return buf.getvalue(), []


def app_version_code(gradle: Path = GRADLE) -> int:
    m = re.search(r"versionCode\s*=\s*(\d+)", gradle.read_text())
    return int(m.group(1)) if m else 1


def publish(pack_id: str, version: int, data: bytes, title: str, notes: str, min_app: int, packs_dir: Path = PACKS_DIR) -> Path:
    packs_dir.mkdir(exist_ok=True)
    name = f"{pack_id}-v{version}.zip"
    (packs_dir / name).write_bytes(data)
    mpath = packs_dir / "manifest.json"
    manifest = json.loads(mpath.read_text()) if mpath.exists() else {"schema": SCHEMA, "packs": []}
    old = next((p for p in manifest["packs"] if p["id"] == pack_id), None)
    if old and old["version"] >= version:
        raise SystemExit(f"{pack_id} v{old['version']} already published: use --version {old['version'] + 1}")
    entry = {"id": pack_id, "version": version, "file": name, "sha256": hashlib.sha256(data).hexdigest(),
             "size": len(data), "minApp": min_app, "title": title, "notes": notes, "kind": "images"}
    manifest["packs"] = sorted([p for p in manifest["packs"] if p["id"] != pack_id] + [entry], key=lambda p: p["id"])
    mpath.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
    return packs_dir / name


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("prompts", help="write images/prompts.jsonl")
    pk = sub.add_parser("pack", help="build and publish an image pack from a folder")
    pk.add_argument("src", type=Path)
    pk.add_argument("--id", default="images-1", help="pack id, must start with 'images' (default images-1)")
    pk.add_argument("--version", type=int, required=True)
    pk.add_argument("--title", default="Dish pictures")
    pk.add_argument("--notes", default="")
    a = ap.parse_args()

    if a.cmd == "prompts":
        print(f"wrote {write_prompts()} prompts -> {PROMPTS_OUT.relative_to(ROOT)}")
        return 0
    if not a.id.startswith("images") or not ID_RE.match(a.id):
        print("--id must look like images-1", file=sys.stderr)
        return 1
    data, errs = build_zip(a.src, set(recipes()))
    for e in errs:
        print(e, file=sys.stderr)
    if errs:
        return 1
    if len(data) > MAX_PACK:
        print(f"pack is {len(data) >> 20} MiB, limit {MAX_PACK >> 20} MiB: split the folder into several packs (--id images-2 ...)", file=sys.stderr)
        return 1
    out = publish(a.id, a.version, data, a.title, a.notes, app_version_code())
    print(f"published {out.relative_to(ROOT)} ({len(data) / 1024:.0f} KiB)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
