# Releasing Nemi

## Choose the version and source

Set the version code to one more than the latest published code, regardless
of the source branch. Set the version name and code in
[`app/build.gradle.kts`](../app/build.gradle.kts).

- **Major and minor releases.** Update the version through a PR into
  `develop`, then merge `develop` into `main`. Tag the reviewed release commit
  on `main`.
- **Patch releases.** Patch only the latest published release line. For
  example, once `0.2.0` ships, publish fixes as `0.2.1`. Android treats the
  higher version code as newer. Branch from `main` for the first patch on
  that line. For further patches, branch from the previous patch tag. Bump
  the patch version, assign the next version code, and merge the fixes into
  the patch branch. Tag and release directly from that branch. After release,
  squash-merge it into `develop`, preserving any newer version name and the
  higher version code, then delete the patch branch.

Create an annotated local tag named after the version, such as `0.2.0`, on
the reviewed release commit. Build from a clean checkout of the tag. Push the
tag after verifying the release artifact.

## Prepare release notes

In the version bump PR, move the entries shipping in this release from
[`CHANGELOG.md`](../CHANGELOG.md)'s `Unreleased` section into a new section
headed `## <version> — YYYY-MM-DD`. Keep `Unreleased` at the top for future
changes.

For a patch release, use the changelog on the patch branch and include only
what ships from that branch. When bringing the patch back into `develop`,
preserve its versioned section and any unrelated `Unreleased` entries.

Copy the version's entries into the GitHub Release description. Use those
same entries as the basis for the release announcement.

## Build and sign locally

Use the same release signing key for each release. Keep it in a
password-protected PKCS#12 keystore (`.p12`) outside the checkout.

The signing script uses the Android SDK and Build Tools selected by Gradle.

From the tagged checkout, run the signing script and enter passwords at its prompts.
Replace `KEYSTORE_FILE` with the path to your `.p12` file. Quote the path if
it contains spaces or shell metacharacters.

```sh
./scripts/sign-release.sh --keystore KEYSTORE_FILE --alias release
```

The alias is optional for a single-key keystore. Use `--output PATH` to
choose the signed APK destination. The default is `app/build/outputs/apk/release/app-release.apk`.
The script preserves the unsigned Gradle output, verifies the signature, and
prints the signer fingerprint and signed file size.

Check the signer SHA-256 fingerprint against the trusted fingerprint for the
previous release. Inspect the APK for the expected version, package
`dev.sjaramillo.nemi`, launcher, and Health Connect privacy alias. Test Steps
permission, live sync, and CSV export and restore on a physical phone in the
Owner profile, following [AGENTS.md](../AGENTS.md). If the maintainer wants to
keep receiving updates through F-Droid, record the device test as pending and
run it after updating through F-Droid.

## Publish by distribution channel

### F-Droid

In the version bump PR, add a user-facing summary of up to 500 characters
to [`fastlane/metadata/android/en-US/changelogs/`](../fastlane/metadata/android/en-US/changelogs).
Name it after the Android `versionCode`, such as `2.txt` for version code 2.
Keep the existing files for older versions. Before tagging, make sure the
release commit includes the new changelog and any listing changes. F-Droid
reads the descriptions, screenshots, and What’s New text from the release
source. See the [F-Droid metadata guide](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/).

Run [`scripts/verify-release.sh`](../scripts/verify-release.sh) before pushing
the tag. Make `apksigcopier` and `sha256sum` available on `PATH`, and set
`ANDROID_HOME` for the temporary checkout. Use the fingerprint in
`AllowedAPKSigningKeys` from the F-Droid recipe as `EXPECTED_CERT_SHA256`.
The script rebuilds the local tag in a fresh checkout with Gradle's build
cache disabled, checks the APK's package, version, and signing certificate,
compares it with the independent build, and prints its SHA-256 checksum.

For a release tag that predates the verifier, such as `0.2.0`, run the script
from a newer Nemi checkout that has both the script and the local release tag.
Pass the signed APK’s absolute path. The verifier uses the tag as the build
source.

```sh
cd /path/to/nemi-tooling-checkout
ANDROID_HOME=/path/to/android-sdk ./scripts/verify-release.sh 0.2.0 \
  /path/to/signed/app-release.apk \
  EXPECTED_CERT_SHA256
```

Push the verified tag and publish the signed APK as `Nemi-<version>.apk` on
its GitHub Release. When using `gh release create`, pass `--verify-tag` to
require the tag you pushed. Download the public asset and check that its
SHA-256 matches the verifier's output. The
[current F-Droid recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/dev.sjaramillo.nemi.yml)
automatically detects numeric `X.Y.Z` tags and uses that asset to verify its
own build against the upstream signed APK. See the
[F-Droid reproducible builds guide](https://f-droid.org/docs/Reproducible_Builds/).

If the [public listing](https://f-droid.org/packages/dev.sjaramillo.nemi/)
still shows the previous version, compare the GitHub publication time with
F-Droid's latest [build](https://f-droid.org/repo/status/build.json) and
[index update](https://f-droid.org/repo/status/update.json). After F-Droid
publishes the version, verify the version, descriptions, screenshots, and
What’s New entry before closing the release issue.
