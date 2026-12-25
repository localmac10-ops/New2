#!/usr/bin/env python3
"""Check every res/values-*/strings.xml against the English base.

Fails on: keys not in the base, placeholder mismatch (%1$s, %d, ...), plurals missing 'other',
unescaped apostrophes, and translations of translatable="false" strings. Missing keys only warn
(Android falls back to English) unless --strict.
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

RES = Path(__file__).resolve().parents[2] / "app/src/main/res"
# CLDR plural categories Android needs per language (others: one + other).
REQUIRED_PLURALS = {"ar": {"zero", "one", "two", "few", "many", "other"}, "fr": {"one", "many", "other"},
                    "es": {"one", "many", "other"}}
PH = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfx%]")


def load(path: Path) -> tuple[dict[str, str], dict[str, dict[str, str]], set[str]]:
    root = ET.parse(path).getroot()
    strings, plurals, fixed = {}, {}, set()
    for el in root:
        name = el.get("name")
        if el.tag == "string":
            strings[name] = "".join(el.itertext())
            if el.get("translatable") == "false":
                fixed.add(name)
        elif el.tag == "plurals":
            plurals[name] = {i.get("quantity"): "".join(i.itertext()) for i in el}
    return strings, plurals, fixed


def placeholders(s: str) -> list[str]:
    return sorted(p for p in PH.findall(s) if p != "%%")


def bad_apostrophe(s: str) -> bool:
    return bool(re.search(r"(?<!\\)'", s)) and not (s.startswith('"') and s.endswith('"'))


def main() -> int:
    strict = "--strict" in sys.argv
    base_s, base_p, fixed = load(RES / "values/strings.xml")
    errors, warnings = [], []
    for f in sorted(RES.glob("values-*/strings.xml")):
        lang = f.parent.name
        s, p, _ = load(f)
        for k, v in s.items():
            if k not in base_s:
                errors.append(f"{lang}: unknown key {k}")
            elif k in fixed:
                errors.append(f"{lang}: {k} is translatable=false")
            elif placeholders(v) != placeholders(base_s[k]):
                errors.append(f"{lang}: {k} placeholders {placeholders(v)} != {placeholders(base_s[k])}")
            if bad_apostrophe(v):
                errors.append(f"{lang}: {k} has an unescaped apostrophe")
        for k, q in p.items():
            if k not in base_p:
                errors.append(f"{lang}: unknown plurals {k}")
                continue
            need = REQUIRED_PLURALS.get(lang.removeprefix("values-"), {"one", "other"})
            if need - set(q):
                errors.append(f"{lang}: plurals {k} missing {sorted(need - set(q))}")
            want = placeholders(base_p[k]["other"])
            for qty, v in q.items():
                if placeholders(v) != want:
                    errors.append(f"{lang}: plurals {k}/{qty} placeholders {placeholders(v)} != {want}")
        missing = [k for k in base_s if k not in fixed and k not in s] + [k for k in base_p if k not in p]
        if missing:
            (errors if strict else warnings).append(f"{lang}: {len(missing)} missing, e.g. {missing[:5]}")
        print(f"{lang}: {len(s)} strings, {len(p)} plurals")
    for w in warnings:
        print("warning:", w)
    for e in errors:
        print("error:", e)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
