# Figurr 1.0.0 — validation

This is the first public version. Earlier version numbers in
[the development history](docs/DEVELOPMENT-HISTORY.md) identify private builds,
not public releases. `versionName` is `1.0.0` and `versionCode` is `18`.
The public application ID is `com.danifaust.figurr`, with provider authority
`com.danifaust.figurr.stickers`. This is a separate installation from the
earlier private prototype; its packs must be exported/imported to transfer
them. Prior device/test results below describe the identifiers used then.

## Release preparation

The repository contains the Android application, local media encoder integration,
tests, synthetic examples, documentation, translations and original Figurr brand
assets. Codec source archives are obtained during the first build, as described
below. The Figurr license follows Rapid Gym's
noncommercial, free-distribution terms, with an English original and a
Portuguese translation. Third-party licenses remain intact and are also
included in the app's license screen.

The public-version changes are the version metadata, license/notices screen,
and repository documentation/ignore rules. Media conversion and account
integration behavior are unchanged from the last tested private build.

## Previously executed functional validation

On 14 December 2026, the preceding private build passed:

- 53 Node tests and 16 JUnit tests, without skipped tests.
- 40 instrumented tests on an Android 16 arm64 device in 42.739 seconds.
- 40 instrumented tests on an Android API 30 x86_64 emulator in 24.848 seconds.
- Android build and lint, with zero errors and the known warning about
  JavaScript being enabled for the app's local WebView interface.

These tests cover pack imports/provider boundaries, WebP/Opus conversion,
trimming, selective media reuse, preview synchronization, deletion/rename
behavior, safe areas, notices, and persistence/reloading of the three languages.
The user previously confirmed animation and sound working through the official
WhatsApp Android integration. WhatsApp Business has not been validated end to
end. No WhatsApp messages are sent by the automated tests.

## Checks executed for 1.0.0

On 14 December 2026, `assembleDebug`, `assembleDebugAndroidTest`,
`testDebugUnitTest`, and `lintDebug` completed successfully. All 16 JUnit and
53 Node tests passed; lint had zero errors and the same WebView warning.
APK inspection confirmed version `1.0.0`, code `18`, target API `35`, and only
the optional `RECORD_AUDIO` permission. APK Signature Scheme v2 verification
and ZIP alignment for 16 KB pages passed. This is a development-signed APK;
it is not the signed release bundle required for Play publication.

The first-commit audit covered 978 files, including bundled dependency source,
four synthetic import ZIPs, and the executable Gradle wrapper. No credential,
private machine/device reference, unexpected video, or generated/private file
was found in the staged content. Store-listing texts for all three languages
passed their field-length limits. Original third-party license formatting was
preserved, including its whitespace.

English and Portuguese Figurr license texts were copied from Rapid Gym with
only the product name replaced. The existing year, copyright holder and terms
were retained; the native-library and font licenses were not relicensed.

The new metadata/license build was not installed on the user's phone and the
instrumented suite was not repeated for it. Earlier device results above are
not represented as a new device run. The installed private build remains intact.

## Native vendor cleanup

On 14 December 2026, 246 unused upstream distribution files were removed
(30,532,090 bytes): examples, upstream tests, tools, alternative build systems,
bindings and unused Opus neural models. The codec implementations, required
headers/build metadata, supported CPU optimizations and legal notices remain.
The retained upstream sources were not edited; optional tools/neural features
are explicitly disabled in the app's CMake configuration, as in the prior build.
Dependency handling is now described in the [native build guide](cmake/README.md).

Validation after removal:

- A fresh CMake directory and Gradle `clean` rebuilt the app and test APKs
  offline for both `arm64-v8a` and `x86_64`; all 80 Gradle tasks executed.
- All 53 Node and 16 JUnit tests passed, without skipped tests.
- All 40 Android instrumented tests passed on the API 30 x86_64 emulator in
  24.898 seconds, including native animation/Opus, video/audio conversion,
  trimming, imports, preview behavior, persistence, languages and layout.
- Lint had zero errors and the same `SetJavaScriptEnabled` warning.
- Both packaged `libsticker_media.so` binaries are byte-for-byte identical
  (SHA-256) to the binaries built before this cleanup. No app runtime source,
  UI asset, codec version or public feature was changed.

No new physical-device installation or WhatsApp send was performed for this
source cleanup. These removals reduce the current source tree/archive;
the deleted files remain in earlier Git commits.

## Build-time native dependencies

The remaining 575 upstream source files and the old subset note were removed
from Git. Both Android and Windows host configurations now use the same CMake
dependency module. Versions, HTTPS archive URLs and SHA-256 hashes are pinned
in `DEPENDENCY-SOURCES.json`; downloaded sources stay in the ignored shared
`.native-deps/` cache. Five original license/author/patent files remain under
`third-party/`, and full license texts remain in the app.

On 14 December 2026:

- Before migration, all 575 retained upstream files were verified byte-for-byte
  against the original checksum-verified archives.
- A first configuration downloaded both official archives with TLS verification
  enabled and verified their SHA-256 hashes, then built the Android app/test APKs.
- A second build used a fresh CMake directory, Gradle `clean --offline` and
  restricted network access. All 80 tasks ran successfully, including both
  Android ABIs, JUnit and lint, using the shared dependency cache.
- The Windows host native library also configured and built from that cache.
- All 53 Node tests, 16 JUnit tests and 40 Android instrumented tests passed,
  with no skipped tests. The API 30 emulator suite took 25.26 seconds.
- Lint had zero errors and the existing WebView JavaScript warning.
- Downloaded archive hashes and the full license texts included in the app
  were checked again after the builds.

The first build now needs internet; cached builds and the installed app do not
download dependencies. Gradle's `--offline` flag alone does not prevent a first
CMake download. See [native build/cache instructions](cmake/README.md).
No physical-device installation or WhatsApp send was repeated for this build
configuration change. Existing Git history still contains the former sources.

## Public Android package identity

The final public package is `com.danifaust.figurr`; the Java namespace/source
directories, manifest, test packages, JNI exports, provider authority and store
instructions were updated together. The provider is
`com.danifaust.figurr.stickers`. Version remains `1.0.0` / internal code `18`.
Earlier private-package data is not migrated automatically: export packs from
the old installation and import them into the public app before removing it.

Validation on 14 December 2026:

- Offline clean build for both Android ABIs, app/test APKs, JUnit and lint
  passed; all 80 Gradle tasks executed in 35 seconds.
- All 53 Node tests and 16 JUnit tests passed, without skipped tests.
- All 41 instrumented tests passed under `com.danifaust.figurr` on the API 30
  emulator in 24.947 seconds. The new regression checks the installed package,
  registered provider class/authority, exported state and WhatsApp read permission.
- The Windows JNI smoke test passed with the renamed Java classes and native
  exports: animated WebP, alpha/decode, three Opus bitrates and audio size bounds.
- APK metadata confirmed package `com.danifaust.figurr`, launch activity
  `com.danifaust.figurr.MainActivity`, version `1.0.0` and code `18`.
- Lint had zero errors and the existing WebView JavaScript warning.

Only the emulator was installed for this validation; the user's private app
and its library on the physical phone were not modified.

## Play publication status

Store copy and review instructions are in [the Play Console guide](docs/PLAY-CONSOLE.md).
The first public source version is not claimed to be Play-ready: API 36
migration, a published/in-app privacy policy, public support contact, final
screenshots and a production-signed release bundle remain prerequisites.
No Play Console declarations or production publishing were performed here.
