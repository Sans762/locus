# Build verification record — foundation 0.4

Date: 2026-12-13
Development machine: MikeKi / Windows 11
Project root: D:\DoubleNext

Verified:
- Fresh Android project builds successfully.
- scripts/build-and-test.ps1 reproduces the native and Android build.
- llama.cpp commit 6790357d4f99d81e3ead72b4e7f64e33467d6066 is built for arm64-v8a.
- Stripped libdoublellm.so is approximately 6.93 MB and is packaged in the debug APK.
- Android app debug build succeeds.
- 27 JVM unit tests pass: approval policy, tool registry/executor, tool-call parser, agent orchestration, and model import policy.
- Android lint succeeds.
- Manifest declares no INTERNET permission.
- Chat history, explicit memory CRUD, device-status tool, memory-search tool and approval-gated app launch are wired into the app.
- Portable encrypted memory backup export/import added: PBKDF2-HMAC-SHA256 (310,000 iterations) derives a 256-bit key from a user passphrase; AES-256-GCM authenticates the payload; versioned schema validation, bounded payload and transactional merge preserve existing records. Four JVM tests cover round-trip, wrong passphrase, tampering and short-passphrase rejection.
- Rebuilt after portable-backup integration: 31 JVM tests passed (0 failures), Android debug APK assembly succeeded, and Android lint completed with 0 errors, 9 warnings and 1 hint.
- Recommended Qwen3.5-4B Q4_K_M import has a pinned SHA-256 check.

Not verified:
- APK installation or runtime on Xiaomi 17T Pro; ADB reports no connected device.
- GGUF loading or actual Thai/English inference on the phone.
- Real battery, RAM, thermal and tokens/second measurements.
- GPU/Vulkan acceleration.
- Voice, web research, screen understanding, Linux GUI, portable cross-device memory recovery and background learning.

The APK is a DEBUG build, not a signed production release. No feature is considered complete solely because compilation succeeds.


Portable backup cryptography has passed JVM tests, but an actual export/import between two Android installations has not been tested. The user must keep the passphrase; recovery is impossible if it is lost.
