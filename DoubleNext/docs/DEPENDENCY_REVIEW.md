# Dependency review

## llama.cpp
- Repository: https://github.com/ggml-org/llama.cpp
- Exact commit: 6790357d4f99d81e3ead72b4e7f64e33467d6066
- License: MIT; upstream notice copied to third_party/licenses/llama.cpp-LICENSE.
- Use: inference engine library only. Double owns the app UI, Android lifecycle, JNI adapter, model store, chat/memory persistence, agent policy and tool registry.
- Build target: Android arm64-v8a, API 29, CPU baseline. Vulkan and KleidiAI are disabled until device benchmarks justify them.
- Native library is stripped before APK packaging. Rebuild from pinned source using scripts/build-native.ps1.

## Qwen3.5-4B Q4_K_M
- Source repository: https://huggingface.co/ggml-org/Qwen3.5-4B-GGUF
- Model license: Apache-2.0.
- Exact file: Qwen3.5-4B-Q4_K_M.gguf, approximately 3.03 GB.
- SHA-256: 217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14.
- The importer verifies this hash when the official filename is used. Other GGUF files remain importable but do not receive this model-specific hash check.
- The MTP sidecar and vision projector are not part of the initial text-only runtime.

## Not yet integrated
- sherpa-onnx / Whisper.cpp for offline ASR.
- Piper / sherpa-onnx for TTS.
- Linux GUI / PRoot environment.
- Browser research and screen understanding.

Each future dependency requires an exact version/commit, license review, size and performance measurement, and tests before being included in a distributable build.
