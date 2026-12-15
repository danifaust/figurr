# Figurr 1.0.0 — validation

This is the first public version. Earlier version numbers in
[the development history](docs/DEVELOPMENT-HISTORY.md) identify private builds,
not public releases. Renumbering does not reset the Android version code:
`versionName` is `1.0.0` and `versionCode` is `18`, preserving upgrade eligibility
from private builds with codes 1–17. The application ID and sticker provider
authority are unchanged.

## Release preparation

The repository contains the Android application, local media encoders and
their bundled sources, tests, synthetic examples, documentation, translations,
and original Figurr brand assets. The Figurr license follows Rapid Gym's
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
See the [subset description](app/src/main/cpp/vendor/README.md).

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

## Play publication status

Store copy and review instructions are in [the Play Console guide](docs/PLAY-CONSOLE.md).
The first public source version is not claimed to be Play-ready: API 36
migration, a published/in-app privacy policy, public support contact, final
screenshots and a production-signed release bundle remain prerequisites.
No Play Console declarations or production publishing were performed here.
