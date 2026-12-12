# Double — independent Android agent rebuild

## Product decision

Double is a **new Android application**, not a rebrand, forked UI, or renamed distribution of Locus. The standalone project lives under `/Double` in this repository and uses its own package namespace, application ID (`ai.doubleassistant`), app data, UI, runtime and release artifact.

The root Locus application remains untouched. It may be inspected as technical reference material only; do not copy its branding, package identity, screens or assume that its existing features are already part of Double. The Double codebase must own every feature it claims to provide.

## Product constraints

- Runtime on the Android phone itself; Xiaomi 17T Pro (arm64, 12 GB RAM) is the primary validation target.
- No required PC/server, paid API key, subscription or account.
- Local/offline-first inference and memory. No silent cloud fallback.
- Internet access is opt-in for explicit public research, updates and model downloads.
- Thai-first interface, with English as a first-class language; do not claim full Thai support until UI strings are translated and tested.
- A real agent: interpret goal, plan, ask permission for sensitive actions, execute tools, verify results, recover/cancel safely and summarize.
- Persistent local memory is inspectable, correctable, exportable and restorable to a new phone.
- Linux is optional, explicitly installed and started; it is not required for chat or model inference.
- No Accessibility permission, hidden screen reading, or unrestricted phone control.
- No automatic background launch. Background work must be user-scheduled/approved and comply with Android lifecycle and battery limits.
- “Learning” initially means user-approved memory/profile/skill updates. Do not claim model-weight self-training or autonomous self-modification.

## Independent module architecture

1. **`:app`** — Android shell, Thai/English resources, navigation, permissions, lifecycle and diagnostics.
2. **`:core:domain`** — task, plan, tool, approval, memory and run-result contracts. Pure Kotlin; no Android UI.
3. **`:core:agent`** — deterministic agent state machine, bounded planning/execution loop, retries, cancellation, verification and task receipts.
4. **`:core:model-runtime`** — provider interface and local inference adapters. First supported runtime is LiteRT-LM; llama.cpp/GGUF is a later adapter, not a second chat implementation.
5. **`:core:memory`** — local structured profile, episodic/project memory, retrieval, review/undo, export/import and schema migrations.
6. **`:core:tools`** — typed tool registry, capability checks, per-tool approvals, execution budgets, audit log and safe failure handling.
7. **`:core:workspace`** — app-private file workspace and bounded command execution. No unrestricted filesystem access.
8. **`:feature:chat`** — chat and visible agent task timeline.
9. **`:feature:models`** — model discovery/download, SHA-256 verification, storage/RAM estimates, cancel/resume and local model selection.
10. **`:feature:voice`** — opt-in speech input/output after text agent and lifecycle are stable.
11. **`:feature:settings`** — language, permissions, local memory controls, backup/restore and privacy.

Modules are introduced incrementally. Do not create empty placeholder modules merely to make the diagram look complete.

## First vertical slice (must be genuinely usable)

- Fresh app installs under `ai.doubleassistant`; it does not replace or share data with Locus.
- Download one compatible local model with progress, cancel/retry, size validation and SHA-256 verification.
- Load/unload the model off the main thread; serialize engine access; stream text chunks; handle cancellation, process death and low-memory errors.
- Save and restore a conversation locally.
- Offline chat works in airplane mode after model installation.
- No network inference path exists in this slice.
- Automated unit tests, Android build, then real-device installation and a measured test on Xiaomi 17T Pro.

## Agent rollout after the first slice

A. Domain contracts and deterministic tests for plan/approval/execute/verify/cancel.
B. Tool registry with safe, narrow tools first: clock, calculator, app-private file read/write, then public web search only after explicit network permission.
C. Memory with user review, provenance, correction, deletion and export/import.
D. Workspace and optional Linux integration behind explicit install/start controls.
E. Voice and background scheduling after process-death, battery and thermal tests.

## Engineering rules

- Plan first, then implement one vertical slice at a time.
- Tests must fail before the implementation and pass after it; do not delete tests to obtain a green build.
- Pin dependency versions. Verify model source, license, exact size and SHA-256.
- Never claim a feature from a plan or UI mockup. It must be implemented and tested.
- A successful CI APK is not a device-tested release. Xiaomi 17T Pro installation and smoke tests are release gates.
- Keep all runtime source in `/Double`; root Locus CI is not evidence that Double works.

## Current execution log (2026-12-12)

### Foundation repair
- `/Double` remains the independent Android project with application ID `ai.doubleassistant`.
- Fixed a real Kotlin compile error in `LocalLlmRuntime.kt`: LiteRT-LM emits `Flow<Message>`, so the runtime now uses `sendMessageStream` and converts each message chunk to text.
- The isolated Double workflow is being re-enabled to build this project; root Locus identity and source are not part of Double.
- Model downloader, chat UI, memory, agent loop, tools, voice and device validation are not yet complete.
- No installable APK or successful device test is currently verified.
