# Native local inference

Double uses a Double-owned JNI adapter and a pinned llama.cpp dependency. The upstream engine is a library only; no upstream application or UI is reused.

Pinned source: ggml-org/llama.cpp at 6790357d4f99d81e3ead72b4e7f64e33467d6066 (MIT).
The Android library is built for arm64-v8a, API 29, CPU baseline, with static C++ runtime.
GPU/Vulkan is disabled until verified on the target Mali G1-Ultra.

Rebuild:
1. Run scripts/setup-native-tools.ps1.
2. Run scripts/fetch-dependencies.ps1.
3. Run scripts/build-native.ps1.
4. Run scripts/build-and-test.ps1 to build APK, unit tests and lint.

The generated libdoublellm.so is intentionally ignored by Git and rebuilt from pinned source.
The current JNI bridge supports model load/unload, model-native chat templates, bounded context, CPU generation and cancellation checks between decode steps. Full streaming and device runtime tests are still pending.
