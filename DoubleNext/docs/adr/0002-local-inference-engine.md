# ADR 0002 — On-device inference engine

Status: Accepted for prototype evaluation; not yet frozen for release.

Decision:
Evaluate llama.cpp as the first native inference backend behind Double-owned Kotlin interfaces. Build arm64-v8a with Android NDK. Start with CPU and runtime CPU-feature detection. Vulkan is an optional experiment after a working CPU baseline.

Rationale:
- Upstream publishes an Android Studio binding and Android NDK build instructions.
- GGUF allows testing multiple local model families without locking Double to a single vendor runtime.
- MIT license is compatible with the planned app distribution when notices are preserved.

Constraints:
- No Termux.
- No cloud inference or paid API fallback.
- Do not use OpenCL assumptions from Adreno documentation on the target Mali GPU.
- Model file, model license and tokenizer/template metadata must be validated separately.
- A model is not selected until Thai/English quality, tool-call reliability, speed, peak RAM and thermal behavior are benchmarked on the actual phone.

Alternatives:
LiteRT-LM remains a possible second backend, not a hard dependency. Backend selection is based on device evidence rather than brand preference.
