<p align="center">
  <img src="https://reseam.app/logo.svg" alt="Reseam logo" width="96">
</p>

<h1 align="center">legendsciber Reseam patches</h1>

Patches for [Reseam](https://reseam.app), ported from
[legendsciber/morphe-patches](https://github.com/legendsciber/morphe-patches).

## Patches

<!-- patches:start -->

### `com.maxgames.stickwarlegacy` 2026.1.3480

| Patch | What it does |
|---|---|
| Stick War: Legacy Free IAP | Every in-app purchase is granted instantly and free without Google Play billing: gem packs, chests, item packs, disable ads, the Infinity Fan Pack, starter packs and skin bundles are delivered through the game's own purchase grant path. |
| Stick War: Legacy Remove Google Play Requirement | Removes the mandatory PairIP startup, signature and Google Play license gates so Stick War: Legacy launches without Google Play services, while restoring its encrypted strings and reflected activity callbacks, and keeping the Unity player, asset packs and optional integrations intact. |

<!-- patches:end -->

## Stick War: Legacy

The two patches target **Stick War: Legacy `2026.1.3480` (version code `2026004480`)**, package
`com.maxgames.stickwarlegacy`.

- **Stick War: Legacy Remove Google Play Requirement** removes the mandatory PairIP startup,
  signature and Google Play license gates, repairs the three PairIP-hardened native libraries
  (`libunity.so`, `libil2cpp.so`, `libdiscord_partner_sdk.so`), restores the PairIP encrypted
  static strings and reflective lifecycle callbacks, and removes the Play licensing manifest
  entries.
- **Stick War: Legacy Free IAP** depends on the first patch and rewrites the `libil2cpp.so`
  purchase dispatch branch so every in-app purchase takes the game's instant-grant path without
  Google Play billing.

The native repair data and the PairIP string restoration table are stored directly in the
repository, so the build has no dependency on the Morphe repository or any other external patch
source. Everything the patches need is included in the signed `.reseam` bundle.

## Setup

- JDK 17.
- Android SDK, with `ANDROID_HOME` pointing at it.
- The `reseam` CLI, on `PATH` or at the path in `RESEAM_BIN`. Use the version that matches the
  plugin version in `settings.gradle.kts` (1.8.2).
- A signing key: `reseam bundle keygen --out ~/.reseam/bundle-signing.key`. Keep the key file
  private and out of the repository. Make a new key for each patch source.

## Build and test

```shell
./gradlew bundle
reseam bundle list build/reseam/legendsciber-patches.reseam
reseam patch StickWarLegacy.apk \
  --bundle build/reseam/legendsciber-patches.reseam \
  --trust <public key> \
  --enable "Stick War: Legacy Remove Google Play Requirement" \
  --enable "Stick War: Legacy Free IAP" \
  --output patched.apk
```

## Release

Everything is automatic on every push to `main` (and on manual `workflow_dispatch`):

1. `.github/scripts/release.mjs` reads the conventional commit types since the latest tag and
   chooses the next version: `feat` bumps minor, breaking changes (`!:` or
   `BREAKING CHANGE`) bump major, and every other commit bumps patch. The first release is
   `v0.1.0`.
2. It generates `CHANGELOG.md` and the release notes.
3. The workflow builds and signs the bundle, updates the patch list in `README.md`, commits both
   files with `[skip ci]`, and tags the release commit.
4. It pushes the commit and tag, then runs `reseam release patches` to publish the GitHub release
   with the signed `.reseam` bundle and `patches.json`.

The release commit is marked `[skip ci]`, so it does not trigger another release.

One-time setup:

1. Add the signing key as the repository secret `BUNDLE_SIGNING_KEY_B64`:
   `base64 -w0 ~/.reseam/bundle-signing.key`. The workflow fails with a clear error until this
   secret exists.
2. On Forgejo, set the repository variable `RUNNER` to a runner label with Java and Node.js.
   GitHub uses `ubuntu-latest`.

Share the source with (`legendsciber` is this bundle's author; change it if your repository lives
somewhere else):

```text
https://reseam.app/add/?url=https%3A%2F%2Fgithub.com%2Flegendsciber%2Freseam-patches
```

## Credits and license

Ported from [legendsciber/morphe-patches](https://github.com/legendsciber/morphe-patches), which
is licensed under GPL-3.0. This bundle follows the Reseam patch bundle template and is licensed
under AGPL-3.0-or-later; see `LICENSE`. The repository is self-contained and does not fetch
anything from the Morphe repository at build or run time.
