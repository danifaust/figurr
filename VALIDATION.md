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

## API 36 and release CI

The app now compiles/targets API 36 using AGP 8.10.1, Gradle 8.11.1 and JDK 17.
Build Tools 35.0.0, NDK 27.0.12077973 and CMake 3.22.1 remain pinned. Back events
use OnBackInvokedCallback on API 33+ with the legacy path retained for older
devices. Language splitting is disabled so all three languages work offline.

The Android workflow follows Rapid Gym's build/sign/OIDC separation, with an
extra sign-only mode for the first manual Play Console upload. Secrets are
used only in a manual main-branch job. The user selected reuse of the Rapid Gym
upload key; no production key was accessed or copied in this preparation.

Local checks on 14 December 2026:

- Debug app/test APKs, both ABI builds, JUnit, lint and release AAB generation
  passed with the upgraded toolchain, followed by an offline build.
- 53 Node tests, 16 JUnit tests, eight publisher tests and all 42 Android tests
  passed without skips. API 30 compatibility suite: 26.033 seconds; the new
  regression injects a real system Back event and checks delivery to the UI.
- Lint: zero errors; warnings are SetJavaScriptEnabled (local WebView UI) and
  UnusedAttribute (the API 33 Back flag is intentionally ignored on API 28–32).
- Google Bundletool 1.18.0 validated the unsigned AAB: package
  com.danifaust.figurr, version 1.0.0/code 18, target 36, non-debuggable release,
  all languages retained, both native ABIs and 16 KB bundle/ELF alignment.
  APK 16 KB ZIP alignment also passed. The Bundletool JAR SHA-256 is pinned.
- Signing verification and AAB-signing modes both passed using a disposable
  synthetic PKCS#12. The real upload key was not used; temporary keys were
  removed. No production-signed bundle or Google Play upload is claimed here.
- Bash syntax checks passed in Windows Git Bash, without WSL. Publisher tests
  cover internal-track-only updates, localized notes, failed-edit cleanup,
  duplicate codes, token redaction and no retry/deletion of uncertain commits.

The workflow also runs the instrumented suite on Android 16 in GitHub Actions;
its run logs provide that platform's execution result. This local validation
does not claim a new physical-phone or Android 16 emulator run.

The short-clip regression uses real playing events and the browser's played
ranges so delayed media callbacks do not erase evidence of playback. Synthetic
UI fixtures isolate native catalog updates. Preview size-estimation readbacks
are deferred while video is playing/seeking, and transport button markup is
updated only on state changes. The playback test checks that no estimation
readbacks run while the video plays.

## Play publication status

Store copy and review instructions are in [the Play Console guide](docs/PLAY-CONSOLE.md).
API 36, release builds and upload-key signing are configured. The signed
1.0.0/code 18 bundle passed Bundletool/signature checks; the user registered
the existing upload-key Secrets without exposing them to the assistant.
A public/in-app privacy policy, support contact, final screenshots and the
applicable Play Console declarations are publication prerequisites. No Play
declarations or production publishing were performed here.

## Automatic internal-track access

On 15 December 2026, the user explicitly authorized creation of
`figurr-play@rapidgym.iam.gserviceaccount.com`, its Figurr-only testing access,
and reuse of Rapid Gym's project, APIs, pool and OIDC provider. No JSON service
account key was created. The shared provider condition preserves Rapid Gym's
exact main/manual workflow and adds only Figurr's exact main/manual workflow.
A 54-case claim matrix checked both allowed pairs and rejection of mismatched
owners, repositories, workflows, branches and events.

The accounts have separate repository-ID Workload Identity User bindings:
Rapid Gym `1480058365`, Figurr `1496801215`. The new service account has no
project roles. Play Console access is limited to Figurr's app information and
testing releases; the workflow publishes only to the internal track.

[Workflow run 49549196438](https://github.com/danifaust/figurr/actions/runs/49549196438)
passed the real `verify_play` mode: disposable-JAR signing, short-lived OIDC
Google authentication and a read-only internal-track API query. The API
reported version code 18. Build, AAB upload and publishing were skipped as
intended. No new release was submitted to validate access.

The effective resources, exact provider condition, IAM principal and repository
variables are recorded in [the CI guide](docs/GOOGLE-PLAY-CI.md).

## 1.0.3 editor and automatic fitting

Local validation on 16 December 2026 passed 57 JavaScript tests, 16 JVM tests,
54 Android instrumentation tests, lint and release bundle compilation. The
scene-quality test exercises fixed and adaptive profiles with the real WebP
encoder and checks that estimates and cache keys follow the effective scene plan.
On the previously supplied video, the 9.99-second automatic import produced a
447,226-byte 512 × 512 WebP at the requested 12 FPS, with 448 px internal detail
and quality 20. The initial encode was 831,194 bytes. Audio retains its separate
limit. The benchmark used the fixed-quality profile for this clip.
The user confirmed the updated editor test build worked on their Android device.

## 1.0.4 WebP import and reframing

55 Android instrumentation tests, 57 JavaScript tests, 16 JVM tests, lint and
release bundle compilation passed locally. A real imported WebP of 492,214
bytes, 40 frames and 5 s was preserved byte-for-byte. With 110% zoom and
pan −4/+4, the previous encoder produced 574,024 bytes. The revised fitting
algorithm verified 495,004 bytes at 512 × 512, 8 FPS and quality 20, preserving
the 40 frames, duration and existing 27,531-byte audio. The user confirmed the
correction on the Android QA build. The private original is excluded from Git.
