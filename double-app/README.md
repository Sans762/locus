# Double — standalone Android assistant

This directory is an independent Android Gradle project. It does not import, include, rename, or depend on the Locus app modules.

- App: Double
- Application ID / namespace: `com.doubleassistant`
- Minimum Android: API 26
- Runtime target: Android phone only; no PC server and no root.
- On-device LLM runtime: LiteRT-LM for Android (CPU backend in this milestone).
- Model weights are imported by the user into app-private storage and are not bundled in the APK.

## Build

From repository root:

```sh
./gradlew -p double-app :app:assembleDebug
```

## Load a local model

1. Obtain a compatible `.litertlm` model from the official [LiteRT Community model collection](https://huggingface.co/litert-community).
2. A small starting candidate documented by Android is `Qwen3-0.6B.litertlm`; it is around 0.6 GB. Larger candidate: `gemma-4-E2B-it.litertlm`, around 2.6 GB.
3. Put the model file on the phone using your preferred file-transfer method.
4. Open Double → **นำเข้าโมเดล** → select the `.litertlm` file.
5. Wait for model initialization. The first load can take several seconds and needs sufficient free memory/storage.

The app copies the selected model into its private files directory. The chat runs through LiteRT-LM on the device; no paid inference API or PC server is configured. The initial implementation uses CPU for the broadest compatibility. GPU acceleration and device-specific performance tuning require separate testing on the target phone.

## Implemented in this milestone

- Independent native Android application and Compose UI.
- Persistent local chat transcript (up to 500 messages).
- Model file import into private app storage.
- LiteRT-LM engine initialization on a dedicated background thread.
- Streaming multi-turn text inference through a single owned Engine/Conversation instance.
- Explicit model readiness/error state; the app does not fabricate AI replies when no model is loaded.
- Initial default-deny action policy; shell execution is fully disabled until an isolated executor exists.
- Versioned, strict JSON tool-call parser with allowlisted tool names and size limits.
- Bounded agent orchestration core with per-tool approval, duplicate-call detection, max rounds/calls, output caps, cancellation propagation and audit events.
- JVM tests for path traversal, malformed model output, approval denial, duplicate tool calls and run budgets.

These agent components are currently tested independently; they are not yet connected to the LiteRT-LM conversation screen or backed by persistent tool/memory repositories.

## Not implemented yet

- Connection of the bounded agent orchestrator to the live model conversation and registered production tools.
- Room event store, semantic long-term memory / retrieval and user preference learning.
- Persistent approval UI and durable action audit log.
- Linux workspace / terminal sandbox.
- Speech recognition, speech synthesis, wake-word, and call-like voice mode.
- Model download manager with resumable downloads and integrity verification.
- Runtime verification on the Xiaomi 17T Pro. A successful CI build is not proof of device performance.

Do not describe this milestone as a complete Double agent until these systems are implemented and tested.
