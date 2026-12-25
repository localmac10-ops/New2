# Release checklist

Done in the repo already: R8 build type, signing hook, unit/Robolectric tests, lint, content validation, local crash log.

Needs the owner:
1. **Keystore.** `keytool -genkeypair -v -keystore recipeatlas.jks -alias recipeatlas -keyalg RSA -keysize 2048 -validity 10000`. Back it up; losing it means no updates. Create `keystore.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
2. **Real-device pass on the release build** (`./gradlew assembleRelease`): R8 shrinking cannot be proven by unit tests. Tap through Explore, search, a recipe, cook mode with a timer, pantry, planner, passport, backup/restore, language switch (Hindi, Arabic), update check.
3. **Target SDK.** targetSdk is 36; Play wants the current level when you publish. Raise it only after the device pass above.
4. **Public hosts.** The repo must be public (or the files moved) for `raw.githubusercontent.com/.../packs/` updates and the issue-report link to work for users. Publish `docs/PRIVACY.md` at a public URL; Play requires one.
5. **Translations.** Get a native-speaker review of at least Hindi, Spanish, French, Arabic before listing those languages.
6. **Dish photos.** Not planned for now; dishes use drawn art. `tools/content/image_pack.py` stays available if that changes.
7. Bump `versionCode`/`versionName`, run the full verification command, upload the `.aab` (`./gradlew bundleRelease`).
