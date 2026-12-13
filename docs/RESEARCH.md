# Competitor reverse-engineering (Dec 2026)

Directional evidence from store listings, review aggregators, blogs.

## Lessons -> our response
| Competitor pain | Recipe Atlas answer |
|---|---|
| Ads / paywalled cook mode, nutrition, saving (Allrecipes, Samsung Food, BigOven, Crouton) | Free, no ads, nothing locked |
| Lost recipes after shutdown/sync (Yummly closed 2024-12) | Local-first, one-tap JSON backup/restore |
| Needs internet (Allrecipes) | Full catalogue bundled; updates optional |
| Scaling gives "1.4999 cups", "1.5 eggs" | Fraction formatter, whole-unit rounding for countable items, servings & units separate |
| Wrong grocery categories, list resets, no archive (BigOven, Mealime) | Aisle from ingredient DB, list independent of plan edits, archive, share as text |
| Pantry duplicates / assumed items (SuperCook) | Strict matching against user's pantry, dedup, substitution hints |
| No Jain / vrat / eggless stacking | Stackable diet filters with documented rules |
| Wrong nutrition (serving=1 bugs) | Per-serving with servings shown, assumptions listed |
| Screen sleeps in cook mode | Keep screen on, no audio focus grab except TTS (transient, ducking) |
| No Indian-language UI / bilingual ingredients | 13 UI languages; ingredient synonyms (jeera = cumin) in search & pantry |

## UX details adopted
1. Keep screen on in cook mode.
2. Auto-detect durations in step text (EN + Devanagari digits) -> tap to start timer.
3. Multiple named timers, heads-up bar, alarm-usage sound (rings in DND per user setting of alarm stream).
4. Ingredients-for-this-step shown on each step.
5. Ingredient + step checkboxes persist during session.
6. Read-aloud via on-device TTS.
7. Landscape split view (ingredients | step).
8. Fraction output, Indian measure hints (katori ≈ 150 ml).
9. Grocery: aisle groups, unit merge, staples, share/print text, survives plan edits.
10. Archive of past grocery lists.
11. Pantry ranked by missing count, substitutions suggested.
12. Nutrition shows servings + assumptions.
13. Backup/export of cookbook.
14. Stackable diet filters with definitions.
15. No upsell screens anywhere.

## Gaps we fill
Offline catalogue + auto-updating packs; combined Indian diets + nutrition + planner + pantry; multilingual incl. Telugu etc.; INR cost per serving; passport gamification.

Sources: thespoon.tech (Yummly), justuseapp.com reviews (Tasty, Mealime, Kitchen Stories, BigOven, Cookpad, Plant Jammer, NYT), macstories.net (Crouton, Pestle), plantoeat.com blog, androidauthority.com (Samsung Food), apps.apple.com listings (Paprika, SuperCook, Archana's Kitchen, Vrat), screensdesign.com (scaling UX), community.anovaculinary.com (offline).
