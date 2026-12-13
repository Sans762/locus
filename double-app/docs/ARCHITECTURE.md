# Double system redesign (architecture baseline)

Status: design baseline for the independent Android app. This document supersedes the earlier "chat shell + a single ViewModel" approach.

## Product constraints

- Runtime is the Android phone itself. A PC is never a runtime dependency.
- Offline-first. No paid API key, hosted inference fallback, telemetry, or silent network calls.
- No root and no Termux requirement.
- Thai input should receive Thai output; English input should receive English output. The language policy is explicit and tested.
- The app must not claim an action happened unless a tool returned a verified result.
- Importable/exportable user data and model files must remain separate from the APK.
- Permissions are least-privilege, visible, revocable, and default-deny.

## Evidence reviewed

| Project / source | Reusable engineering lesson | What Double will not copy |
|---|---|---|
| Google AI Edge LiteRT-LM skill and litert-samples | One Engine/Conversation owner; single-thread lifecycle; model files external to APK; initialize off main thread; close exactly once | Treating LiteRT-LM as a complete agent or assuming it provides tool calling, vision, audio, or NPU |
| NoHarry/android-agent-runtime (MIT) | Stable ModelClient SPI; bounded agent loop; event log; workspace mounts; hooks and approvals; test doubles | Adding a large framework dependency before its lifecycle, API and local-model adapter are proven |
| AtaerCaner/NotesAI (Apache-2.0) | Separate Agent interface, repository, embedder, vector index and downloader; compare agentic and non-agentic baselines | Cloud fallback and English-only embedding assumptions |
| Airuxn/Pocket-AI | Runtime/JNI separation; model capability metadata; prompt benchmarks; layered JVM, emulator and device tests | Copying its app/SDK or non-commercial license |
| LocalSLM | JNI boundary and persistence/download separation | Unverified performance claims from emulator-only runs |

## Target architecture

```
Compose UI
  -> Presentation ViewModels (UDF / StateFlow)
  -> Application use cases
       -> Agent Orchestrator (bounded state machine)
            -> Model Gateway (replaceable backend)
            -> Tool Registry (typed JSON schemas)
            -> Approval Gate (default deny)
            -> Run Budget / Cancellation / Audit
       -> Memory Service (explicit facts + episodic history + retrieval)
       -> Workspace Service (SAF-granted roots only)
  -> Data layer
       -> Room/SQLite: conversations, events, memory, approvals, settings
       -> model catalog + verified model files
  -> Platform adapters
       -> LiteRT-LM text inference adapter (first backend)
       -> speech-to-text / text-to-speech adapters (later)
       -> Android app-control adapter (later, opt-in accessibility)
       -> isolated Linux workspace adapter (later; no root)
```

## Critical design decisions

1. **Keep inference and agent orchestration separate.** LiteRT-LM generates text. Double's own orchestrator interprets a strictly validated tool-call envelope, checks permissions, executes a registered tool, and feeds the result back to the model. No arbitrary Kotlin reflection, shell strings, or model-provided class names.
2. **Model capability is explicit.** A model is not marked tool-capable until it passes the local prompt/JSON conformance suite. A chat-only model remains chat-only.
3. **No unrestricted shell in the first release.** Terminal access is a later isolated workspace feature. Initial tools are typed and narrow (read/write within a granted workspace, app/device facts, explicit web search).
4. **Approval before side effects.** Read-only local tools may run inside granted scope. Writes, network, app control, install/uninstall, and external sharing require a per-action approval. Dangerous actions are denied, not merely warned.
5. **Structured storage.** Replace SharedPreferences JSON transcript with Room tables and migrations. Event log is append-only; projections can be rebuilt.
6. **Memory is not transcript stuffing.** Keep user-approved durable facts separate from episodic messages; retrieval returns provenance and supports delete/export.
7. **One owner for native model resources.** A serialized inference dispatcher owns Engine and Conversation. No duplicate close; cancellation and lifecycle are explicit.
8. **No model file is trusted by extension alone.** Validate source, size, hash where available, and successful temporary-file rename before activation. Preserve the previous model if replacement fails.
9. **Network is opt-in and visible.** No cloud inference. Web access is a distinct tool and requires approval.
10. **No unsupported "learn itself" claim.** The first implementation learns preferences through explicit memory and feedback, not self-modifying weights.

## Failure containment

- Every model turn has max rounds, max tool calls, token/output budget, wall-clock timeout, and cancellation.
- Invalid tool JSON, unknown tools, oversized arguments, repeated identical calls, or malformed model output stop safely and return a visible explanation.
- Each tool has typed input validation, output size limits, capability declaration, and deterministic tests.
- All state-changing operations have an audit event.
- Database schema changes require migration tests.
- Native inference failures must not crash the app process; runtime state returns to a recoverable error.
- Downloads use temporary files, hash/size validation, cancellation and atomic activation.
- App must remain usable without a model; never fake model output.

## Test gates (required before release)

1. **JVM unit tests:** tool parser, JSON schema/argument bounds, language policy, agent state machine, run budgets, approval transitions, memory ranking, path traversal and symlink handling, model catalog validation.
2. **Repository tests:** Room CRUD, transaction rollback, migrations from every released schema, export/import round-trip.
3. **Runtime contract tests:** fake model gateway for deterministic tool-call sequences, malformed outputs, loops, timeouts, cancellation, model failure.
4. **Android tests:** Compose state, file picker, lifecycle/recreation, permission denial, process death/reopen.
5. **Native/device tests:** arm64 model load, first token, sustained generation, cancellation, memory peak, thermal/battery behavior on Xiaomi 17T Pro.
6. **Release gates:** lint + unit tests + assemble + dependency/license scan on every PR; real-device smoke test before APK is called usable.

## Milestones

- M0: Architecture, build reproducibility, static analysis and test harness.
- M1: Stable model gateway and verified on-device text inference.
- M2: Bounded tool-call protocol and permission/approval state machine.
- M3: Room event store, conversations, export/import and durable memory.
- M4: Workspace mounts and safe file tools.
- M5: Opt-in web research and Android app-control tools.
- M6: Voice input/output and call-like conversation.
- M7: Isolated Linux workspace and model/device performance tuning.

A milestone is complete only when its acceptance tests pass. A successful Gradle compile alone is not runtime verification.
