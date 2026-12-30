<p align="center">
  <img src="https://reseam.app/logo.svg" alt="Reseam logo" width="96">
</p>

<h1 align="center">legendsciber Reseam Patches</h1>

<p align="center">
  A community patch bundle for <a href="https://reseam.app">Reseam Manager</a>.
</p>

## About

This repository is a self-contained [Reseam patch bundle](https://reseam.app/docs/authoring/bundles/).
Every release is built, signed, documented, and published automatically from `main`.

The patch sources, extension code, and native repair assets needed by the patches all live in this
repository. The bundle does not fetch patch code or data from external patch repositories at
build or run time.

## Patches

<!-- patches:start -->

### `com.maxgames.stickwarlegacy` 2026.1.3480

| Patch | What it does |
|---|---|
| Stick War: Legacy Free IAP | Every in-app purchase is granted instantly and free without Google Play billing: gem packs, chests, item packs, disable ads, the Infinity Fan Pack, starter packs and skin bundles are delivered through the game's own purchase grant path. |
| Stick War: Legacy Remove Google Play Requirement | Removes the mandatory PairIP startup, signature and Google Play license gates so Stick War: Legacy launches without Google Play services, while restoring its encrypted strings and reflected activity callbacks, and keeping the Unity player, asset packs and optional integrations intact. |

<!-- patches:end -->

## Add to Reseam Manager

Open this link to review the source, its apps, and its signing key, then add it to Reseam Manager:

**https://reseam.app/add/?url=https%3A%2F%2Fgithub.com%2Flegendsciber%2Freseam-patches**

Reseam Manager keeps the source up to date from the latest release automatically. Users approve
the signing key once when adding the source.

## Repository layout

```text
manifest.toml                  bundle name, author, description, and license
settings.gradle.kts            Reseam Gradle plugin version
apps/<app>/patch/              patches for one app, plus their translated strings
apps/<app>/extensions/<name>/  code injected into that app when a patch needs it
shared/                        code or patches shared by more than one app
resources/                     files patches copy into apps
.github/workflows/release.yml  automatic build, release, and metadata workflow
.github/scripts/               release and README helpers
CHANGELOG.md                   generated release history
```

The `app.reseam.workspace` Gradle plugin discovers every module from this layout. Each app folder
can contain its own patch module, one or more extension modules, and optional settings modules.

## Setup

- JDK 17.
- Android SDK, with `ANDROID_HOME` pointing at it.
- The `reseam` CLI, on `PATH` or at the path in `RESEAM_BIN`. Use the version that matches the
  plugin version in `settings.gradle.kts` (`1.8.2`).
- A signing key: `reseam bundle keygen --out ~/.reseam/bundle-signing.key`.
  Keep the private key out of the repository and back it up. Use a separate key for each patch
  source.

## Build and test

Build the signed bundle:

```shell
./gradlew bundle
```

The output is written to `build/reseam/<bundle-name>.reseam`. Inspect it, then patch an APK with
one or more enabled patches:

```shell
reseam bundle list build/reseam/*.reseam
reseam patch app.apk \
  --bundle build/reseam/*.reseam \
  --trust <public key> \
  --enable "<patch name>" \
  --output patched.apk
```

The bundle name is set in `manifest.toml`. For split apps, include the base APK and its split APKs
when patching. Patches for a specific app are selected by default; universal patches start off
and can be enabled explicitly.

## Adding a patch

1. Add or open `apps/<app>/patch/` for the target app.
2. Add a public top-level `patch(...)` value in Kotlin and list its strings in
   `src/main/strings/values/strings.xml`.
3. Add extension code under `apps/<app>/extensions/<name>/` if the patch needs Kotlin or Java that
   runs inside the app.
4. Run `./gradlew bundle` locally to verify the change.

The release workflow updates the patch table above and `CHANGELOG.md` automatically after each
release.

## Release automation

Every push to `main` (and manual `workflow_dispatch`) runs the release workflow:

1. `.github/scripts/release.mjs` reads the conventional commit types since the latest tag and
   chooses the next version: `feat` bumps minor, breaking changes (`!:` or `BREAKING CHANGE`)
   bump major, and every other commit bumps patch. The first release is `v0.1.0`.
2. It generates `CHANGELOG.md` and the release notes.
3. The workflow builds and signs the bundle, updates the patch list in `README.md`, commits both
   files with `[skip ci]`, and tags the release commit.
4. It pushes the commit and tag, then runs `reseam release patches` to publish the GitHub release
   with the signed `.reseam` bundle and `patches.json`.

The release commit is marked `[skip ci]`, so it does not trigger another release.

One-time setup for a new repository:

1. Add the signing key as the repository secret `BUNDLE_SIGNING_KEY_B64`:
   `base64 -w0 ~/.reseam/bundle-signing.key`. The workflow reports a clear error until this secret
   exists.
2. On Forgejo, set the repository variable `RUNNER` to a runner label with Java and Node.js.
   GitHub uses `ubuntu-latest`.

## Credits and license

The current patches were originally ported from
[legendsciber/morphe-patches](https://github.com/legendsciber/morphe-patches), which is licensed
under GPL-3.0. This bundle follows the Reseam patch bundle template and is licensed under
AGPL-3.0-or-later; see `LICENSE`.
