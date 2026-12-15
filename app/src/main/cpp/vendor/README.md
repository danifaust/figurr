# Native dependency subset

Figurr bundles libwebp 1.6.0 and Opus 1.6.1 so native media conversion builds
without downloading codec sources. Archive URLs and SHA-256 checksums are in
[`DEPENDENCY-SOURCES.json`](../../../../../DEPENDENCY-SOURCES.json).

This directory contains the codec implementations, headers, ARM/x86
optimizations, CMake modules and metadata consumed by their upstream builds.
Copyright notices, license texts, authors and the WebP patent grant are retained.
The retained upstream files are unmodified.

Omitted distribution extras include upstream tests, demo/command-line programs,
manuals, CI configurations, alternative build systems, browser/Java bindings,
and unused Opus neural models and training tools. Figurr's own tests, import
examples and app features are retained. There is no runtime download step.

The parent CMake configuration explicitly disables these optional tools and
neural features, matching the app's previous build. Do not delete all of
`opus/dnn`: ARM's upstream build still compiles `arm/arm_dnn_map.c` and includes
neural headers even with the optional model-based features disabled.

When updating codecs, verify the original archive checksum, apply the same
scope, and rebuild from a fresh CMake directory for **both** supported Android
ABIs (`arm64-v8a` and `x86_64`). Preserve all configured sources, required
headers, build metadata and legal notices. Run the app's Node, JUnit and Android
instrumented suites, including animated WebP/Opus and video/audio conversion.
