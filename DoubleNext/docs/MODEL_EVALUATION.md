# Model and voice evaluation shortlist

## Primary LLM candidate
- Model: ggml-org/Qwen3.5-4B-GGUF, source model Qwen/Qwen3.5-4B.
- License: Apache-2.0.
- File: Qwen3.5-4B-Q4_K_M.gguf, approximately 3.03 GB.
- SHA-256 pinned for this exact file: 217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14.
- The GGUF architecture is qwen35 and the pinned llama.cpp source includes Qwen3.5 architecture code.
- The app checks this checksum when the imported filename matches the official file name. Other GGUF models remain importable but do not receive this model-specific checksum check.

## Target-device configuration
Start at 4K context and 512 output tokens on Xiaomi 17T Pro. Do not adopt the model card's large desktop context recommendations on a 12 GB phone without measurement. The MTP sidecar is not required for the first baseline. Vision projector is a separate later milestone.

## Required benchmark
- Thai conversation quality and spelling.
- English conversation quality.
- Thai/English language matching without unsolicited mixing.
- Structured tool-call accuracy and resistance to prompt injection.
- Time to first token, tokens/second, peak RSS, thermal throttling and battery drain.
- Long conversation at 4K context.
- Offline operation in airplane mode.

## Voice candidates
- ASR: sherpa-onnx zipformer-thai-2024-06-20 for Thai. Find and evaluate a separate English streaming model. Model license, size and checksum must be recorded.
- TTS: sherpa-onnx model catalog / Supertonic / Piper candidates. Thai TTS quality and license are not yet verified. Do not claim offline Thai voice output until tested.
- Audio capture starts with push-to-talk. Wake-word listening is a later opt-in feature with battery and privacy measurements.

## Important distinction
Retrieval, memory and user feedback are adaptive personalization; they are not model-weight self-training. Any future LoRA/fine-tuning is a separate, explicit, resource-bounded project with backup and rollback.
