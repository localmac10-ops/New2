# PROGRESS — Recipe Atlas

Resume file. Any new session: read `docs/PLAN.md`, then this file, then continue the first unchecked item.
Branch: `claude/tender-davinci-ox8jya`. Build: `./gradlew testDebugUnitTest assembleDebug` (needs Android SDK, see README).

## Environment notes
- Android SDK at `/opt/android-sdk` (platform 36, build-tools 36). Needs host `dl.google.com` (personal env "New2" allows it).
- Repo is private -> update packs need a public host. Open decision: public content repo vs make repo public. Until then `PACK_BASE_URL` points to raw.githubusercontent.com of this repo.

## Status
- [x] Phase 0a: plan written (docs/PLAN.md)
- [x] Phase 0b: Gradle scaffold builds (AGP 9.5.3, Kotlin 2.5.0, compileSdk 37.2), CI workflow
- [ ] Phase 1: schema, build tool, seed content, importer, Explore/Search/Recipe
- [ ] Phase 2: Cook Mode
- [ ] Phase 3: Pantry + substitutions + leftovers
- [ ] Phase 4: Planner + grocery
- [ ] Phase 5: Diet/nutrition/cost/allergens
- [ ] Phase 6: Passport
- [ ] Phase 7: Cookbook + backup
- [ ] Phase 8: Updater
- [ ] Phase 9: Languages
- [ ] Phase 10: Content scale-up
- [ ] Phase 11: Dish art polish
- [ ] Phase 12: AI image packs
- [ ] Phase 13: Audit, critic, reality check, release

## Log
- 2026-12-13: plan locked (all twists A-D, both image types, 13 languages, free/no ads).
- 2026-12-13: scaffold builds. Gotchas: Maven Central 429 -> Google mirror first in settings; Compose BOM 2026.12 needs compileSdk 37.2 (`release(37){minorApiLevel=2}`).
