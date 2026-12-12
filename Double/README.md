# Double — clean-room Android agent

Double is being rebuilt as an original, phone-resident AI agent for the Xiaomi 17T Pro. This branch starts from the repository's `main` branch and creates a new application under `/Double`; it does not reuse the previous Double implementation or import another assistant application.

## Product constraints

- Android app ID: `ai.doubleassistant`; ARM64 target.
- Runtime is the phone. No required PC, remote server, paid API key, subscription, or silent cloud inference.
- Local inference is the default. Network access must be explicit and purpose-specific.
- Thai-first, English supported; follow the user's language.
- Linux is a workspace capability, not a claim that Android has become a native Linux kernel or full VM.
- No Accessibility service, hidden screen capture, root requirement, or unrestricted device control.
- Risky actions require a clear, exact approval. Every action must be cancellable and produce a verifiable result.
- Memory must be inspectable, editable, deletable, exportable and restorable.

## Original-code policy

Application architecture, UI, agent orchestration, policy, memory model, persistence, and integrations are authored for Double. Third-party projects may be used only as clearly identified dependencies or as technical references where their licenses permit; their applications, branding, screens, or product architecture are not copied wholesale. Each dependency must have a recorded purpose and license review.

## Implemented in source (not yet target-device verified)

- Original Android application module with package ID `ai.doubleassistant`, custom launcher mark, and Thai-first Compose navigation.
- Agent execution contract: tool allowlist, approval callback, action limits, cancellation propagation, and independent verification before reporting completion.
- Structured plan contract and coordinator: rejects invalid/empty/oversized plans before executing actions.
- Local memory store: create, list, search, delete, and file-based export/import; data remains inside app storage unless the user exports it.
- Versioned skill registry: validates workflow metadata, persists it locally, requires explicit approval before activation, and supports disabling. The current skills screen manages definitions only; it does not execute them.
- Unit tests for agent safety, plan validation, memory persistence, and skill approval/persistence.
- LiteRT-LM Android runtime integration with CPU backend, single-thread ownership, streaming text generation, and explicit native cancellation.
- User-selected `.litertlm` model import into app-private storage; the model is kept outside the APK and reused on later launches.
- The assistant chat UI is connected to the local runtime. It remains unavailable until the user imports a compatible model file.

## Rebuild gates

1. Reproducible clean Android shell and CI.
2. Local model download/verification and genuine on-device generation.
3. Agent plan/approval/execute/verify loop with tests.
4. User-controlled persistent memory and portable encrypted backup.
5. On-device Linux workspace, tested on the target phone.
6. Thai/English voice, then opt-in long-running voice sessions.
7. Browser/research and additional tools behind explicit network/action permissions.

A source build or CI APK is not proof of target-device compatibility. No feature is marked complete until its tests and the relevant Xiaomi 17T Pro validation pass.
