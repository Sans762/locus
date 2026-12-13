# DoubleNext architecture

## Runtime boundary
The Android phone is the runtime host. The PC is a build workstation only. There is no required PC server, cloud inference endpoint or paid AI API.

## Modules
- app: Compose UI, Android lifecycle, model import, local database, Android tool adapters and JNI session owner.
- core/agent: tool specifications, JSON argument validation, risk levels, approval tokens, bounded execution, timeouts, audit events and tool-call orchestration.
- native/llm: Double-owned JNI bridge and CMake integration.
- third_party/DEPENDENCIES.lock: exact upstream dependency pins. third_party/llama.cpp is fetched by script and is not copied into the source archive.
- docs: architecture decisions, threat model, model evaluation and build status.

## Inference flow
1. User downloads a GGUF model using the system browser or transfers one to the phone.
2. Android Storage Access Framework selects the file.
3. ModelFileStore copies it into app-private storage, validates extension and size, reserves free space and computes SHA-256.
4. LocalModelSession serializes all JNI calls on a dedicated single-thread executor.
5. llama.cpp loads the model and applies its embedded chat template.
6. AgentChatCoordinator parses only the explicit <double_tool> envelope. Unknown tools and malformed JSON are rejected.
7. AgentExecutor validates the allowlist, risk level, arguments, timeout and output budget. Side effects pause for user approval.
8. Chat history, user memories and audit metadata are stored in SQLite.

## Safety boundaries
- Only registered tools can execute.
- Read-only tools may run without approval; all non-read-only tools require approval.
- App launch is an external action with an explicit approval screen.
- Tool outputs are treated as untrusted context.
- Audit logs store tool name, risk, result category and duration; they do not store tool arguments or private output.
- No shell, arbitrary file access, accessibility service or browser automation is enabled in this foundation.
- The app manifest does not declare INTERNET permission.

## Current limits
- First native backend is CPU-only. Vulkan/GPU acceleration is not enabled.
- Chat history and explicit memory persist locally. Memory backup is exported as a portable passphrase-encrypted envelope (PBKDF2-HMAC-SHA256 + AES-256-GCM); import validates and merges records transactionally.
- Tool-call protocol is an explicit JSON envelope emitted by the model; tool calling quality depends on the chosen model and requires phone validation.
- The model runtime is capped at 4K context and 512 generated tokens for the initial target-device benchmark.
- Voice, web search, visual/screen input and Linux GUI are not connected.
