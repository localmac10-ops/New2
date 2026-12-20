#!/usr/bin/env python3
"""Heuristic review of recipe steps against ingredient lists.

Flags (1) a known ingredient that a step names but the recipe does not list and
(2) a listed ingredient that no step mentions. Both are hints for a human, not errors.
Usage: python3 tools/content/review_steps.py [--ignore] [recipe-id ...]
"""
import glob, json, os, re, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "content")
IGNORE_FILE = os.path.join(ROOT, "review_ignore.json")
# Words too generic to mean "this ingredient is missing".
STOP = {"leav", "chily", "peel", "stem", "grain", "chunk", "biscuit", "syrup", "water", "salt", "oil", "pepper", "sugar", "butter", "flour", "stock", "milk", "cream", "egg", "eggs", "heat", "sauce",
        "paste", "powder", "leaves", "seeds", "juice", "fresh", "dried", "ground", "whole", "black", "white", "green", "red", "sweet",
        "hot", "cold", "golden", "crisp", "large", "small", "soft", "heavy", "firm", "cooked", "roasted", "coarse", "dark", "light", "liquid", "paper", "baking", "roll", "stick", "sheet", "flat", "salted", "long", "stone", "finger", "blend", "bird", "bone", "wood", "bottle", "cake", "nut", "puff", "leaf", "banana", "glas", "chop", "flak", "grit", "cub", "bean", "custard", "pastry", "cutlet", "breast", "thigh", "berry", "herb", "masala", "warm", "olive", "cooking", "rice", "bread", "onion", "garlic", "ginger", "lemon", "lime", "tomato", "chilli",
        "chili", "spice", "spices", "mix", "mixture", "vinegar", "wine", "beer", "honey", "cheese", "meat", "fish", "chicken", "beef", "pork", "lamb"}

def load(pattern):
    out = []
    for f in sorted(glob.glob(os.path.join(ROOT, pattern))):
        d = json.load(open(f, encoding="utf-8"))
        out += d if isinstance(d, list) else d.get("recipes", [])
    return out

def stem(w):
    for suf in ("ies", "es", "s"):
        if w.endswith(suf) and len(w) - len(suf) >= 3:
            return w[: -len(suf)] + ("y" if suf == "ies" else "")
    return w

def words(s):
    return [stem(w) for w in re.findall(r"[a-z]{3,}", s.lower())]

def main():
    want = [a for a in sys.argv[1:] if not a.startswith("--")]
    ign = json.load(open(IGNORE_FILE)) if "--ignore" in sys.argv and os.path.exists(IGNORE_FILE) else {}
    ings = {i["id"]: i for i in load("ingredients/*.json")}
    # word -> ingredient ids whose name (not aka) contains it
    index = {}
    for i in ings.values():
        head = re.sub(r"\(.*?\)", "", i["name"]).replace(",", " ").split()
        for w in set(words(head[-1] if head else "")):  # the noun that names the ingredient ("Golden syrup" -> syrup)
            if w not in STOP:
                index.setdefault(w, set()).add(i["id"])
    hits = 0
    for r in load("recipes/*.json"):
        if want and r["id"] not in want:
            continue
        listed = set()
        listed_words = set()
        for l in r["ingredients"]:
            listed.add(l["id"])
            info = ings.get(l["id"], {})
            for w in words(info.get("name", l["id"].replace("_", " ")) + " " + " ".join(info.get("aka", [])) + " " + l.get("note", "") + " " + l["id"].replace("_", " ")):
                listed_words.add(w)
        text = " ".join(s if isinstance(s, str) else s["text"] for s in r["steps"])
        step_words = set(words(text))
        skip = set(ign.get(r["id"], []))
        # (1) named in steps, not listed
        miss = []
        for w in sorted(step_words):
            if w in index and w not in listed_words and w not in words(r["title"]) and w not in skip:
                if not (index[w] & listed):
                    miss.append(w)
        # (2) listed, never named in steps
        unused = []
        for l in r["ingredients"]:
            info = ings.get(l["id"], {})
            names = set(words(info.get("name", "") + " " + " ".join(info.get("aka", [])) + " " + l["id"].replace("_", " ")))
            if "oil" in l["id"] or "ghee" in l["id"] or l["id"] in {"water", "salt", "butter"} or info.get("aisle") in ("spices", "spice"):
                continue  # steps say "the fat" or "heat the oil"; too noisy
            if names and not (names & step_words) and l["id"] not in skip:
                unused.append(l["id"])
        if miss or unused:
            hits += 1
            print(f"{r['id']}: named-not-listed={miss} listed-not-named={unused}")
    print(f"-- {hits} recipes flagged", file=sys.stderr)

main()
