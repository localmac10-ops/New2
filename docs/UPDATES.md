# Shipping new content without an app update

The app checks `PACK_BASE_URL/manifest.json` (weekly, and from Me → Updates). It downloads a pack only if its
version is higher than the installed one, the file name has no path parts, the size matches and the SHA-256
matches. Import happens in one database transaction, so a bad pack never half-installs. Favorites, history,
plans and own recipes are never touched.

## Release new recipes

1. Add or edit JSON under `content/` (see `docs/CONTENT_GUIDE.md`).
2. Bump `version` in `content/pack.json` and write a one-line `notes` ("12 new Thai dishes").
3. `python3 tools/content/build.py --publish`
   - updates the bundled pack in the APK (`app/src/main/assets/content/core.pack`)
   - writes `packs/core-v<N>.pack` and `packs/manifest.json`
4. Commit and push. Phones pick it up on their next weekly check.

`minApp` in `content/pack.json` (optional) keeps a pack away from app versions too old to read it.

## Hosting

`PACK_BASE_URL` (in `app/build.gradle.kts`) must be a public HTTPS folder serving `packs/`.
This repository is private, so raw.githubusercontent.com links will not work for phones until either
the `packs/` folder is published somewhere public (a small public repo or GitHub Pages) or the repository
is made public. Until then everything still works offline with the bundled content.
