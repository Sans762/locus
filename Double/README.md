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

- The memory repository is connected to a basic in-app manager for manual add/list/edit/delete, plus passphrase-protected AES-GCM export/restore. Up to 30 recent notes (bounded to 8,000 characters) are passed as untrusted context to each model request. Automatic memory extraction and provenance review are not implemented.
- The current agent is a limited tool-call executor, not a reliable autonomous planner. It supports bounded multi-round calls for calculator, device time and the on-device Linux shell (after Alpine is installed). Every Linux command requires exact-action approval; unknown tools fail closed, and outputs are checked before the plan continues. Built-in calculator and device-time tools are explicitly safe. Browser, file-system-wide Android and app-control tools are not implemented.
- The local model adapter is CPU-based at present; target-device performance and thermal behavior are not verified.
- The ARM64 PRoot executable, loader, Alpine 3.25.0 rootfs and corresponding GPL source/license notices are bundled by CI into the APK. The app includes explicit Alpine install/remove controls, a Linux command console, and an agent-callable Linux shell tool behind per-command approval; command processes are one-shot while files and installed packages persist in the app-private rootfs. This has passed Android compilation and APK packaging checks, but has **not** yet been launched on the Xiaomi 17T Pro. PRoot is userspace syscall translation, not a VM or security boundary; real root, systemd, namespaces/cgroups and kernel-module features are unavailable, and syscall tracing adds overhead.
- No voice/phone-call mode, browser automation, unrestricted device control or self-training is shipped.
- A green CI build is not equivalent to a Xiaomi 17T Pro device test.

## Engineering rules

Plan first, implement a vertical slice, add tests, run module tests and the Android build, then validate on the actual target phone. Never count a plan, placeholder, mockup or unverified APK as a completed feature.