# PROGRESS — Recipe Atlas

Resume file. Any new session: read `docs/PLAN.md`, then this file, then continue the first unchecked item.
Branch: `claude/tender-davinci-ox8jya`. Build: `./gradlew testDebugUnitTest assembleDebug` (needs Android SDK, see README).

## Environment notes
- Android SDK at `/opt/android-sdk` (platform 36, build-tools 36). Needs host `dl.google.com` (personal env "New2" allows it).
- Repo is private -> update packs need a public host. Open decision: public content repo vs make repo public. Until then `PACK_BASE_URL` points to raw.githubusercontent.com of this repo.

## Status
- [x] Phase 0a: plan written (docs/PLAN.md)
- [x] Phase 0b: Gradle scaffold builds (AGP 9.5.3, Kotlin 2.5.0, compileSdk 37.2), CI workflow
- [x] Phase 1: schema, build tool, importer, Explore/Search/Recipe (597 ingredients, 67 countries, 92 cuisines, 36 badges)
- [x] Phase 2: Cook Mode (TTS, timers w/ exact alarms, per-step ingredients, wide layout)
- [x] Phase 3: Pantry + substitutions screen (substitutions.json content still TODO)
- [x] Phase 4: Planner + grocery
- [x] Phase 5: Diet/nutrition/cost/allergens (domain + recipe screen)
- [x] Phase 6: Passport (offline Natural Earth map, stamps, badges, regions), Country, Quiz
- [~] Phase 7: backup/restore done; EditorScreen (own recipes) TODO
- [~] Phase 8: Updater code done (PackUpdater + WorkManager + UpdatesScreen). TODO: `build.py --pack` + packs/manifest.json, public host decision
- [~] Phase 9: language picker + locales_config done. TODO: translate strings.xml x12, recipe l10n (hi first)
- [~] Phase 10: recipe writers running (9 batches, files land in content/recipes/<cuisine>.json, extras in content/ingredients/extra_<batch>.json). TODO after: substitutions.json, collections.json, dedupe extras, bump pack version
- [ ] Phase 11: Dish art polish + onboarding
- [ ] Phase 12: AI image packs
- [ ] Phase 13: Audit, critic, reality check (Roborazzi screenshots), release

## Recipe batches (writer prompt: docs/RECIPE_WRITER_PROMPT.md, replace BATCH; scratch dir may differ)
north_india: punjabi 30, mughlai 15, awadhi 12, rajasthani 16, kashmiri 12, sindhi 10, indian-street 25
west_east_india: gujarati 20, maharashtrian 18, goan 10, parsi 8, bengali 18, odia 8, bihari 8, northeast-indian 10, indo-chinese 10
south_india: hyderabadi 14, andhra 14, tamil 24, chettinad 10, kerala 22, udupi 14
south_se_asia: pakistani 14, bangladeshi 10, sri-lankan 10, nepali 10, afghan 8, burmese 8, thai 18, vietnamese 14, cambodian 6
east_asia: sichuan 12, cantonese 12, northern-chinese 10, japanese 18, korean 16, taiwanese 8, indonesian 12, malaysian 10, singaporean 8, filipino 10
mideast_africa: lebanese 12, turkish 14, persian 12, syrian 6, iraqi 6, jordanian 5, yemeni 5, emirati 5, moroccan 12, egyptian 10, tunisian 6, ethiopian 8, nigerian 8, ghanaian 6, senegalese 5, kenyan 6, south-african 8
south_europe: italian 30, french 22, spanish 16, portuguese 10, greek 14
north_europe: german 12, british 12, irish 6, hungarian 7, polish 8, russian 9, ukrainian 7, georgian 8, nordic 10, dutch 6, belgian 6, austrian 7, swiss 6
americas_oceania: american 14, southern-us 8, cajun-creole 7, canadian 7, mexican 20, cuban 6, jamaican 7, peruvian 9, brazilian 10, argentine 7, colombian 6, chilean 5, venezuelan 5, australian 7, new-zealand 5, fijian 4

## Log
- 2026-12-13: plan locked (all twists A-D, both image types, 13 languages, free/no ads).
- 2026-12-13: scaffold builds. Gotchas: Maven Central 429 -> Google mirror first in settings; Compose BOM 2026.12 needs compileSdk 37.2 (`release(37){minorApiLevel=2}`).
- 2026-12-13: phases 1-6 screens done; ingredients 597; world map asset via tools/content/geo.py.
- 2026-12-14: settings/me/backup/updater done. CI was red: bundled pack never committed -> fixed. While writers run, build the asset from HEAD only (`git archive HEAD content tools` into scratch, build there) so CI --check matches committed content. Writers hit the account 5-hour limit with 9 in parallel: run max 3 at a time.
