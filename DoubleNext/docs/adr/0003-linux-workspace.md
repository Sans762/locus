# ADR 0003 — Linux workspace strategy

Status: Research only; implementation blocked on isolation and licensing tests.

Decision:
Study rootless PRoot and the Android desktop architecture demonstrated by OpenVM/Pocket Penguin. Do not copy either application or its UI. Double will own the workspace manager, lifecycle, UI, permission model and broker protocol.

First milestone:
- Run a pinned ARM64 userland inside app-private storage.
- Launch a single isolated process through a narrow broker.
- Verify it cannot read app secrets or files outside its workspace.
- Enforce CPU, memory, disk, process-count and time budgets.
- Network stays disabled unless explicitly enabled.
- Provide terminate, reset and export controls.

Desktop GUI is deferred until the terminal-only isolation milestone passes. PRoot's GPL-2.0 obligations and the rootfs package license inventory must be resolved before distributing a bundled workspace.
