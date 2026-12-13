# DoubleNext

DoubleNext is a fresh Android-first implementation of Double. It is not a renamed third-party app and is not based on the previous Locus/DoubleMobile UI.

## Current foundation
- Kotlin + Jetpack Compose Android application.
- Local GGUF model import through Android's document picker. Files are copied into app-private storage, SHA-256 hashed, size-limited and checked for available storage.
- Pinned llama.cpp inference library linked through a Double-owned JNI bridge. Android target is arm64-v8a; the first backend is CPU-only.
- SQLite chat history and five-category user memory with create, search, edit and delete.
- Portable encrypted memory backup export/import using a user passphrase, PBKDF2-HMAC-SHA256 (310,000 iterations) and AES-256-GCM. Backups can be restored after reinstall or on another phone; the app never stores the passphrase. Restore validates the schema and merges records without overwriting existing memories.
- Agent tool registry, bounded tool-call loop, typed JSON argument validation, audit events and default-deny execution.
- Android tools: device/battery status and memory search (read-only); app launch is an external action and always requires explicit approval.
- No INTERNET permission. The optional model-download action opens the user's browser; inference itself is local.

## Recommended test model
Qwen3.5-4B Q4_K_M GGUF, approximately 3.03 GB, Apache-2.0. The exact official filename is checksum-pinned in the importer. Download through Settings, then import the file from Downloads. Start with a 4K context on the 12 GB phone.

## Build on Windows
Development root used on MikeKi: D:\DoubleNext.

1. Install Android SDK + NDK and Java 17+.
2. Run scripts/setup-native-tools.ps1.
3. Run scripts/fetch-dependencies.ps1 to fetch the exact llama.cpp commit in third_party/DEPENDENCIES.lock.
4. Run scripts/build-and-test.ps1.

The build script compiles and strips the arm64 native library, runs JVM tests, assembles the debug APK and runs lint. The native source checkout, tool binaries, caches, model weights and build outputs are intentionally excluded from the source archive.

## Important status
The debug APK and native library compile successfully. Unit tests and lint pass on the development PC. The app has NOT been installed or run on Xiaomi 17T Pro yet because ADB currently reports no connected device. Model loading, actual Thai/English inference, battery/RAM use and thermal behaviour are therefore not verified.

Not implemented yet: offline voice, web research, screen understanding, Linux workspace, full Android accessibility control, portable cross-device memory recovery, and background learning. These are planned milestones, not working features.

Memory backup portability is implemented but has only passed JVM cryptographic tests, not a two-device Android transfer test. Users must retain the passphrase; a lost passphrase cannot be recovered.
