# Double architecture

Double is an independent Android application module with its own application ID, entry point, UI, and core modules. It does not depend on Locus application classes or runtime services.

## Runtime target

- Android phone: Xiaomi 17T Pro, ARM64.
- The phone is the runtime host. A computer is not a required server.
- Linux is an on-demand workspace, never an always-on service.
- Local inference is the default; network access must be explicit and purpose-scoped.
- No root, Accessibility Service, hidden screen capture, or unrestricted device control.

## Owned modules

| Module | Responsibility |
|---|---|
| `:app` | Double Android application, navigation, UI, lifecycle and platform adapters |
| `:core:domain` | Stable domain types and state models |
| `:core:agent` | Approval-gated tool execution and independent result verification |
| `:core:memory` | Local persistent memory, retrieval, deletion and portable backup APIs |
| `:core:skills` | Validated, versioned workflow definitions with local persistence and explicit activation approval |

## Agent execution contract

An agent plan is data, not executable code. Each action must resolve to a registered tool, pass policy checks, obtain explicit approval when required, execute with cancellation support, and be independently verified. Unknown tools and failed verification fail closed. Tool output is recorded as an action receipt.

## Memory contract

Memory records have an explicit category, content, stable identifier and creation time. The user must be able to inspect and delete individual records. Export/import must validate the backup before modifying live memory. Memory is not silently uploaded.

## Skill lifecycle

A proposed skill is validated as structured workflow metadata. It is persisted locally in a versioned registry but remains disabled until the user explicitly approves it. The current app can propose, inspect, approve and disable skill definitions. It does not yet execute skills: execution remains blocked until the Tool Engine is implemented and independently tested. Skill descriptions are never interpreted as shell commands or executable code.

## Self-improvement boundary

Double may learn from feedback by creating inspectable memory and versioned skills. Any generated skill or code change must be isolated, tested and approved before activation. This is not model-weight self-training and must never be represented as such.

## Quality gates

1. Unit tests for domain, memory and agent policy.
2. Debug APK build and package identity verification.
3. Local model inference benchmark on the target phone before enabling chat.
4. Linux runtime installation, lifecycle, storage and command tests on the target phone.
5. Thai/English voice accuracy and battery tests.
6. Permission, cancellation, data export/restore and failure-recovery tests.

A compiled APK is not evidence that a feature works on the Xiaomi 17T Pro. Device-specific gates remain open until actually tested.
