# llama.cpp integration decision

Status: Accepted for CPU prototype, device validation pending.

Upstream repository: https://github.com/ggml-org/llama.cpp
Pinned commit: 6790357d4f99d81e3ead72b4e7f64e33467d6066
License: MIT (notice stored in third_party/licenses/llama.cpp-LICENSE)

The application owns its JNI bridge, lifecycle, model selection, conversation state, safety policy and UI. llama.cpp is used only as an inference engine dependency.
The first Android binary is arm64-v8a and CPU-only. No Adreno-specific OpenCL assumptions are used. Vulkan and KleidiAI remain optional benchmark branches, not runtime requirements.
