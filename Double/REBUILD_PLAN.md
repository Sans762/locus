# Double — Full System Rebuild Plan

## Decision

Double will be built by transforming the existing, feature-complete Android application in this repository, not by shipping the experimental standalone chat shell in `/Double`. The root application already contains the agent loop, planning, tool execution, approvals, task receipts, persistent memory, browser, Linux workspace, terminal, model routing, voice entry points, Android integration and automated tests. Reimplementing these from scratch in a second app would discard working engineering and duplicate the architecture.

The upstream project is Locus. This repository is a fork. Preserve required upstream license notices and attribution; review every dependency and bundled native component before redistribution. Do not imply the original project authorship belongs to Double.

## Product constraints

- Runtime is the Android phone itself; no PC/server is required.
- Primary target: Xiaomi 17T Pro, arm64, 12 GB RAM.
- Local/offline-first: no required paid API, account, subscription, or cloud fallback.
- Internet use is opt-in and limited to tasks the user requests, such as public research and model downloads.
- Thai and English are first-class interface/conversation languages.
- Linux workspace is optional, user-installed and user-started; it is not the AI inference engine.
- No Accessibility permission or unrestricted phone control.
- No automatic background start. Long-running work must be explicit and respect Android foreground-service, battery and thermal limits.
- Memory is local, inspectable, exportable, importable and deletable.
- Do not claim self-training or model-weight updates. Learning means approved memory/profile/skill updates unless genuine fine-tuning is later implemented and measured.

## Target architecture

1. **Android product shell** — Double identity, new launcher icon, Thai/English localization, coherent navigation and accessible responsive UI.
2. **Agent core** — retain and audit the existing plan/act/verify loop, tool schemas, approvals, run budgets, task receipts, recovery and untrusted-content protections.
3. **Model runtime** — local GGUF/llama.cpp and supported LiteRT on-device models as first-class providers. Cloud providers are optional and disabled by default in the Double profile. Never silently fall back to network inference.
4. **Memory and continuity** — retain local memory/indexing and project context; require review for durable profile changes; backup/restore must be tested across app reinstalls/devices.
5. **Tools and workspace** — keep browser, files, coding tools, Linux/terminal and MCP only after permission, isolation and failure-recovery audits.
6. **Voice** — opt-in speech input/output, explicit microphone permission and clear recording state.
7. **Operations** — battery/thermal-aware task queue, crash recovery, cancellation and user-visible status.

## Migration rules

- The root app is the source of truth. `/Double` is a failed prototype and must not become a second distributable app.
- Do not mass-rename packages or resources in one blind search/replace. Migrate applicationId, authorities, deep links, automation actions, shortcuts, widgets, tests, storage migrations and provider callbacks in controlled batches.
- Keep upstream modules only where code audit and tests support them. Remove or disable features that conflict with the product constraints, rather than hiding their network use.
- Do not remove existing tests to get a green build.
- Pin model/runtime versions and verify model size and SHA-256 before loading.
- Build and test on CI after each vertical slice; instrumented tests and a real Xiaomi 17T Pro device test are release gates.

## Required execution gates

### Gate 0 — Baseline audit
- Re-run root application unit tests and debug build without touching product code.
- Record exact failures and existing passing test coverage.
- Inventory every model provider, network call, background worker, permission, Linux entry point and persistent-data migration.
- Confirm source license and notices.

### Gate 1 — Double identity and localization
- Rename app label, theme, launcher assets, shortcuts, widgets, notification wording and user-facing brand.
- Add Thai resources and verify English resources remain complete.
- Keep package migration separate from visible branding until all package-dependent components are covered by tests.

### Gate 2 — Local-first policy
- Add a Double default profile with local model selection first and cloud providers off until explicitly enabled.
- Remove automatic cloud fallback in this profile.
- Show model size, storage, RAM/thermal expectations, download progress, checksum and cancellation.
- Test airplane-mode inference after model installation.

### Gate 3 — Agent and memory
- Run deterministic agent-loop tests for planning, tool selection, approval, execution, verification, cancellation, recovery and malicious tool output.
- Test memory creation, retrieval, correction, deletion, export/import and migration.

### Gate 4 — Linux, browser and tools
- Verify Linux install is optional and never auto-started.
- Test workspace path isolation, command timeouts, process cleanup, network gates and file undo.
- Test browser takeover, approvals and no hidden form submission.

### Gate 5 — Voice and device lifecycle
- Verify microphone permission and visible recording state.
- Test process death, reboot, low storage, battery saver, thermal throttling and interrupted model downloads.

### Gate 6 — Release
- CI build and all relevant tests pass.
- Generate signed/unsigned APK artifact with SHA-256 and version metadata.
- Install and exercise on Xiaomi 17T Pro.
- Publish only after the device test; otherwise label the artifact experimental.

## Execution log (2026-12-12)

### Stage 1 — Product identity (source changes committed)
- Main app display name, launcher mark, home-screen/assistant/automation labels changed to Double.
- Debug build label changed to Double Debug.
- Thai locale entry added to generated app-language configuration. Only the locale name is translated at this stage; the full UI is not yet Thai-localized.
- Package ID remains `dev.locus` for now. Changing it without migrating OAuth callbacks, content providers, shortcuts, widgets, automation actions, app links, storage and upgrade paths would break installs and existing user data. A dedicated migration stage is required.
- These source changes have been committed but their CI result is pending; they are not yet verified on a device.

## Current verified state (2026-12-12)

- The full root application source and its modules are present in this fork.
- The separate `/Double` shell is only a small Compose chat prototype and does not implement the product.
- Its latest CI run (48980448181) failed at Kotlin compilation: `LocalLlmRuntime.reply` declares `Flow<String>` but `sendMessageAsync` emits `Message`.
- No installable Double APK is verified.
- No device test on Xiaomi 17T Pro is verified.
- This document is a migration plan, not a claim that the rebuild is complete.
