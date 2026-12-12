# Double — Standalone Android AI Agent

This directory is a clean, independent Android application project. It does not reuse the Locus application UI or application modules.

## Product requirements

- Android-first runtime on the user's phone; no PC/server dependency.
- Local-first inference. No paid API key and no silent cloud fallback.
- Thai-first interface with separate Thai and English conversation modes.
- Agent loop: understand → plan → request permission → execute tools → verify → summarize.
- Persistent local memory with explicit review, export, import, and deletion.
- Voice input/output is opt-in.
- Linux workspace is optional and never installed or started automatically.
- No Accessibility permission or unrestricted phone control.
- Network access is limited to user-approved research and model downloads.

## Engineering rules

- Build and test each vertical slice before adding the next.
- Pin dependencies; do not use floating versions for release builds.
- Verify model file size and SHA-256 before loading.
- Never claim a feature works until it has automated test evidence or a documented device test.
- Dangerous or irreversible actions require explicit user approval.
- Keep runtime data and model files outside the APK; provide clear storage controls.

## Initial milestone

Create a minimal Android shell, then prove that a supported on-device model can load and answer a prompt on a real Android device. Only after that add memory and permission-gated tools.

## Status

Project reset branch created from `main`. This README is the initial specification; no APK or working agent is claimed yet.
