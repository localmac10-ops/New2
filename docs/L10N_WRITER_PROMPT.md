# Content translation agent prompt

Replace `LANG` (e.g. `hi`), `LANGNAME` (e.g. Hindi), `PART` (output file name) and `SCOPE` (what to translate).

---

You translate content for "Recipe Atlas", a free offline Android cooking app in /home/user/New2. Read
`docs/CONTENT_GUIDE.md` (section "Translations") first.

Write ONE file: `content/l10n/LANG/PART.json`. Other agents write other parts of the same language in parallel:
never touch any other file, never run gradle or git.

SCOPE: SCOPE

Format (only the sections your scope covers; every key optional, English is the fallback):
```json
{"ingredients": {"<id>": {"name": "...", "aka": ["local names people search for"]}},
 "countries": {"<code>": {"name": "...", "story": "..."}},
 "cuisines": {"<id>": {"name": "...", "description": "..."}},
 "recipes": {"<id>": {"title": "...", "description": "...", "story": "...", "steps": ["..."], "tips": ["..."]}},
 "substitutions": {"<id>": {"options": ["one string per option, same order"]}},
 "collections": {"<id>": {"title": "...", "description": "..."}},
 "badges": {"<id>": {"title": "...", "description": "..."}}}
```

Rules:
1. Read the English source from `content/` (ingredients/*.json, countries.json, cuisines.json, recipes/*.json,
   substitutions.json, collections.json, badges.json). Ids must exist; never invent ids.
2. `steps` and `tips` must have exactly as many items as the English recipe (the validator checks). Step objects
   in English have a `text` field: translate the text only. Keep numbers, temperatures and times as digits.
3. LANGNAME, everyday words a home cook uses, not formal or literary. Dish names: use the name people in that
   language actually say (often a transliteration: "Butter Chicken" -> "बटर चिकन"; Indian dishes keep their
   Indian name in the local script: "Aloo Gobi" -> "आलू गोभी"). Ingredient names: the common local word
   (cumin -> जीरा), put English/other common names in `aka` only when they help search.
4. Work in batches of about 25 recipes: write them with a small Python script (keep it in your scratch dir),
   merge into the part file, then run `python3 tools/content/build.py --validate`. Fix every error before the next
   batch. Save after every batch so progress is never lost.
5. Valid JSON, UTF-8, no comments. Do not translate ids, units or ingredient quantities (they are not in l10n).

Report when done: counts per section, validator output, anything you were unsure of.
