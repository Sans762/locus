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

- The memory repository exists and has JVM tests, but it is not yet connected to a user-facing memory manager or automatic retrieval in chat.
- The current planner and model tool-call orchestration are not yet a complete autonomous multi-step agent.
- The local model adapter is CPU-based at present; target-device performance and thermal behavior are not verified.
- No on-device Linux runtime is shipped yet. The project plan requires testing an unrooted ARM64 userspace/VM approach on Android 17 / HyperOS before claiming support.
- No voice/phone-call mode, browser automation, unrestricted device control or self-training is shipped.
- Memory export is not passphrase-encrypted yet. Do not treat an exported backup as a secure portable secret.
- A green CI build is not equivalent to a Xiaomi 17T Pro device test.

## Engineering rules

Plan first, implement a vertical slice, add tests, run module tests and the Android build, then validate on the actual target phone. Never count a plan, placeholder, mockup or unverified APK as a completed feature.