# Double — clean-room mobile AI agent rebuild

## Non-negotiable product definition

Double is a new standalone application and runtime for the user's Xiaomi 17T Pro. It is not Locus with a new name, a chatbot skin, a remote PC client, or a cloud API wrapper.

Target device: Xiaomi 17T Pro, Dimensity 9500 / ARM64, 12 GB RAM, 512 GB storage, Android 17 / HyperOS. Runtime must complete on the phone. No always-on PC, remote desktop, or external server is required.

The intended end state is a phone-resident agent with a Linux workspace on the phone. Android remains the host and hardware bridge; Linux is the agent's working environment for shell, packages, scripts, coding and project files. Linux setup must be optional, explicit, removable and never assumed to be a full VM or native Linux kernel. The initial implementation must prove which isolation/runtime approach actually works on this locked Android build before claiming Linux compatibility.

## Product requirements

- Local-first inference and persistent memory. No paid API key, subscription or silent cloud fallback.
- Airplane-mode chat after model installation. Internet only for user-authorized public research, downloads, package installation and updates.
- Thai-first UX; English is a first-class language. The agent must reply in the language used by the user, not mix languages unnecessarily.
- Agent loop: understand goal → make a bounded plan → request approval for sensitive actions → execute tools → independently verify outputs → recover/retry safely → report receipts.
- Capabilities over time: local files and documents, calculations/data, coding/debugging, Linux terminal and packages, browser research, app intents, image/graphics workflows, and voice interaction.
- Long-term memory: preferences, projects, lessons and user-approved facts; inspect, correct, delete, export and restore on a replacement phone.
- Voice is opt-in: speech-to-text, text-to-speech and continuous/phone-call-like session only after foreground audio permissions and battery behavior are tested.
- No hidden screen reading, Accessibility service or unrestricted phone control. No background auto-start. Scheduled/background tasks must be explicit, visible, cancellable and lifecycle-safe.
- Self-improvement means learning from feedback into inspectable memory/skills and proposing code changes in an isolated workspace with tests and explicit approval. No claims of autonomous model-weight training or unrestricted self-modification.

## Independent project layout

- `:app`: Android shell, Thai/English UI, lifecycle, explicit permissions, model selection and diagnostics.
- `:core-domain`: pure task and permission contracts.
- `:core-agent`: bounded plan/approve/execute/verify loop, cancellation and action receipts.
- `:core-memory`: inspectable, versioned local memory with atomic writes and export/import.
- `:core-model-runtime`: local inference provider contract and device-specific adapters.
- `:core-tools`: typed tool registry, policy, execution budgets and audit.
- `:core-workspace`: on-device Linux workspace lifecycle and safe filesystem/command boundary.
- `:feature-chat`, `:feature-models`, `:feature-memory`, `:feature-workspace`, `:feature-voice`, `:feature-settings`: introduced only when their vertical slices are implemented and tested.

All runtime code and product identity live under `/Double`. Root Locus is not part of the shipped application and must remain unchanged.

## Build order — no skipping gates

### Stage 0 — clean app foundation
1. Standalone package/application ID `ai.doubleassistant`.
2. Reproducible Android build and isolated CI.
3. UI shell and app lifecycle; no dependency on Locus services, storage or branding.

### Stage 1 — local intelligence
1. Model catalog with license/source/size/SHA-256 verification.
2. Safe download with progress, cancel, retry/resume and storage checks.
3. Native model engine isolated off the main thread; serialized calls, streaming, cancellation, low-memory handling and deterministic close.
4. Persisted conversation; airplane-mode smoke test after model download.
5. Validate latency, RAM, heat and battery on the actual Xiaomi 17T Pro before recommending a model size.

### Stage 2 — genuine agent
1. Domain contracts and deterministic state-machine tests.
2. Planner uses only the local model by default.
3. Typed tools, per-tool risk classification and exact-action approval.
4. Execution budgets, cancellation, durable receipts and independent verification.
5. Start with calculator, device clock and app-private files. Add network/browser tools only behind explicit permission.

### Stage 3 — memory and continuity
1. Structured local profile, episodic and project memory.
2. User-visible review, correction and deletion.
3. Versioned export/import and restore validation on a clean app install.
4. Memory retrieval must show provenance and never silently turn guesses into facts.

### Stage 4 — Linux workspace on the phone
1. Benchmark feasible unrooted ARM64 isolation options on Android 17/HyperOS: userspace/proot-style distro versus a supported VM route.
2. Verify native binaries, filesystem permissions, process lifecycle, package installation, network controls, storage footprint, suspend/resume, thermal and battery behavior.
3. Ship only a tested route; explicit install/start/stop/remove, bounded workspace access, visible terminal output and no root requirement.
4. Do not promise desktop GUI or full kernel/VM functionality until demonstrated on the target phone.

### Stage 5 — voice and automation
1. Foreground speech input/output with explicit mic/audio permission.
2. Continuous voice session only after thermal, battery and interruption tests.
3. Visible queue, schedule, pause/resume and process-death recovery. Never auto-run risky tasks.

## Engineering and release rules

- Test first: add a failing test, implement the smallest correct behavior, run focused tests, then full module and Android builds.
- Never delete, skip or weaken tests to get green CI.
- Pin dependencies and record model license, source, exact size and checksum.
- No empty placeholder modules counted as features.
- No UI mockup counted as implementation.
- CI APK success is not device validation. The Xiaomi 17T Pro install, offline inference, memory restore, cancellation, thermal and battery checks remain release gates.
- Do not modify the root Locus application to make Double appear complete.

## Current implementation inventory (2026-12-12)

Implemented in this branch:
- Separate Android project under `/Double`, application ID `ai.doubleassistant`.
- LiteRT-LM local model adapter and model SHA-256/size verification.
- Local transcript and action receipt persistence.
- Basic typed agent loop with risk elevation, approval, time limits and output verification.
- Pure Kotlin `:core-domain` task contracts and tests.
- Pure Kotlin `:core-memory` file repository with atomic replacement, delete, export/import and a JVM test.

Not implemented or not device-verified:
- The memory module is connected to a user-facing screen for manual add/list/delete; selected entries are injected into each model request with a bounded context window. Automatic memory extraction, provenance review, edit-in-place, encrypted export and restore UI are still missing.
- The current agent is still a limited tool-call executor, not a reliable autonomous planner. It supports bounded multi-round model tool calls for calculator and device time; tool receipts are persisted. Unknown tools fail closed, and built-in outputs use tool-specific verification. Exact-action approval UI, retry/recovery planning, and a general tool suite are still missing.
- The current memory format is app-private but not independently encrypted; Android file-based encryption is the OS boundary. Backup encryption/passphrase support remains required before external backups are considered private.
- No on-device Linux runtime is shipped yet. Research confirms rootless PRoot can host ARM64 Linux userlands without root, but it is not a VM or kernel isolation: no real root, systemd, namespaces/cgroups or kernel-module support, and syscall tracing slows filesystem-heavy work. A standalone embedded PRoot build and target-device validation are still required.
- No voice, phone-call-like session, browser automation, general filesystem access or self-training is shipped.
- No Xiaomi 17T Pro device validation or release APK is currently claimed.
