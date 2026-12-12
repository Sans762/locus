# Double: product and interaction design

Status: implementation brief for the Android product built on the Locus source tree. This document describes intended behaviour; a screen or capability is not considered shipped until its implementation and tests exist.

## Product promise

Double is a phone-resident personal agent, not a chat skin. The user states an outcome in ordinary Thai or English. Double clarifies only material ambiguities, forms a plan, uses available tools, asks before sensitive actions, verifies the result, and leaves behind an inspectable receipt and files.

## Design principles

1. **Outcome first.** The composer is the universal entry point. Users do not need to choose Linux, browser, coding, research or memory modes before asking.
2. **Visible agency.** Every long task exposes its current step, tool in use, reason for the step, wait state, and stop/pause controls. Never simulate progress.
3. **Local-first honesty.** Show whether the selected model runs on-device or through a network provider. Never silently fall back to a paid or cloud model. Downloads and network access require an explicit choice.
4. **Permission at the boundary.** Read-only actions can follow the configured policy. File changes, external messages, account changes, purchases, installs and other consequential actions are previewed and approved at the point of use.
5. **Evidence of completion.** A task is complete only when its success checks pass. Show changed files, command/test output, sources, and unresolved items. If verification cannot run, say so.
6. **Memory belongs to the user.** Explain what is saved, why, and where it is used. Make review, correction, export, import and deletion discoverable.
7. **Progressive disclosure.** Everyday chat stays simple. Terminal, Linux packages, model tuning, connectors and permission policies live in the workspace or settings, not in the first-run path.
8. **One consistent language.** The app follows Thai or English per app setting. Product copy is authored naturally, not machine-translated word-for-word. Technical identifiers, commands, paths and model names remain unchanged.

## Real-use journey

### First launch

- Explain that the agent, workspace and memory are stored on the phone; distinguish local models from optional network providers.
- Offer a quick start with a supported on-device model, showing model size, expected download, storage, RAM and capability limitations before download.
- Ask for microphone, notifications, files, accessibility or other Android permissions only when the user starts the corresponding feature.
- Let the user skip Linux, integrations and advanced setup. Do not require a paid API key to reach the app.
- Run a short local self-test and report what is actually ready.

### Everyday request

1. User types or speaks a goal in Thai or English.
2. Double identifies whether it is a direct answer or a multi-step task.
3. For multi-step work, it displays a concise plan and starts only after any required confirmation.
4. The task timeline shows each real tool call and its status: running, waiting for approval, succeeded, failed or skipped.
5. User can interrupt, add a message, inspect a tool call, or open the workspace without losing the task.
6. Double runs task-specific checks, summarizes evidence and links the resulting files or changes.

### Voice session

- A persistent, explicit voice session shows listening, thinking and speaking states.
- User can interrupt speech; the session has a clear mute/end control.
- Speech recognition and text-to-speech use available Android/local services where possible. Any network-dependent service is identified.
- Do not claim always-on listening or phone-call integration unless the OS feature and permissions are implemented and tested.

### Workspace and Linux

- Workspace is the home for files, projects, browser and Linux.
- Linux setup is optional, explains the PRoot security boundary, storage and package download before installation.
- Terminal sessions are visible and stoppable. Commands run under a documented permission policy; PRoot is not described as a secure VM.
- File edits show diffs and support undo/restore where the underlying engine supports it.

### Memory and skills

- Memory entries show source, date, scope and editable content.
- Skills are versioned executable workflows with declared tools and permissions, not just descriptive prompts.
- New or modified skills are tested in an isolated workspace and require user approval before being enabled.

## Information architecture

- **Home / Ask:** new request, recent conversations, active tasks needing attention and a compact status of local model readiness.
- **Tasks:** running, waiting, scheduled, completed and failed work. A task opens its live timeline and receipt.
- **Workspace:** projects, files, browser, Linux health and terminal.
- **Memory & Skills:** searchable memory, skill library and connected tools.
- **Settings:** language, models and network policy, voice, permissions, battery/thermal policy, backup/restore, privacy and diagnostics.

The existing proven home screen remains the primary entry point: its top bar provides search, coding agents and settings; the active-task/Needs-you feed stays above recent chats; the Ask composer remains anchored at the bottom. Tasks, workspace, library and insights are opened from contextual home cards and their own destinations rather than adding a second row of competing controls. A task remains alive and recoverable while the user moves between these destinations. This keeps the proven interaction model and avoids covering the composer with a decorative bottom navigation bar.

## Visual system

The launcher uses a linked double-orbit mark: two distinct loops that overlap without looking like a generic chat bubble. Its adaptive monochrome variant uses the same silhouette. The app identity is midnight navy with electric-blue and cyan highlights.

- Midnight navy surfaces with a restrained electric-blue identity accent; cyan is reserved for secondary information, green for success, amber for approval and red for failure.
- Light mode uses cool paper surfaces and ink text. Dark mode uses deep blue-black surfaces with distinct elevation levels.
- Use existing shared Compose components, spacing, touch targets and contrast checks. No feature screen invents its own palette.
- Thai typography must be checked for line height, wrapping, truncation, numeric alignment and TalkBack labels. Avoid fixed-height text containers.
- Motion is short and functional: state changes and navigation only. Respect Android reduced-motion and battery constraints.

## Language policy

- Thai is the default product language for the Thai build/user locale; English remains a first-class complete language.
- Keep model names, file paths, commands, code, URLs and standard technical acronyms intact.
- Prefer clear Thai terms: “งาน” for task, “พื้นที่ทำงาน” for workspace, “ความจำ” for memory, “ทักษะ” for skills, “อนุมัติ” for approve, and “ถามก่อน” for ask-first.
- Translate user-facing errors into actionable language: what happened, likely cause, and the next safe action.
- Plural forms, placeholders, accessibility descriptions and notification strings must be checked, not just visible screen headings.

## Device constraints and release gates

Target device: Xiaomi 17T Pro, 12 GB RAM, 512 GB storage. This is a design target, not a claim of device validation.

- Test cold start, model load/unload, long context, task cancellation, app background/foreground, process death recovery, voice interruption and low-storage conditions.
- Measure RAM, CPU/GPU use, thermal state, battery drain and latency for each supported on-device model.
- Pause or reduce model work when Android reports thermal or battery pressure; never hide the reason a task is waiting.
- Keep Linux optional and isolate it as far as Android permits. Document any same-UID/PRoot limitations.

## Definition of done

A feature is done only when its code path is connected to the real app, error/empty/loading states are implemented, Thai and English strings are covered, permissions are explicit, automated tests pass, and device-specific claims have been tested on the target phone. Mockups, README claims and successful compilation alone do not satisfy this definition.
