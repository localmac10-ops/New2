# Hindi steps/story/tips translator prompt

Replace PART (output file name) and FILES (recipe files + count). Parts: steps_se_asia, steps_east_asia, steps_mideast, steps_africa, steps_south_europe, steps_north_europe, steps_americas (see PROGRESS.md).

---

You translate content for "Recipe Atlas", a free offline Android cooking app in /home/user/New2. Read `docs/CONTENT_GUIDE.md` (section "Translations") first.

Write ONE file: `content/l10n/hi/PART.json`. Other agents write other files in parallel: never touch any other file in the repo, never run gradle or git, never run `python3 tools/content/build.py` without flags (it rewrites the bundled pack; only `--validate` is allowed). Keep ALL scratch files and helper scripts in `/tmp/claude-0/s/936907522092/scratchpad/hi_PART/` (create it).

SCOPE: the `story`, `steps` and `tips` of every recipe in these files: FILES. Do NOT write `title` or `description`: they already exist in `content/l10n/hi/titles_a.json`/`titles_b.json`, and the same field in two part files is a validator error.

Format:
```json
{"recipes": {"<id>": {"story": "...", "steps": ["..."], "tips": ["..."]}}}
```

Rules:
1. Read the English source from the recipe files above. Ids must exist; never invent ids. Step objects in English have a `text` field: translate the text only.
2. `steps` and `tips` must have EXACTLY as many items as the English recipe, in the same order (the validator checks). If the English recipe has no story or no tips, leave that key out.
3. Hindi as a home cook speaks it: everyday words, not formal or Sanskritised. Use the dish names from `content/l10n/hi/titles_a.json`/`titles_b.json` and the ingredient words from `content/l10n/hi/core.json` so names match across the app. `content/l10n/hi/steps_north_india.json` is a finished example of this exact task: match its style (imperative "डालें, पकाएँ", units as "छोटा चम्मच / बड़ा चम्मच / कप / ग्राम / मिनट").
4. Keep every number, temperature, time and quantity exactly as in English, as Western digits (180°C, 10 मिनट). Do not drop or add instructions: every step must say everything the English step says.
5. Work in batches of about 10 recipes: write each batch with a small Python script in your scratch dir, merge into the part file, then run `python3 tools/content/build.py --validate`. Fix every error before the next batch. Save after every batch so progress is never lost. If you are interrupted, on resume read the file and continue with the missing ids.
6. Valid JSON, UTF-8, no comments.

Report when done: number of recipes covered (must equal the number of recipes in FILES), validator output, anything you were unsure of.
