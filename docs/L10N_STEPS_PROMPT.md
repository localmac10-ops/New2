# Steps/story/tips translator prompt (any language)

Fill LANG (e.g. `bn`), LANGNAME, PART (e.g. `steps_south_india`) and STYLE (see the table below). The recipe ids of a part are the keys of `content/l10n/hi/PART.json` (Hindi is finished for all 10 parts: north_india, south_india, west_east_india, se_asia, east_asia, mideast, africa, south_europe, north_europe, americas).

Style lines used so far:
- bn: everyday spoken-standard Bengali (চলিত), imperative "দিন, মেশান, ভাজুন, ফোটান"; units "চা চামচ / টেবিল চামচ / কাপ / গ্রাম / মিনিট".
- ta: plain written Tamil a home cook would use, imperative "சேர்க்கவும், கிளறவும், வதக்கவும்"; units "தேக்கரண்டி / மேசைக்கரண்டி / கப் / கிராம் / நிமிடம்".
- te: everyday Telugu, imperative "వేయండి, కలపండి, వేయించండి"; units "టీస్పూన్ / టేబుల్‌స్పూన్ / కప్పు / గ్రాములు / నిమిషాలు".

---

You translate content for "Recipe Atlas", a free offline Android cooking app in /home/user/New2. Read `docs/CONTENT_GUIDE.md` (section "Translations") first.

Write ONE file: `content/l10n/LANG/PART.json`. Other agents write other files in parallel: never touch any other file in the repo, never run gradle or git, never run `python3 tools/content/build.py` without flags (it rewrites the bundled pack; only `--validate` is allowed). Keep ALL scratch files and helper scripts in `/tmp/claude-0/s/936907522092/scratchpad/LANG_PART/` (create it).

SCOPE: the `story`, `steps` and `tips` of every recipe whose id is a key of `content/l10n/hi/PART.json` (read that file only for the id list and, if useful, to see what a finished translation looks like; translate from the English source, not from Hindi). Do NOT write `title` or `description`: they already exist in `content/l10n/LANG/titles.json`, and the same field in two part files is a validator error.

Format:
```json
{"recipes": {"<id>": {"story": "...", "steps": ["..."], "tips": ["..."]}}}
```

Rules:
1. Find each recipe's English source in `content/recipes/*.json` (search by id). Never invent ids. Step objects in English have a `text` field: translate the text only.
2. `steps` and `tips` must have EXACTLY as many items as the English recipe, in the same order (the validator checks). If the English recipe has no story or no tips, leave that key out. The hi file shows which recipes have which.
3. LANGNAME as a home cook speaks it, not formal or bookish. STYLE. Use the dish names from `content/l10n/LANG/titles.json` and the ingredient words from `content/l10n/LANG/core.json` so names match across the app.
4. Keep every number, temperature, time and quantity exactly as in English, as Western digits (180°C, 10 minutes written in LANGNAME). Do not drop or add instructions: every step must say everything the English step says.
5. Work in batches of about 10 recipes: write each batch with a small Python script in your scratch dir, merge into the part file, then run `python3 tools/content/build.py --validate`. Fix every error before the next batch. Save after every batch so progress is never lost. If you are interrupted, on resume read the file and continue with the missing ids.
6. Valid JSON, UTF-8, no comments.

Report when done: number of recipes covered (must equal the number of keys in the hi part file), validator output, anything you were unsure of.
