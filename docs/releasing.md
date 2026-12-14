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

Use the version name as the tag, such as `0.2.0`. Build from a clean checkout
of the tagged commit.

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

Use the same RSA-3072 signing key for each release. Keep it in a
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

Check the signer SHA-256
fingerprint against your backed-up release key and inspect the APK for the
expected version, package `dev.sjaramillo.nemi`, launcher, and Health Connect
privacy alias. Test Steps
permission, live sync, and CSV export and restore on a physical phone in the
Owner profile, following [AGENTS.md](../AGENTS.md).

## Publish by distribution channel

### F-Droid

In the version bump PR, add a user-facing summary of up to 500 characters
to [`fastlane/metadata/android/en-US/changelogs/`](../fastlane/metadata/android/en-US/changelogs).
Name it after the Android `versionCode`, such as `2.txt` for version code 2.
Keep the existing files for older versions. Before tagging, make sure the
release commit includes the new changelog and any listing changes. F-Droid
reads the descriptions, screenshots, and What’s New text from the release
source. See the [F-Droid metadata guide](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/).

Independently build the same tag with `./gradlew :app:assembleRelease` from a
clean checkout. Use the F-Droid build recipe for this
rebuild. From the signed build's checkout, compare the APKs using the path to
the independent checkout as `unsigned_checkout`.

```sh
unsigned_checkout=/path/to/unsigned-checkout
apksigcopier compare --unsigned \
  app/build/outputs/apk/release/app-release.apk \
  "$unsigned_checkout/app/build/outputs/apk/release/app-release-unsigned.apk"
```

Publish the verified signed APK as `Nemi-<version>.apk` on the GitHub Release
for the tag. The [current F-Droid recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/dev.sjaramillo.nemi.yml)
automatically detects numeric `X.Y.Z` tags and uses that asset to verify its
own build against the upstream signed APK. The release must use the signing
certificate configured in `AllowedAPKSigningKeys`. See the
[F-Droid reproducible builds guide](https://f-droid.org/docs/Reproducible_Builds/).

After F-Droid publishes the version, verify the version, descriptions,
screenshots, and What’s New entry in the [public listing](https://f-droid.org/packages/dev.sjaramillo.nemi/).
