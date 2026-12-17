# Figurr

<img src="design/assets/figurr-lockup.svg" alt="Figurr" width="240">

Figurr is a free Android app to create, edit, and organize WhatsApp sticker
packs, with animations, audio, voice recording, and AI-generated pack imports.
All media processing happens locally. No ads, account, or access to your chats.

**First public version: 1.0.0.** Available in Portuguese, English, and Spanish.
The source code is publicly available under a [noncommercial license](LICENSE).

- Create static and animated stickers from photos, GIFs, WebP files, and videos.
- Trim clips, adjust framing and zoom, and fit animations within 512 KB, prioritizing the selected frame rate.
- Edit text, drawings, stamps, transparency, and outlines in the artwork editor.
- Add an audio file or record your own voice, with independent audio settings.
- Organize packs, rename and remove stickers, choose covers, and export ZIPs.
- Import ZIP packs, individual media files, or images arranged in a grid.
- Build a prompt for your preferred AI tool, then import the generated pack.
- Add packs through the official WhatsApp sticker integration. Sending happens
  inside WhatsApp; sound support depends on its installed version.

Figurr is written in Java and a local HTML/CSS/JavaScript WebView interface.
WebP and Opus are built through the Android NDK from
[pinned upstream archives](cmake/README.md), verified by SHA-256 and cached
outside Git. The first build needs internet; subsequent builds reuse the cache.
The APK has no server, Baileys, device-pairing flow, or internet permission.
Microphone permission is optional and requested only when recording is started.

## Build and test

Use JDK 17, Android SDK Platform 36, Build Tools 35.0.0, NDK 27.0.12077973,
and CMake 3.22.1. Set `ANDROID_HOME` or set `sdk.dir` in an untracked
`local.properties` file. The wrapper uses Gradle 8.11.1 and AGP 8.10.1.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
node --test tests/*.test.mjs
```

On Windows, use `gradlew.bat` instead of `./gradlew`. The debug APK is written
to `app/build/outputs/apk/debug/app-debug.apk`. Android 9+ (API 28) is supported;
the APK includes `arm64-v8a` and `x86_64` native libraries.

With a test device or emulator connected, run the instrumented suite:

```sh
./gradlew :app:connectedDebugAndroidTest
```

These commands build a development APK. Production signing keys and Play Store
publishing credentials are not included. The app targets API 36. The
[Google Play CI guide](docs/GOOGLE-PLAY-CI.md) explains how to generate a signed
AAB and publish to internal testing using the Rapid Gym methodology.
Store declarations and privacy/contact assets are described in the
[publishing guide](docs/PLAY-CONSOLE.md). Updates to an existing installation
require the same application ID and signing key; export your library before
uninstalling. The public app uses `com.danifaust.figurr`, separate from the
earlier private prototype. Export packs from the old app and import them into
Figurr to transfer that library; changing the package does not move app data.

## Documentation and examples

- [User and development guide in Portuguese](docs/README.pt-BR.md)
- [Pack formats and AI prompt guide](IMPORT-FORMAT.md)
- [Localization](LOCALIZATION.md)
- [Validation and release notes](VALIDATION.md)
- [Play Console descriptions and publishing guide](docs/PLAY-CONSOLE.md)
- [Signed AAB and Google Play CI](docs/GOOGLE-PLAY-CI.md)
- [Design system and brand assets](design/README.md)
- [Offline visual guide](design/index.html)
- [Import examples](examples/LEIA-ME.txt)
- [Dependency sources and checksums](DEPENDENCY-SOURCES.json)
- [Third-party notices](THIRD-PARTY-NOTICES.md)

The examples and default instrumented fixtures are synthetic. User media,
device credentials, signing keys, caches, and local maintenance snapshots are
not part of the repository. AI generation happens in a tool chosen by the user;
Figurr prepares prompts and imports files without calling an AI service.

## License

Figurr is source-available under the
[Figurr Noncommercial and Free Distribution License](LICENSE), following the
same terms as [Rapid Gym](https://github.com/danifaust/rapid-gym).
You may use, modify, and share it for noncommercial purposes. The app and
modified versions must be free to access and distribute. Commercial use,
paid distribution, and monetization are prohibited by the license.
Third-party components retain their own licenses and notices.

[Portuguese translation (Brazil)](LICENSE.pt-BR). The English license governs.

WhatsApp and Android are trademarks of their respective owners. Figurr is an
independent app and is not affiliated with or endorsed by Meta.
