# Recipe Atlas

Cook the world from your kitchen. A free Android cookbook with no ads, no sign-up and no tracking. It works fully offline.

| | |
|---|---|
| **Explore** | Home-style dishes from cuisines across the world, grouped by country, dish of the day, festival and season collections |
| **13 languages** | English, Hindi, Bengali, Marathi, Tamil, Telugu, Gujarati, Kannada, Malayalam, Punjabi, Spanish, French, Arabic (right-to-left). Pick one in Settings. Every recipe title and description is in all 13; Hindi, Bengali, Marathi, Tamil, Telugu and Gujarati also have the story, steps and tips for every recipe. Steps, stories and tips in the other 6 languages show in English |
| **Pantry mode** | Tick what you have and see what you can cook, with substitutes for what is missing |
| **Cook mode** | Big step-by-step screen that keeps the phone awake, reads steps aloud, detects timers and runs several at once |
| **Planner + grocery** | Plan the week, then build one merged shopping list sorted by aisle and share it |
| **Diet + nutrition** | Vegetarian, vegan, Jain, vrat, gluten-free and more, worked out from the ingredients. Nutrition and cost per serving are estimates |
| **Atlas Passport** | A world map that fills in as you cook, plus stamps, badges, streaks and a food quiz |
| **Your recipes** | Write down family recipes, then back up and restore everything to a file |
| **New content** | New cuisines, recipes and dish pictures arrive as packs without an app update ([docs/UPDATES.md](docs/UPDATES.md)). Every dish has drawn art until its picture arrives |

Screenshots: [docs/screenshots](docs/screenshots).

## Install on your phone (no coding needed)

1. Open the repository on GitHub, go to **Actions**, open the latest green **Android CI** run.
2. Download the **recipe-atlas-debug-apk** artifact (a zip), unzip it, and copy `app-debug.apk` to your phone.
3. Open it on the phone and allow "install unknown apps" when asked.

## Build it yourself

Needs JDK 17+ and the Android SDK (platform 37.2, build-tools 37).

```
./gradlew testDebugUnitTest assembleDebug        # tests + app/build/outputs/apk/debug/app-debug.apk
python3 tools/content/build.py --validate --stats # check recipe content
python3 tools/content/build.py                     # rebuild the bundled content pack after editing content/
```

`ScreenTourTest` boots the real app inside Robolectric and saves screenshots of every main screen to
`app/build/screens/`. CI uploads them as the `screen-tour` artifact.

## Project map

| Path | What |
|---|---|
| `app/src/main/java/com/recipeatlas/domain` | Pure logic: units, diet rules, timers, pantry matching, grocery merge, passport, search |
| `app/src/main/java/com/recipeatlas/data` | Room database, content pack import, updater, backup, settings |
| `app/src/main/java/com/recipeatlas/ui` | Jetpack Compose screens |
| `content/` | All recipe content as JSON (guide: `docs/CONTENT_GUIDE.md`) |
| `tools/content/` | Content validator/compiler and world-map builder |
| `docs/PLAN.md`, `PROGRESS.md` | Plan and build log |

## Privacy

No analytics, ads or accounts. The only network request is the optional HTTPS check for new content packs, which sends nothing about you. Your data stays on the phone and in backup files you create.

World map outlines: [Natural Earth](https://www.naturalearthdata.com/) (public domain). All recipe text is written for this project.
