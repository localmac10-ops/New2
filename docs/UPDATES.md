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

## Release dish pictures (image packs)

Every dish has drawn art built in. Real pictures arrive later as image packs, without an app update:

1. `python3 tools/content/image_pack.py prompts` writes `images/prompts.jsonl`, one text-to-image prompt per
   recipe (id, file name, prompt). Generate pictures with any image tool; save each as `<recipeId>.webp`,
   `.jpg` or `.png` in one folder.
2. `python3 tools/content/image_pack.py pack <folder> --id images-1 --version 1 --notes "Pictures for 200 dishes"`
   - checks every file name is a real recipe id, resizes to 960 px WebP, zips deterministically
   - writes `packs/images-1-v1.zip` and its `manifest.json` entry (`"kind": "images"`)
   - keep each pack under 48 MiB; split big sets into `images-2`, `images-3`, ...
3. Commit and push. To replace pictures, run again with a higher `--version`.

Phones unpack pictures into app storage (only `<id>.<webp|jpg|png>` names, 3 MiB each at most; anything else in
the zip is ignored). Pictures are keyed by recipe id, so they survive content updates. No picture = drawn art.

## Hosting

`PACK_BASE_URL` (in `app/build.gradle.kts`) must be a public HTTPS folder serving `packs/`.
This repository is private, so raw.githubusercontent.com links will not work for phones until either
the `packs/` folder is published somewhere public (a small public repo or GitHub Pages) or the repository
is made public. Until then everything still works offline with the bundled content.
