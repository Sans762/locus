# Double — standalone mobile AI agent

Double is an independent Android application and on-device agent project. It is not a renamed Locus app. All shipped runtime code belongs under this directory; the root Locus application is not a runtime dependency.

- Android application ID: `ai.doubleassistant`
- Primary target: Xiaomi 17T Pro, ARM64, 12 GB RAM, 512 GB storage
- Runtime: phone-only; no required PC/server, paid API key, subscription or silent cloud fallback
- Intended working environment: optional Linux userspace workspace on the phone, with Android retained as host and hardware bridge

## Current source modules

- `:app`: Android shell, local model/chat integration and local transcript/action journal.
- `:core:agent`: bounded plan/approve/execute/verify loop and safe built-in tools.
- `:core:domain`: pure Kotlin task and permission contracts.
- `:core:memory`: versioned local memory records, atomic file persistence, delete and export/import.

## Current limitations — read before installing

This is still an early engineering build, not a finished personal AI agent.

- The memory repository is connected to a basic in-app manager for manual add/list/edit/delete, plus passphrase-protected AES-GCM export/restore. Up to 30 recent notes (bounded to 8,000 characters) are passed as untrusted context to each model request. Automatic extraction, provenance review, edit-in-place and encrypted portable backup/restore are not implemented.
- The current agent is a limited tool-call executor, not a reliable autonomous planner. It supports bounded multi-round calls for calculator and device time; unknown tools fail closed, and built-in outputs use tool-specific checks. An exact-action approval dialog is implemented for any tool marked approval-required; built-in calculator and device-time tools are explicitly safe. Broader tools are not implemented.
- The local model adapter is CPU-based at present; target-device performance and thermal behavior are not verified.
- No on-device Linux runtime is shipped yet. Rootless PRoot can run an ARM64 Linux userland but is not a VM or kernel isolation; real root, systemd, namespaces/cgroups and kernel-module features are unavailable, and syscall tracing adds overhead. An embedded standalone runtime and target-device validation are still required.
- No voice/phone-call mode, browser automation, unrestricted device control or self-training is shipped.
- A green CI build is not equivalent to a Xiaomi 17T Pro device test.

## Engineering rules

Plan first, implement a vertical slice, add tests, run module tests and the Android build, then validate on the actual target phone. Never count a plan, placeholder, mockup or unverified APK as a completed feature.