# Recipe Atlas — Master Plan

Offline-first Android recipe app. World cuisines, cook-with-what-you-have, cook mode,
planner + grocery list, diet/nutrition/cost, world-map passport game, personal cookbook,
auto-updating content packs, 13 UI languages. Free, no ads, no tracking, no AI at runtime.

## 1. Decisions (locked with user)

| Topic | Decision |
|---|---|
| Platform | Android, Kotlin + Jetpack Compose + Material 3 |
| Twists | A Pantry Mode, B Atlas Passport, C Cook Mode + Planner, D Diet + Nutrition |
| Images | Code-drawn dish art for every dish now; AI pictures later via update packs |
| Languages | 13 UI languages: en, hi, bn, mr, ta, te, gu, kn, ml, pa, es, fr, ar (RTL) |
| Money | Free, no ads, no analytics, no accounts |
| AI | Only at build time (content authoring/review). Zero AI calls in the app |
| Running cost | $0: content hosted as static files, built by GitHub Actions |

## 2. Architecture

```
content/ (JSON, human-edited, in git)
   └─ tools/content/build.py  (validate + compile, Python stdlib only)
        ├─ app/src/main/assets/content/core.json.gz   (bundled base pack, ships in APK)
        └─ packs/  manifest.json + <pack>-<ver>.zip   (update packs, served statically)

App
  first launch: import bundled core pack -> Room DB
  weekly (WorkManager) + manual: GET manifest.json -> newer pack? -> download zip
      -> size cap -> SHA-256 check -> safe unzip (no zip-slip) -> import in one DB transaction
  each content row carries packId; installing pack X vN replaces all rows of pack X
  user data (favorites, logs, plan, grocery, pantry, own recipes) lives in separate tables, never touched by imports
```

Single Gradle module `app`. Packages:
- `domain/` pure Kotlin, no Android: units, scaling, diet rules, nutrition, cost, pantry ranking,
  grocery merge, timer detection, badges, quiz generation. 100% JVM unit-tested.
- `data/content/` serializable pack models, importer, updater.
- `data/db/` Room entities, DAOs, FTS search.
- `data/prefs/` DataStore settings.
- `ui/` Compose screens: explore, search, recipe, cook, pantry, planner, grocery, passport, me, settings.
- `art/` procedural dish art (Canvas), world map renderer.

No DI framework: one `AppContainer` built in `Application`.

## 3. Content schema (v1)

`content/ingredients/*.json` — `[{id, name, category, aisle, tags[], allergens[], nutrition{per 100 g: kcal, protein, carbs, fat, fiber, sugar, sodium_mg}, gramsPer{piece,cup,tbsp,tsp,slice,sprig,handful}, price{INR,USD per kg}, staple}]`

Tags drive diet rules: `meat poultry fish seafood pork beef egg dairy honey gelatin alcohol root allium mushroom gluten grain vrat_ok`.

`content/recipes/<cuisine>.json` — `{cuisine, recipes:[{id, title, country, cuisine, course, description, servings, prepMin, cookMin, difficulty 1-3, spice 0-3, tags[], seasons[], ingredients:[{id, qty, unit, note?, optional?, group?}], steps:[{text, timerSec?}], tips[], story, art{vessel, colors[]}?}]}`

Units: `g kg ml l tsp tbsp cup piece pinch to_taste sprig slice handful`.

Other files: `countries.json`, `cuisines.json`, `substitutions.json`, `collections.json` (seasonal/festival),
`badges.json`, `l10n/<lang>.json` (translations, partial allowed, English fallback), `geo/world.json` (generated, Natural Earth public domain).

### Diet rules (computed in app, `domain/Diet.kt`)
- Vegetarian: no meat/poultry/fish/seafood/pork/beef/gelatin
- Eggetarian: vegetarian, egg allowed (badge "contains egg")
- Vegan: vegetarian + no egg/dairy/honey
- Jain: vegetarian + no egg/honey/root/allium/mushroom
- Vrat (fasting): every required ingredient tagged `vrat_ok`
- No pork/alcohol (labelled honestly, not "certified halal")
- Gluten-free, dairy-free, nut-free, egg-free
Optional ingredients are excluded from rule checks and flagged in UI.

## 4. Feature list

**Explore:** Dish of the day, seasonal/festival collections, cuisines by region, trending-by-season, search (full-text, all languages) + filters (diet, course, time, difficulty, spice, country).

**Recipe:** dish art/picture, story, servings scaler, metric/US units, ingredient checklist, nutrition per serving, cost per serving (INR/USD), allergens, diet badges, substitutions per ingredient, add to plan/grocery, favorite, share as text.

**Cook Mode:** one step per screen, big type, screen kept on, swipe/next, ingredients for this step, auto-detected timers ("10 minutes"), multiple named timers with system countdown notification + alarm, read aloud (Android TTS), mark cooked -> stamp + log.

**Pantry (A):** pick what you have (staples preselected), ranked "cook now" / "missing 1-2", leftover remix (must include X), substitution guide (300+).

**Planner (C):** week grid (breakfast/lunch/dinner/snack), servings per entry, -> grocery list merged by ingredient & unit, grouped by aisle, check-off, manual items, pantry-aware (skip what you have).

**Passport (B):** offline world map (tap country), stamps for cooked countries, badges, streaks, region progress, food quiz (dish -> country, ingredient -> dish), food-culture stories.

**Me (F):** favorites, history with rating/notes, own recipes (same editor fields), backup/restore to file (JSON via system file picker), settings (language, diet defaults, units, currency, theme, update over Wi-Fi only, TTS speed), updates screen (What's new, installed packs, check now), about/licenses/disclaimer.

## 5. Privacy & safety ("no leakages")
- Only network call: HTTPS GET to the configured pack host. Cleartext disabled. No analytics, no ads, no account.
- `INTERNET`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` (optional; fallback to inexact), `WAKE_LOCK` not needed.
- Pack download: size cap, SHA-256 verify, zip-slip guard, JSON strict parse, transactional import; failure leaves old content intact.
- `allowBackup` limited to user DB/prefs via data extraction rules; no content cache in backups.
- Nutrition/cost labelled approximate; allergen info "check labels".

## 6. Roles (agents)
Reverse-engineer -> Planner -> Coders (per module) -> Auditor (security/crash) -> Critic (UX/copy) -> Reality checker (build, tests, screenshots) -> Blender (integrate, commit, push).

## 7. Phases (see PROGRESS.md for live status)
0. Plan, scaffold, Gradle, CI
1. Content schema + build tool + seed content + importer + Explore/Search/Recipe (first installable APK)
2. Cook Mode (timers, TTS, scaling, units)
3. Pantry + substitutions + leftovers
4. Planner + grocery list
5. Diet filters, nutrition, cost, allergens
6. Passport: world map, stamps, badges, quiz, stories
7. Personal cookbook + backup/restore
8. Updater: manifest, packs, WorkManager, What's new
9. Languages: 13 UI locales + content translations
10. Content scale-up (target 1000+ recipes, 80+ cuisines)
11. Procedural dish art polish
12. AI pictures via image packs
13. Audit, critic, reality check, release build, docs
