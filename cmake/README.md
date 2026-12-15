# Native build dependencies

Figurr's Git repository contains its own source and third-party legal notices,
without copies of the WebP/Opus source trees. Both the Android NDK build and the
optional Windows host tests use `NativeDependencies.cmake`.

`DEPENDENCY-SOURCES.json` pins each upstream archive URL, version and SHA-256.
The first CMake configuration downloads the archives over verified HTTPS,
checks their hashes, and extracts them into the ignored `.native-deps/` cache.
Optional codec demos, tests and neural features remain disabled.

Subsequent configurations use the shared cached sources without downloading
them again. An interprocess lock prevents simultaneous ARM64/x86_64/host builds
from extracting over sources that are already being compiled. `gradle clean`
does not remove this cache. `FIGURR_NATIVE_CACHE_DIR` can select a different
cache directory in CMake/CI.

The **first build needs internet**, including when Gradle itself is given
`--offline`: that flag does not control CMake downloads. For offline builds,
populate the cache with an online configuration first and retain it. A source
ZIP contains this build configuration and legal notices, rather than codec
sources; it needs the same first-build preparation.

The installed app performs all media processing locally and never downloads
these dependencies. No codec versions or runtime media behavior were changed.
Licenses and patent notices remain under `third-party/` and in the app's
Licenses screen. When updating a dependency, update its manifest URL/version
and checksum together, populate a fresh cache, and run both ABI builds and the
app's Node, JUnit and Android instrumented tests.
